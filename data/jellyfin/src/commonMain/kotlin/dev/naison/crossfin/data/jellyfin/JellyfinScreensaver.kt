package dev.naison.crossfin.data.jellyfin

import dev.naison.crossfin.core.Image
import dev.naison.crossfin.core.ImageType
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.core.SaverImage
import dev.naison.crossfin.core.ScreensaverRepository
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

private val BACKDROP = ImageType.Backdrop.serverName()

@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
internal class JellyfinScreensaver(private val connection: Connection) : ScreensaverRepository {
    // One request per library, then one per title for its backdrops' sizes (GET
    // /Items/{id}/Images), all at the same time. A title whose sizes cannot be read gives no
    // picture.
    override suspend fun images(
        libraryIds: List<String>,
        maxAge: Int?,
        count: Int,
    ): Outcome<List<SaverImage>> = connection.withUser {
        coroutineScope {
            val titles =
                libraryIds
                    .map { id ->
                        async {
                            api.items(
                                    userId = userId,
                                    parentId = id.toId(),
                                    recursive = true,
                                    includeItemTypes = LIBRARY_ITEM_TYPES,
                                    sortBy = listOf("Random"),
                                    limit = count,
                                    imageTypes = listOf(BACKDROP),
                                    // An age rating leaves out the titles without one
                                    // (HandSettings).
                                    maxOfficialRating = maxAge?.toString(),
                                    hasParentalRating = if (maxAge != null) true else null,
                                    enableUserData = false,
                                    enableTotalRecordCount = false,
                                )
                                .items
                        }
                    }
                    .awaitAll()
                    .flatten()
            titles
                .map { title ->
                    async {
                        secondary(emptyList()) {
                            api.itemImageInfos(title.id).mapNotNull { info ->
                                val tag = info.imageTag ?: return@mapNotNull null
                                if (info.imageType != BACKDROP) return@mapNotNull null
                                val backdrop =
                                    Image(title.id, ImageType.Backdrop, tag, info.imageIndex ?: 0)
                                SaverImage(
                                    title.id,
                                    title.name.orEmpty(),
                                    backdrop,
                                    info.width,
                                    info.height,
                                    title.logoImage(),
                                )
                            }
                        }
                    }
                }
                .awaitAll()
                .flatten()
        }
    }

    override suspend fun ages(): Outcome<List<Int>> = connection.withUser {
        api.parentalRatings().mapNotNull { it.value }.filter { it in 0..18 }.distinct().sorted()
    }
}
