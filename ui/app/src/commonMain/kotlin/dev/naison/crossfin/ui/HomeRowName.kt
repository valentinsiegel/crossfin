package dev.naison.crossfin.ui

import androidx.compose.runtime.Composable
import dev.naison.crossfin.core.HomeRow
import dev.naison.crossfin.ui.resources.Res
import dev.naison.crossfin.ui.resources.home_continue_watching
import dev.naison.crossfin.ui.resources.home_latest_films
import dev.naison.crossfin.ui.resources.home_latest_shows
import dev.naison.crossfin.ui.resources.home_recently_added
import org.jetbrains.compose.resources.stringResource

/** The title of the row [id] of Home, also its name in "Rows and their order" (SetRows1). */
@Composable
internal fun homeRowName(id: String): String =
    stringResource(
        when (id) {
            HomeRow.CONTINUE_WATCHING -> Res.string.home_continue_watching
            HomeRow.LATEST_FILMS -> Res.string.home_latest_films
            HomeRow.LATEST_SHOWS -> Res.string.home_latest_shows
            else -> Res.string.home_recently_added
        },
    )
