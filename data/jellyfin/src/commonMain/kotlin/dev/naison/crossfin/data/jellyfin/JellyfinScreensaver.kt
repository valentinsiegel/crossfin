package dev.naison.crossfin.data.jellyfin

import dev.naison.crossfin.core.Image
import dev.naison.crossfin.core.ImageType
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.core.SaverPicture
import dev.naison.crossfin.core.ScreensaverRepository
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import org.jellyfin.sdk.api.client.extensions.imageApi
import org.jellyfin.sdk.api.client.extensions.libraryApi
import org.jellyfin.sdk.api.client.extensions.localizationApi
import org.jellyfin.sdk.model.api.ImageType as SdkImageType
import org.jellyfin.sdk.model.api.ItemSortBy
import org.jellyfin.sdk.model.serializer.toUUID

@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
internal class JellyfinScreensaver(private val connection: Connection) : ScreensaverRepository {
    // One request per library, then one per title for its backdrops' sizes (GET
    // /Items/{id}/Images), all at the same time. A title whose sizes cannot be read gives no
    // picture.
    override suspend fun pictures(
        libraryIds: List<String>,
        maxAge: Int?,
        count: Int,
    ): Outcome<List<SaverPicture>> = connection.withUser {
        coroutineScope {
            val titles =
                libraryIds
                    .map { id ->
                        async {
                            api.libraryApi
                                .getItems(
                                    userId = userId,
                                    parentId = id.toUUID(),
                                    recursive = true,
                                    includeItemTypes = LIBRARY_ITEM_TYPES,
                                    sortBy = listOf(ItemSortBy.RANDOM),
                                    limit = count,
                                    imageTypes = listOf(SdkImageType.BACKDROP),
                                    // An age rating leaves out the titles without one
                                    // (HandSettings).
                                    maxOfficialRating = maxAge?.toString(),
                                    hasParentalRating = if (maxAge != null) true else null,
                                    enableUserData = false,
                                    enableTotalRecordCount = false,
                                )
                                .content
                                .items
                        }
                    }
                    .awaitAll()
                    .flatten()
            titles
                .map { title ->
                    async {
                        secondary(emptyList()) {
                            api.imageApi.getItemImageInfos(title.id).content.mapNotNull { info ->
                                val tag = info.imageTag ?: return@mapNotNull null
                                if (info.imageType != SdkImageType.BACKDROP) return@mapNotNull null
                                val backdrop =
                                    Image(
                                        title.id.toString(),
                                        ImageType.Backdrop,
                                        tag,
                                        info.imageIndex ?: 0,
                                    )
                                SaverPicture(
                                    title.id.toString(),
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
        api.localizationApi
            .getParentalRatings()
            .content
            .mapNotNull { it.value }
            .filter { it in 0..18 }
            .distinct()
            .sorted()
    }
}
