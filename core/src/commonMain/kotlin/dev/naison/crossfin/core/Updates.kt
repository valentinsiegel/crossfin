package dev.naison.crossfin.core

import kotlinx.serialization.Serializable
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
    var automatic: Boolean

    /** The version code that the toast "Version … is available" was shown for last. */
    var announced: Int

    /** The version code of the update the app started to install, 0 for none. */
    var installing: Int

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
        runCatching { GITHUB_JSON.decodeFromString<GitHubRelease>(json) }.getOrNull() ?: return null
    val code = releaseVersionCode(release.tag_name) ?: return null
    val name = release.tag_name.removePrefix("v")
    val apk = release.assets.firstOrNull { it.name == "crossfin-$name.apk" } ?: return null
    val notes =
        release.body
            .orEmpty()
            .lines()
            .map { it.trim() }
            .filter { it.startsWith("- ") }
            .map { it.removePrefix("- ").trim() }
    return AppRelease(code, name, notes, apk.browser_download_url, apk.size)
}

private val GITHUB_JSON = Json { ignoreUnknownKeys = true }

@Suppress("PropertyName")
@Serializable
private class GitHubRelease(
    val tag_name: String,
    val body: String? = null,
    val assets: List<GitHubAsset> = emptyList(),
)

@Suppress("PropertyName")
@Serializable
private class GitHubAsset(val name: String, val browser_download_url: String, val size: Long)
