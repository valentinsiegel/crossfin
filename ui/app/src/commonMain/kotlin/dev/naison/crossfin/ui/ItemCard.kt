package dev.naison.crossfin.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.naison.crossfin.core.ImageUrls
import dev.naison.crossfin.core.Item
import dev.naison.crossfin.core.ItemKind
import dev.naison.crossfin.core.WatchState
import dev.naison.crossfin.ui.design.NewBadge
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant
import dev.naison.crossfin.ui.design.EpisodeCard
import dev.naison.crossfin.ui.design.ImageKind
import dev.naison.crossfin.ui.design.PersonCard
import dev.naison.crossfin.ui.design.Picture
import dev.naison.crossfin.ui.design.PosterCard
import dev.naison.crossfin.ui.design.TitledRow
import dev.naison.crossfin.ui.design.episodeLine
import dev.naison.crossfin.ui.design.url

/**
 * A card of the rows and of the library grid: a film or show poster, an episode or a person.
 * [remaining]: episodes left, for a show. [season], [episode] and [showName]: an episode's
 * "S1 E3 · <title>" and the line under it. [open]: the screen OK opens; null when OK does nothing.
 * [newBadge]: the "New series" label of a show (HandNew13).
 */
data class ItemCard(
    val id: String,
    val title: String,
    val image: String?,
    val kind: ImageKind,
    val watched: Boolean = false,
    val remaining: Int? = null,
    val open: Screen? = null,
    val season: Int? = null,
    val episode: Int? = null,
    val showName: String? = null,
    val newBadge: NewBadge? = null,
)

/**
 * The card of this item. With [asShow], a season or an episode is drawn as its show, as "Recently
 * added" on Home does: its show's name and poster, and OK opens the show. OK on an episode card
 * opens its show on that episode (HandNew14). Each screen opened gets what the card knows
 * (HandNew13). [now]: for the "New series" label.
 */
fun Item.toCard(images: ImageUrls, asShow: Boolean = false, now: Instant = Clock.System.now()): ItemCard = when {
    kind == ItemKind.Movie -> ItemCard(id, name, images.url(primaryImage, Picture.Poster), ImageKind.Film, watch.played, open = Screen.Film(id, known = this))
    kind == ItemKind.Person -> {
        val image = images.url(primaryImage, Picture.Person)
        ItemCard(id, name, image, ImageKind.Person, open = Screen.Person(id, name, image))
    }
    kind == ItemKind.Episode && !asShow -> ItemCard(
        id,
        name,
        images.url(primaryImage ?: thumbImage, Picture.Still),
        ImageKind.Episode,
        watch.played,
        open = seriesId?.let { Screen.Show(it, id, seasonId, known = itsShow()) },
        season = seasonNumber,
        episode = episodeNumber,
        showName = seriesName,
    )
    else -> {
        val ofShow = kind == ItemKind.Season || kind == ItemKind.Episode
        ItemCard(
            id,
            if (ofShow) seriesName ?: name else name,
            images.url(primaryImage, Picture.Poster),
            ImageKind.Show,
            watch.played,
            watch.unplayedCount?.takeIf { it > 0 },
            open = when {
                kind == ItemKind.Series -> Screen.Show(id, known = this)
                ofShow -> seriesId?.let { Screen.Show(it, known = itsShow()) }
                else -> null
            },
            newBadge = NewBadge.Series.takeIf { isNewSeries(now) },
        )
    }
}

/**
 * "New series": added in the last 30 days, no episode played (HandNew13). A season or an episode
 * drawn as its show carries its show's date and watch state (see HomeRepository.latest).
 */
private fun Item.isNewSeries(now: Instant): Boolean {
    val added = dateAdded ?: return false
    return (kind == ItemKind.Series || kind == ItemKind.Season || kind == ItemKind.Episode) && now - added <= NEW_SERIES_DAYS && !watch.anyPlayed
}

private val NEW_SERIES_DAYS = 30.days

/** What an episode or a season knows of its show: name and backdrop. */
private fun Item.itsShow() = Item(
    id = seriesId.orEmpty(),
    kind = ItemKind.Series,
    name = seriesName.orEmpty(),
    year = null,
    runtime = null,
    seriesId = null,
    seriesName = null,
    seasonNumber = null,
    episodeNumber = null,
    watch = WatchState(played = false, position = Duration.ZERO, unplayedCount = null, lastPlayed = null),
    primaryImage = null,
    thumbImage = null,
    backdropImage = backdropImage,
)

/**
 * A titled row of cards with their [count] (Search, cast detail). [key] gives each card its focus
 * key in [focus] and its list key; [subtitle] the second line of a poster, by index.
 */
@Composable
fun ItemCardRow(
    title: String,
    count: Int,
    cards: List<ItemCard>,
    key: (index: Int, card: ItemCard) -> String,
    focus: FocusMemory,
    open: (ItemCard) -> Unit,
    modifier: Modifier = Modifier,
    cardModifier: Modifier = Modifier,
    subtitle: @Composable (index: Int) -> String? = { null },
) {
    TitledRow(title, cards.withIndex().toList(), { key(it.index, it.value) }, modifier, count = count) { (i, card) ->
        val cardFocus = cardModifier.focusMemory(focus, key(i, card))
        val onClick = { open(card) }
        when (card.kind) {
            ImageKind.Film, ImageKind.Show -> PosterCard(
                card.title,
                card.image,
                card.kind,
                onClick,
                cardFocus,
                subtitle = subtitle(i),
                watched = card.watched,
                remaining = card.remaining,
                padded = true,
                newBadge = card.newBadge,
            )
            ImageKind.Episode -> EpisodeCard(
                episodeLine(card.season, card.episode, card.title).orEmpty(),
                card.showName,
                card.image,
                onClick,
                cardFocus,
                watched = card.watched,
            )
            ImageKind.Person -> PersonCard(card.title, null, card.image, onClick, cardFocus)
        }
    }
}
