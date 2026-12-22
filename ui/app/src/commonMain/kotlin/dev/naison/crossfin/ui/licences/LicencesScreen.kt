package dev.naison.crossfin.ui.licences

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import dev.naison.crossfin.ui.FocusMemory
import dev.naison.crossfin.ui.design.AnFocus
import dev.naison.crossfin.ui.design.Colors
import dev.naison.crossfin.ui.design.Corners
import dev.naison.crossfin.ui.design.ScrollingPage
import dev.naison.crossfin.ui.design.SettingRow
import dev.naison.crossfin.ui.design.TopBar
import dev.naison.crossfin.ui.design.Type
import dev.naison.crossfin.ui.design.bp
import dev.naison.crossfin.ui.design.rememberSlide
import dev.naison.crossfin.ui.design.slidingScroll
import dev.naison.crossfin.ui.focusMemory
import dev.naison.crossfin.ui.rememberFocusMemory
import dev.naison.crossfin.ui.resources.Res
import dev.naison.crossfin.ui.resources.licence_scroll
import dev.naison.crossfin.ui.resources.settings_licences
import dev.naison.crossfin.ui.resources.settings_licences_text
import org.jetbrains.compose.resources.stringResource

/** The software and fonts the app is built with, A to Z (board SetLic). OK on a line opens its licence. */
@Composable
fun LicencesScreen(projects: List<LicensedProject>, onOpen: (LicensedProject) -> Unit, onBack: () -> Unit, focus: FocusMemory = rememberFocusMemory()) {
    Box(Modifier.fillMaxSize()) {
        TopBar(onBack = onBack)
        Header(stringResource(Res.string.settings_licences), stringResource(Res.string.settings_licences_text))
        if (projects.isNotEmpty()) {
            // Room over the list for the glow of its first line.
            ScrollingPage(Modifier.offset(x = 56.bp, y = 244.bp).size(1808.bp, 836.bp), focusTop = 53.bp, focusBottom = 71.bp, top = 36.bp) {
                Column(
                    Modifier.fillMaxWidth().background(Colors.Window, Corners.Window).border(1.bp, Colors.WindowBorder, Corners.Window).padding(17.bp),
                ) {
                    projects.forEachIndexed { i, project ->
                        SettingRow(
                            project.name,
                            null,
                            { onOpen(project) },
                            Modifier.focusMemory(focus, project.name),
                            value = project.licence,
                            arrow = true,
                            divider = i < projects.lastIndex,
                        )
                    }
                }
            }
        }
    }
    LaunchedEffect(projects) {
        val first = projects.firstOrNull() ?: return@LaunchedEffect
        if (!focus.focus()) focus.focus(first.name)
    }
}

/** The licence of [project] (board SetLicText). Up and Down scroll the text; the focus stays on Back. */
@Composable
fun LicenceScreen(project: LicensedProject, onBack: () -> Unit) {
    val back = remember { FocusRequester() }
    val scroll = rememberScrollState()
    val slide = rememberSlide(AnFocus.NORMAL)
    val step = with(LocalDensity.current) { SCROLL_STEP.toPx() }
    Box(
        Modifier.fillMaxSize().onPreviewKeyEvent {
            val by = when (it.key) {
                Key.DirectionUp -> -step
                Key.DirectionDown -> step
                else -> return@onPreviewKeyEvent false
            }
            if (it.type == KeyEventType.KeyDown) scroll.dispatchRawDelta(by)
            true
        },
    ) {
        TopBar(Modifier.focusRequester(back), onBack = onBack)
        Header(project.name, project.licence)
        Box(
            Modifier.offset(x = 96.bp, y = 280.bp).size(1728.bp, 704.bp)
                .background(Colors.Window, Corners.Window).border(1.bp, Colors.WindowBorder, Corners.Window).clip(Corners.Window),
        ) {
            Column(
                Modifier.fillMaxSize().slidingScroll(scroll, slide).padding(start = 41.bp, top = 37.bp, end = 65.bp, bottom = 37.bp),
                verticalArrangement = Arrangement.spacedBy(24.bp),
            ) {
                project.paragraphs.forEach { BasicText(it, Modifier.widthIn(max = 1400.bp), style = Type.LicenceText) }
            }
            // The bar: as long, in its track, as the part of the text shown.
            Box(
                Modifier.offset(x = 1701.bp, y = 37.bp).size(6.bp, 632.bp).drawBehind {
                    if (scroll.maxValue == 0 || scroll.maxValue == Int.MAX_VALUE) return@drawBehind
                    val corners = CornerRadius(size.width / 2)
                    drawRoundRect(SCROLL_TRACK, cornerRadius = corners)
                    val length = size.height * scroll.viewportSize / (scroll.viewportSize + scroll.maxValue)
                    val at = ((scroll.value - slide.offset) / scroll.maxValue).coerceIn(0f, 1f)
                    drawRoundRect(Color.White, Offset(0f, (size.height - length) * at), Size(size.width, length), corners)
                },
            )
        }
        if (scroll.maxValue > 0) {
            BasicText(stringResource(Res.string.licence_scroll), Modifier.offset(x = 96.bp, y = 1004.bp), style = Type.FormNote.copy(color = Colors.TextSecondary))
        }
    }
    LaunchedEffect(Unit) {
        withFrameNanos { }
        back.requestFocus()
    }
}

@Composable
private fun Header(title: String, line: String) {
    BasicText(title, Modifier.offset(x = 96.bp, y = 140.bp), style = Type.SettingsTitle, maxLines = 1)
    BasicText(line, Modifier.offset(x = 96.bp, y = 212.bp), style = Type.LicenceLine, maxLines = 1)
}

/** How far Up and Down scroll a licence: 5 lines. */
private val SCROLL_STEP = 190.bp
private val SCROLL_TRACK = Color(0x24FFFFFF)
