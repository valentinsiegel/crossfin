package dev.naison.crossfin.core

/**
 * A screensaver picture: one backdrop of a film or show, with its size in pixels as the server
 * gives it (null when the server does not know it), and the title's [name] and [logo].
 */
data class SaverPicture(
    val itemId: String,
    val name: String,
    val backdrop: Image,
    val width: Int?,
    val height: Int?,
    val logo: Image?,
)

interface ScreensaverRepository {
    /**
     * Films and shows of [libraryIds] in a random order, [count] at most per library, each with
     * every backdrop it has. [maxAge]: only titles rated up to this age; null for every title,
     * rated or not.
     */
    suspend fun pictures(
        libraryIds: List<String>,
        maxAge: Int?,
        count: Int,
    ): Outcome<List<SaverPicture>>

    /**
     * The distinct ages of the server's rating list from 0 to 18, in order (HandSettings,
     * "Screensaver · Age rating").
     */
    suspend fun ages(): Outcome<List<Int>>
}
