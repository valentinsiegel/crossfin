package dev.naison.crossfin.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import dev.naison.crossfin.ui.design.Colors
import dev.naison.crossfin.ui.design.Crossfade
import dev.naison.crossfin.ui.design.LocalMotion
import dev.naison.crossfin.ui.design.LocalPhone
import dev.naison.crossfin.ui.design.PhoneSettingsCategory
import dev.naison.crossfin.ui.design.SettingsCategory
import dev.naison.crossfin.ui.design.TouchCorners
import dev.naison.crossfin.ui.design.TouchTitleBar
import dev.naison.crossfin.ui.design.navigationBar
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
 * right. A tap on a category shows its page. Each side scrolls under a finger. On a phone:
 * [PhoneSettings].
 */
@Composable
internal fun TouchSettings(state: SettingsUiState, actions: SettingsActions) {
    if (LocalPhone.current) return PhoneSettings(state, actions)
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

/**
 * Settings on a phone: the list of the categories (PhSet1); a tap on one opens its page over the
 * whole screen, with its name as title (PhSet1Cat), and Back returns to the list.
 */
@Composable
private fun PhoneSettings(state: SettingsUiState, actions: SettingsActions) {
    var opened by rememberSaveable { mutableStateOf(false) }
    if (opened)
        NavigationBackHandler(
            rememberNavigationEventState(NavigationEventInfo.None),
            onBackCompleted = { opened = false },
        )
    val focus = rememberFocusMemory()
    Crossfade(
        opened to state,
        { (page) -> page },
        LocalMotion.current.tabCrossing(),
        Modifier.fillMaxSize(),
    ) { (page, shown) ->
        Column(Modifier.fillMaxSize()) {
            TouchTitleBar(
                stringResource(
                    if (page) categoryLabel(shown.page).first else Res.string.settings,
                ),
                portrait = true,
                { if (page) opened = false else actions.back() },
                Modifier.padding(bottom = 20.tdp),
            )
            Box(Modifier.weight(1f).padding(horizontal = touchMargin(portrait = true))) {
                if (page) PageContent(shown, actions, focus)
                else
                    TouchPage {
                        Column(
                            Modifier.fillMaxWidth()
                                .clip(TouchCorners.Panel)
                                .background(Colors.TouchPanel),
                        ) {
                            SettingsPage.entries.forEach { category ->
                                PhoneSettingsCategory(
                                    stringResource(categoryLabel(category).first),
                                    divider = category != SettingsPage.entries.last(),
                                ) {
                                    actions.showPage(category)
                                    opened = true
                                }
                            }
                        }
                    }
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
            .padding(
                // On a phone the page reaches the bottom of the screen, under the gesture handle.
                bottom =
                    if (LocalPhone.current) navigationBar() + PAGE_BOTTOM.tdp else PAGE_BOTTOM.tdp,
            ),
        verticalArrangement = Arrangement.spacedBy(20.tdp),
    ) {
        sections()
    }
}

/** Space under the last line of a side, in dp. */
private const val PAGE_BOTTOM = 24
