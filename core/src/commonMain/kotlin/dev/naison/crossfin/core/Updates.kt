package dev.naison.crossfin.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/**
 * A version of the app on GitHub Releases. [notes]: its changes, one per line. [apk]: the address
 * of its APK, of [size] bytes.
 */
data class AppRelease(
    val versionCode: Int,
    val versionName: String,
    val notes: List<String>,
    val apk: String,
    val size: Long,
)

/**
 * The release build's updates from GitHub Releases, done by the platform. Null in builds that do
 * not update themselves (debug).
 */
interface Updater {
    /** The installed version. */
    val versionCode: Int
    val versionName: String

    /** The TV installs an update without asking (Android 12 and later). */
    val installsWithoutAsking: Boolean

    /** "Update automatically", kept on this device. On until the user changes it. */
    val automatic: Boolean

    fun changeAutomatic(automatic: Boolean)

    /** The version code that the toast "Version … is available" was shown for last. */
    val announced: Int

    fun markAnnounced(versionCode: Int)

    /** The version code of the update the app started to install, null for none. */
    val installing: Int?

    /** Kept before the function returns: the process ends when the update is installed. */
    fun markInstalling(versionCode: Int?)

    /** The TV lets Crossfin install apps ("Install unknown apps"). */
    fun canInstall(): Boolean

    /** Opens the TV's settings page where Crossfin is allowed to install apps. */
    fun openInstallSettings()

    /** The latest release. */
    suspend fun latest(): Outcome<AppRelease>

    /** The release of the installed version. */
    suspend fun installedRelease(): Outcome<AppRelease>

    /** Downloads the APK of [release], with [progress] from 0 to 100. */
    suspend fun download(release: AppRelease, progress: (Int) -> Unit): Outcome<Unit>

    /**
     * Installs the APK downloaded last, after the TV's confirmation when it asks for one. False
     * when the TV refused or stopped the installation; on success the app is replaced and closes.
     */
    suspend fun install(): Boolean
}

/** The version code of a release tag: its last number ("v0.2.57" is 57). */
fun releaseVersionCode(tag: String): Int? =
    Regex("\\d+").findAll(tag).lastOrNull()?.value?.toIntOrNull()

/**
 * A release as GitHub's API gives it: tag "v<versionName>", the APK "crossfin-<versionName>.apk", a
 * body of lines "- <change>". Null when it cannot be used.
 */
fun parseRelease(json: String): AppRelease? {
    val release =
        try {
            GITHUB_JSON.decodeFromString<GitHubRelease>(json)
        } catch (e: SerializationException) {
            return null
        }
    val code = releaseVersionCode(release.tagName) ?: return null
    val name = release.tagName.removePrefix("v")
    val apk = release.assets.firstOrNull { it.name == "crossfin-$name.apk" } ?: return null
    val notes =
        release.body
            .orEmpty()
            .lines()
            .map { it.trim() }
            .filter { it.startsWith("- ") }
            .map { it.removePrefix("- ").trim() }
    return AppRelease(code, name, notes, apk.downloadUrl, apk.size)
}

private val GITHUB_JSON = Json { ignoreUnknownKeys = true }

@Serializable
private class GitHubRelease(
    @SerialName("tag_name") val tagName: String,
    val body: String? = null,
    val assets: List<GitHubAsset> = emptyList(),
)

@Serializable
private class GitHubAsset(
    val name: String,
    @SerialName("browser_download_url") val downloadUrl: String,
    val size: Long,
)
