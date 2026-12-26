package dev.naison.crossfin.ui.film

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import dev.naison.crossfin.ui.design.Arrival
import dev.naison.crossfin.ui.design.Colors
import dev.naison.crossfin.ui.design.FILM_TITLE_HEIGHT
import dev.naison.crossfin.ui.design.FILM_TITLE_TOP
import dev.naison.crossfin.ui.design.FilmTitle
import dev.naison.crossfin.ui.design.Loadable
import dev.naison.crossfin.ui.design.Placeholder
import dev.naison.crossfin.ui.design.QualityBadge
import dev.naison.crossfin.ui.design.TopBar
import dev.naison.crossfin.ui.design.Type
import dev.naison.crossfin.ui.design.arrive
import dev.naison.crossfin.ui.design.bp
import dev.naison.crossfin.ui.design.statusBar
import dev.naison.crossfin.ui.design.tdp
import dev.naison.crossfin.ui.design.touchMargin
import dev.naison.crossfin.ui.detail.TouchBackdrop
import dev.naison.crossfin.ui.detail.TouchHeaderLoading
import dev.naison.crossfin.ui.detail.TouchPortraitBackdrop
import dev.naison.crossfin.ui.detail.TouchTitle
import dev.naison.crossfin.ui.rememberFocusMemory

/**
 * Film detail on a phone or a tablet (boards TbLFilm, TbPFilm): the header of the TV on the
 * picture, which spans the width, then Cast; the page scrolls. The buttons are those of the TV: the
 * first one, Resume or Play, has the white fill. While the film loads, the parts the opener did not
 * know are grey blocks or are left out.
 */
@Composable
internal fun TouchFilm(film: FilmDetail?, arrival: Arrival, actions: FilmActions) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val portrait = maxHeight > maxWidth
        val width = maxWidth
        Loadable(
            arrival,
            film != null,
            Modifier.fillMaxSize(),
            placeholder = {
                HeaderFrame(null, portrait, width) {
                    TouchHeaderLoading(
                        portrait,
                        // The title's box of the TV: FilmTitle.
                        if (portrait) null
                        else {
                            {
                                Box(
                                    Modifier.height(FILM_TITLE_HEIGHT.bp),
                                    contentAlignment = Alignment.CenterStart,
                                ) {
                                    Placeholder(290.tdp, 38.tdp)
                                }
                            }
                        },
                    )
                }
            },
        ) {
            if (film != null) Loaded(film, portrait, width, arrival, actions)
        }
        TopBar(onBack = actions::back)
    }
}

@Composable
private fun Loaded(
    film: FilmDetail,
    portrait: Boolean,
    width: Dp,
    arrival: Arrival,
    actions: FilmActions,
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.tdp),
    ) {
        HeaderFrame(film.backdrop, portrait, width) { Header(film, portrait, arrival, actions) }
        castRows(film, arrival, actions, rememberFocusMemory()).forEach { it.content(Modifier) }
    }
}

/**
 * The picture and, on it, the header's [content]. Landscape: the picture over the width, 660 dp
 * high; the texts at the places of the TV, under the status bar, and Cast 676 dp from the top, half
 * shown. Portrait: the picture 660 dp high for a width of 800, the texts from 160 dp above its
 * bottom, and Cast 56 dp under them.
 */
@Composable
private fun HeaderFrame(
    backdrop: String?,
    portrait: Boolean,
    width: Dp,
    content: @Composable () -> Unit,
) {
    val margin = touchMargin(portrait)
    if (portrait) {
        val height = width * 660 / 800
        Box(Modifier.fillMaxWidth()) {
            TouchPortraitBackdrop(backdrop, width, height, shade = height * 380 / 660)
            Box(
                Modifier.padding(
                        start = margin,
                        top = height - 160.tdp,
                        end = margin,
                        bottom = 56.tdp,
                    )
                    .widthIn(max = 640.tdp),
            ) {
                content()
            }
        }
    } else {
        val bar = statusBar()
        Box(Modifier.fillMaxWidth().heightIn(min = bar + CAST_TOP)) {
            TouchBackdrop(backdrop, Modifier.size(width, 660.tdp)) {
                Box(Modifier.fillMaxSize().background(SHADE_SIDE))
                Box(
                    Modifier.align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(340.tdp)
                        .background(SHADE_BOTTOM),
                )
            }
            Box(
                Modifier.padding(
                        start = margin,
                        top = bar + FILM_TITLE_TOP.bp,
                        end = margin,
                        bottom = 36.tdp,
                    )
                    .widthIn(max = 507.tdp),
            ) {
                content()
            }
        }
    }
}

/**
 * Title, "2026 · [12] · 2 h 52 min · Ends at 23:45" and the labels, the summary, the director and
 * the buttons. Landscape: the parts of the TV, the summary on 3 lines, which keep their room when
 * it is shorter. In [portrait] the labels are on their own line and the summary has 4 lines.
 */
@Composable
private fun Header(
    film: FilmDetail,
    portrait: Boolean,
    arrival: Arrival,
    actions: FilmActions,
) {
    Column {
        if (portrait) {
            TouchTitle(film.name, film.logo, portrait = true)
            FactsLine(film, lengthAndEnd(film), Modifier.padding(top = 16.tdp).height(22.tdp))
            if (film.badges.isNotEmpty())
                Row(
                    Modifier.padding(top = 12.tdp).arrive(arrival),
                    horizontalArrangement = Arrangement.spacedBy(6.tdp),
                ) {
                    film.badges.forEach { QualityBadge(it) }
                }
        } else {
            FilmTitle(film.name, film.logo)
            Facts(
                film,
                arrival,
                Modifier.wrapContentWidth(Alignment.Start, unbounded = true),
            )
        }
        if (film.overview != null)
            BasicText(
                film.overview,
                Modifier.padding(top = if (portrait) 22.tdp else 20.tdp),
                style = Type.DetailSummary,
                minLines = if (portrait) 1 else 3,
                maxLines = if (portrait) 4 else 3,
                overflow = TextOverflow.Ellipsis,
            )
        Director(
            film,
            Modifier.padding(top = if (portrait) 16.tdp else 15.tdp).arrive(arrival),
        )
        // The three buttons are wider than the texts (board TbLFilm).
        Row(
            Modifier.padding(top = if (portrait) 32.tdp else 18.tdp)
                .wrapContentWidth(Alignment.Start, unbounded = true),
            horizontalArrangement = Arrangement.spacedBy(12.tdp),
        ) {
            if (film.watchKnown) FilmButtons(film, actions, { Modifier.arrive(arrival) })
            else {
                Placeholder(150.tdp, 48.tdp)
                Placeholder(185.tdp, 48.tdp)
            }
        }
    }
}

/** Top of the Cast row in landscape under the status bar, 24 dp high on board TbLFilm: 676 dp. */
private val CAST_TOP = 652.tdp

/** Landscape: dark at the left, behind the texts, and a fade to black over the last 340 dp. */
private val SHADE_SIDE =
    Brush.horizontalGradient(
        0f to Colors.TouchShade,
        0.4f to Colors.TouchShadeMiddle,
        0.7f to Color.Transparent,
    )
private val SHADE_BOTTOM =
    Brush.verticalGradient(0f to Color.Transparent, 0.6f to Colors.ProgressShade, 1f to Color.Black)
