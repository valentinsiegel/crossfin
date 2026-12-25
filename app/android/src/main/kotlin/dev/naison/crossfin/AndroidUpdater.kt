package dev.naison.crossfin

import android.app.ActivityManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageInstaller
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.net.toUri
import dev.naison.crossfin.core.AppCoroutines
import dev.naison.crossfin.core.AppRelease
import dev.naison.crossfin.core.DataError
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.core.Updater
import dev.naison.crossfin.core.log
import dev.naison.crossfin.core.parseRelease
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLConnection
import kotlin.coroutines.resume
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/**
 * Updates from the GitHub Releases of the repository, at [BuildConfig.UPDATE_URL], installed with a
 * PackageInstaller session. [open] opens the connection of an address, which is always https; a
 * test gives the connection of its own server.
 */
class AndroidUpdater(
    private val context: Context,
    private val coroutines: AppCoroutines,
    private val open: (URL) -> URLConnection = URL::openConnection,
) : Updater {
    private val preferences = context.getSharedPreferences("updates", Context.MODE_PRIVATE)
    private val apk = File(context.cacheDir, "update.apk")

    override val versionCode = BuildConfig.VERSION_CODE
    override val versionName: String = BuildConfig.VERSION_NAME
    override val installsWithoutAsking = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    override val automatic: Boolean
        get() = preferences.getBoolean("automatic", true)

    override fun changeAutomatic(automatic: Boolean) = preferences.edit {
        putBoolean("automatic", automatic)
    }

    override val announced: Int
        get() = preferences.getInt("announced", 0)

    override fun markAnnounced(versionCode: Int) = preferences.edit {
        putInt("announced", versionCode)
    }

    // Kept as 0 for none.
    override val installing: Int?
        get() = preferences.getInt("installing", 0).takeIf { it != 0 }

    // Written at once: the process ends when the update is installed.
    override fun markInstalling(versionCode: Int?) =
        preferences.edit(commit = true) { putInt("installing", versionCode ?: 0) }

    override fun canInstall() = context.packageManager.canRequestPackageInstalls()

    override fun openInstallSettings() {
        val intent =
            Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                "package:${context.packageName}".toUri(),
            )
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    override suspend fun latest() = fetchRelease("latest")

    override suspend fun installedRelease() = fetchRelease("tags/v$versionName")

    private suspend fun fetchRelease(path: String): Outcome<AppRelease> =
        request(
            "${BuildConfig.UPDATE_URL}/repos/$REPOSITORY/releases/$path",
            "application/vnd.github+json",
        ) { connection ->
            parseRelease(connection.inputStream.bufferedReader().use { it.readText() })?.let {
                Outcome.Success(it)
            } ?: Outcome.Failure(DataError.Unexpected)
        }

    override suspend fun download(release: AppRelease, progress: (Int) -> Unit): Outcome<Unit> =
        request(release.apk) { connection ->
            var done = 0L
            var shown = -1
            connection.inputStream.use { input ->
                apk.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        ensureActive()
                        val read = input.read(buffer).takeIf { it >= 0 } ?: break
                        output.write(buffer, 0, read)
                        done += read
                        val percent = (done * 100 / release.size).toInt().coerceAtMost(100)
                        if (percent != shown) {
                            shown = percent
                            progress(percent)
                        }
                    }
                }
            }
            if (done == release.size) Outcome.Success(Unit)
            else Outcome.Failure(DataError.Unreachable)
        }

    // In the app's scope: Back on Home starts the installation and closes the activity, which must
    // not stop it.
    override suspend fun install(): Boolean =
        coroutines.scope.async(coroutines.io) { installNow() }.await()

    private suspend fun installNow(): Boolean {
        val installer = context.packageManager.packageInstaller
        val params =
            PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
                setAppPackageName(context.packageName)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
                    setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
            }
        var session: PackageInstaller.Session? = null
        var installed = false
        try {
            session = installer.openSession(installer.createSession(params))
            session.openWrite("crossfin.apk", 0, apk.length()).use { output ->
                apk.inputStream().use { it.copyTo(output) }
                session.fsync(output)
            }
            installed = commitAndWait(session)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // I/O failures, and whatever else the installer throws: an update never stops the app.
            log("update not installed", e)
        } finally {
            if (!installed) {
                try {
                    session?.abandon()
                } catch (_: Exception) {
                    // A session that cannot be abandoned leaves nothing to undo.
                }
            }
            session?.close()
        }
        return installed
    }

    /**
     * Commits [session] and waits for its result. The TV's confirmation opens when it asks for one,
     * with Crossfin in front; in the background Android does not let it open, and the installation
     * stops.
     */
    private suspend fun commitAndWait(session: PackageInstaller.Session): Boolean =
        suspendCancellableCoroutine { continuation ->
            val action = "${context.packageName}.INSTALL_RESULT"
            val receiver =
                object : BroadcastReceiver() {
                    override fun onReceive(context: Context, intent: Intent) {
                        val status =
                            intent.getIntExtra(
                                PackageInstaller.EXTRA_STATUS,
                                PackageInstaller.STATUS_FAILURE,
                            )
                        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
                            val confirmation = confirmation(intent)?.takeIf { inFront() }
                            if (confirmation != null) {
                                context.startActivity(
                                    confirmation.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                )
                                return
                            }
                        }
                        context.unregisterReceiver(this)
                        if (continuation.isActive)
                            continuation.resume(status == PackageInstaller.STATUS_SUCCESS)
                    }
                }
            // Not exported: only the installer's result, sent as Crossfin, reaches it.
            ContextCompat.registerReceiver(
                context,
                receiver,
                IntentFilter(action),
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            continuation.invokeOnCancellation {
                try {
                    context.unregisterReceiver(receiver)
                } catch (_: Exception) {
                    // The receiver was already unregistered.
                }
            }
            // Mutable: the installer adds the result to the intent.
            val result =
                PendingIntent.getBroadcast(
                    context,
                    0,
                    Intent(action).setPackage(context.packageName),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
                )
            session.commit(result.intentSender)
        }

    private fun inFront() =
        ActivityManager.RunningAppProcessInfo()
            .also { ActivityManager.getMyMemoryState(it) }
            .importance == ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND

    private fun confirmation(intent: Intent): Intent? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
        } else {
            @Suppress("DEPRECATION") intent.getParcelableExtra(Intent.EXTRA_INTENT)
        }

    /**
     * Opens [address] off the main thread; no answer or an error status is [DataError.Unreachable].
     * So is an address that is not https: an update is never asked for or downloaded in clear.
     */
    private suspend fun <T> request(
        address: String,
        accept: String? = null,
        read: suspend CoroutineScope.(HttpURLConnection) -> Outcome<T>,
    ): Outcome<T> =
        withContext(coroutines.io) {
            if (!address.startsWith("https://")) {
                return@withContext Outcome.Failure(DataError.Unreachable)
            }
            var connection: HttpURLConnection? = null
            try {
                // In the try: an address that is not a URL of the web is a failure like the others.
                connection = open(URL(address)) as HttpURLConnection
                connection.connectTimeout = TIMEOUT
                connection.readTimeout = TIMEOUT
                connection.setRequestProperty("User-Agent", "Crossfin")
                if (accept != null) connection.setRequestProperty("Accept", accept)
                if (connection.responseCode != HttpURLConnection.HTTP_OK)
                    Outcome.Failure(DataError.Unreachable)
                else read(connection)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // I/O failures, and whatever else the connection throws: an update never stops the
                // app.
                log("update request failed", e)
                Outcome.Failure(DataError.Unreachable)
            } finally {
                connection?.disconnect()
            }
        }
}

private const val REPOSITORY = "valentinsiegel/crossfin"
private const val TIMEOUT = 15_000
