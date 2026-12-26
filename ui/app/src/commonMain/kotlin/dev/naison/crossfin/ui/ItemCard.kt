package dev.naison.crossfin.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import dev.naison.crossfin.core.ImageUrls
import dev.naison.crossfin.core.Item
import dev.naison.crossfin.core.ItemKind
import dev.naison.crossfin.core.WatchState
import dev.naison.crossfin.ui.design.Arrival
import dev.naison.crossfin.ui.design.EpisodeCard
import dev.naison.crossfin.ui.design.ImageKind
import dev.naison.crossfin.ui.design.ImageSize
import dev.naison.crossfin.ui.design.PersonCard
import dev.naison.crossfin.ui.design.PosterCard
import dev.naison.crossfin.ui.design.PosterSize
import dev.naison.crossfin.ui.design.TitledRow
import dev.naison.crossfin.ui.design.episodeLine
import dev.naison.crossfin.ui.design.url
import kotlin.time.Duration

/**
 * A card of the rows and of the library grid: a film or show poster, an episode or a person.
 * [remaining]: episodes left, for a show. [season], [episode] and [showName]: an episode's "S1 E3 ·
 * <title>" and the line under it. [open]: the screen OK opens; null when OK does nothing.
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
)

/**
 * The card of this item. With [asShow], a season or an episode is drawn as its show, as "Recently
 * added" on Home does: its show's name and poster, and OK opens the show. OK on an episode card
 * opens its show on that episode (HandNew14). Each screen opened gets what the card knows
 * (HandNew13).
 */
fun Item.toCard(images: ImageUrls, knownAt: Int, asShow: Boolean = false): ItemCard =
    when {
        kind == ItemKind.Film ->
            ItemCard(
                id,
                name,
                images.url(primaryImage, ImageSize.Poster),
                ImageKind.Film,
                watch.watched,
                open = Screen.Film(id, known = this, knownAt = knownAt),
            )
        kind == ItemKind.Person -> {
            val image = images.url(primaryImage, ImageSize.Person)
            ItemCard(id, name, image, ImageKind.Person, open = Screen.Person(id, name, image))
        }
        kind == ItemKind.Episode && !asShow ->
            ItemCard(
                id,
                name,
                images.url(primaryImage ?: thumbImage, ImageSize.Still),
                ImageKind.Episode,
                watch.watched,
                open =
                    showId?.let {
                        Screen.Show(
                            it,
                            id,
                            seasonId,
                            seasonNumber,
                            known = itsShow(),
                            logoKnown = false,
                        )
                    },
                season = seasonNumber,
                episode = episodeNumber,
                showName = showName,
            )
        else -> {
            val ofShow = kind == ItemKind.Season || kind == ItemKind.Episode
            ItemCard(
                id,
                if (ofShow) showName ?: name else name,
                images.url(primaryImage, ImageSize.Poster),
                ImageKind.Show,
                watch.watched,
                watch.unwatchedCount?.takeIf { it > 0 },
                open =
                    when {
                        kind == ItemKind.Show -> Screen.Show(id, known = this)
                        ofShow ->
                            showId?.let { Screen.Show(it, known = itsShow(), logoKnown = false) }
                        else -> null
                    },
            )
        }
    }

/** What an episode or a season knows of its show: name and backdrop; not whether it has a logo. */
private fun Item.itsShow() =
    Item(
        id = showId.orEmpty(),
        kind = ItemKind.Show,
        name = showName.orEmpty(),
        year = null,
        runtime = null,
        showId = null,
        showName = null,
        seasonNumber = null,
        episodeNumber = null,
        watch =
            WatchState(
                watched = false,
                position = Duration.ZERO,
                unwatchedCount = null,
                lastPlayed = null,
            ),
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
    arrival: Arrival? = null,
) {
    TitledRow(
        title,
        remember(cards) { cards.withIndex().toList() },
        { key(it.index, it.value) },
        modifier,
        count = count,
        arrival = arrival,
    ) { (i, card) ->
        val cardFocus = cardModifier.focusMemory(focus, key(i, card))
        val onClick = { open(card) }
        when (card.kind) {
            ImageKind.Film,
            ImageKind.Show ->
                PosterCard(
                    card.title,
                    card.image,
                    card.kind,
                    onClick,
                    cardFocus,
                    PosterSize.Result,
                    subtitle = subtitle(i),
                    watched = card.watched,
                    remaining = card.remaining,
                    padded = true,
                )
            ImageKind.Episode ->
                EpisodeCard(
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
