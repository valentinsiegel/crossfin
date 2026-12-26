package dev.naison.crossfin.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.naison.crossfin.ui.design.Crossfade
import dev.naison.crossfin.ui.design.LocalMotion
import dev.naison.crossfin.ui.design.SettingsCategory
import dev.naison.crossfin.ui.design.TouchTitleBar
import dev.naison.crossfin.ui.design.tabCrossing
import dev.naison.crossfin.ui.design.tdp
import dev.naison.crossfin.ui.design.touchMargin
import dev.naison.crossfin.ui.design.touchTop
import dev.naison.crossfin.ui.rememberFocusMemory
import dev.naison.crossfin.ui.resources.Res
import dev.naison.crossfin.ui.resources.settings
import org.jetbrains.compose.resources.stringResource

/**
 * Settings on a phone or a tablet (TbLSettings, TbPSettings): Back and the title at the top, the
 * categories on the left (280 dp wide, 220 dp in portrait), the page of the category shown on the
 * right. A tap on a category shows its page. Each side scrolls under a finger.
 */
@Composable
internal fun TouchSettings(state: SettingsUiState, actions: SettingsActions) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val portrait = maxHeight > maxWidth
        val margin = touchMargin(portrait)
        val top = touchTop(portrait)
        TouchTitleBar(stringResource(Res.string.settings), portrait, actions::back)
        Row(
            Modifier.fillMaxSize().padding(start = margin, top = top + 80.tdp, end = margin),
            horizontalArrangement = Arrangement.spacedBy(24.tdp),
        ) {
            Column(
                Modifier.width(if (portrait) 220.tdp else 280.tdp)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = PAGE_BOTTOM.tdp),
                verticalArrangement = Arrangement.spacedBy(4.tdp),
            ) {
                SettingsPage.entries.forEach { page ->
                    val (name, icon) = categoryLabel(page)
                    SettingsCategory(
                        stringResource(name),
                        icon,
                        selected = page == state.page,
                        onClick = { actions.showPage(page) },
                    )
                }
            }
            // No element takes the focus by touch: the pages get a memory that is not used.
            val focus = rememberFocusMemory()
            Crossfade(
                state,
                { it.page },
                LocalMotion.current.tabCrossing(),
                Modifier.weight(1f).fillMaxHeight(),
            ) { shown ->
                PageContent(shown, actions, focus)
            }
        }
    }
}

/** The sections of a category on a phone or a tablet, 20 dp apart; they scroll under a finger. */
@Composable
internal fun TouchPage(sections: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = PAGE_BOTTOM.tdp),
        verticalArrangement = Arrangement.spacedBy(20.tdp),
    ) {
        sections()
    }
}

/** Space under the last line of a side, in dp. */
private const val PAGE_BOTTOM = 24
