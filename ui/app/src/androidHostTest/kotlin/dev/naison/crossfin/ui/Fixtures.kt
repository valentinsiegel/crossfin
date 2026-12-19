package dev.naison.crossfin.ui

import dev.naison.crossfin.core.Image
import dev.naison.crossfin.core.ImageType
import dev.naison.crossfin.core.ImageUrls
import dev.naison.crossfin.core.Item
import dev.naison.crossfin.core.ItemKind
import dev.naison.crossfin.core.Library
import dev.naison.crossfin.core.LibraryKind
import dev.naison.crossfin.core.Show
import dev.naison.crossfin.core.WatchState
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

/** Gives "url:<item id>" for any picture. */
object FakeImages : ImageUrls {
    override fun url(image: Image, maxWidth: Int, maxHeight: Int) = "url:${image.itemId}"
}

val FILMS = Library("films", "Films", LibraryKind.Movies)
val SHOWS = Library("shows", "Séries", LibraryKind.Shows)

fun item(
    id: String,
    kind: ItemKind = ItemKind.Movie,
    name: String = id,
    position: Duration = Duration.ZERO,
    runtime: Duration? = 100.minutes,
    seriesId: String? = null,
    season: Int? = null,
    episode: Int? = null,
    unplayed: Int? = null,
) = Item(
    id = id,
    kind = kind,
    name = name,
    year = 2026,
    runtime = runtime,
    seriesId = seriesId,
    seriesName = seriesId?.let { "Show $it" },
    seasonNumber = season,
    episodeNumber = episode,
    watch = WatchState(played = false, position = position, unplayedCount = unplayed, lastPlayed = null),
    primaryImage = Image(id, ImageType.Primary, "t"),
    thumbImage = null,
    backdropImage = Image(id, ImageType.Backdrop, "t"),
)

/** What a screen opens, for checks that leave out what the opener knows: "film", "show", "show:episode", "person". */
fun Screen.target(): String = when (this) {
    is Screen.Film -> filmId
    is Screen.Show -> listOfNotNull(showId, episodeId).joinToString(":")
    is Screen.Person -> personId
    else -> toString()
}
