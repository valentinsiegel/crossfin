package dev.naison.crossfin.ui.licences

import androidx.compose.animation.core.animate
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import dev.naison.crossfin.ui.design.LocalKeys
import dev.naison.crossfin.ui.design.LocalMotion
import dev.naison.crossfin.ui.design.LocalTouch
import dev.naison.crossfin.ui.design.Motion
import dev.naison.crossfin.ui.design.ScrollingPage
import dev.naison.crossfin.ui.design.SettingRow
import dev.naison.crossfin.ui.design.TopBar
import dev.naison.crossfin.ui.design.Type
import dev.naison.crossfin.ui.design.bp
import dev.naison.crossfin.ui.design.ease
import dev.naison.crossfin.ui.focusMemory
import dev.naison.crossfin.ui.rememberFocusMemory
import dev.naison.crossfin.ui.resources.Res
import dev.naison.crossfin.ui.resources.licence_scroll
import dev.naison.crossfin.ui.resources.settings_licences
import dev.naison.crossfin.ui.resources.settings_licences_text
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/**
 * The software and fonts the app is built with, A to Z (board SetLic). OK on a line opens its
 * licence.
 */
@Composable
fun LicencesScreen(
    projects: List<LicensedProject>,
    onOpen: (LicensedProject) -> Unit,
    onBack: () -> Unit,
    focus: FocusMemory = rememberFocusMemory(),
) {
    if (LocalTouch.current) return TouchLicences(projects, onOpen, onBack)
    Box(Modifier.fillMaxSize()) {
        TopBar(onBack = onBack)
        Header(
            stringResource(Res.string.settings_licences),
            stringResource(Res.string.settings_licences_text),
        )
        if (projects.isNotEmpty()) {
            // Room over the list for the glow of its first line.
            ScrollingPage(
                Modifier.offset(x = 56.bp, y = 244.bp).size(1808.bp, 836.bp),
                focusTop = 53.bp,
                focusBottom = 71.bp,
                top = 36.bp,
            ) {
                Column(
                    Modifier.fillMaxWidth()
                        .background(Colors.Window, Corners.Window)
                        .border(1.bp, Colors.WindowBorder, Corners.Window)
                        .padding(17.bp),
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

/**
 * The licence of [project] (board SetLicText). Up and Down scroll the text; the focus stays on
 * Back.
 */
@Composable
fun LicenceScreen(project: LicensedProject, onBack: () -> Unit) {
    if (LocalTouch.current) return TouchLicence(project, onBack)
    val back = remember { FocusRequester() }
    val list = rememberLazyListState()
    val scroller = rememberTextScroller(list)
    val lineHeight = Type.LicenceText.lineHeight
    val step = with(LocalDensity.current) { lineHeight.toPx() * SCROLL_LINES }
    Box(
        Modifier.fillMaxSize().onPreviewKeyEvent {
            val by =
                when (it.key) {
                    Key.DirectionUp -> -step
                    Key.DirectionDown -> step
                    else -> return@onPreviewKeyEvent false
                }
            if (it.type == KeyEventType.KeyDown) scroller.scrollBy(by)
            true
        },
    ) {
        TopBar(Modifier.focusRequester(back), onBack = onBack)
        Header(project.name, project.licence)
        Box(
            Modifier.offset(x = 96.bp, y = 280.bp)
                .size(1728.bp, 704.bp)
                .background(Colors.Window, Corners.Window)
                .border(1.bp, Colors.WindowBorder, Corners.Window)
                .clip(Corners.Window),
        ) {
            // Lazy: laying out the whole of a long licence at once holds up the screen change.
            LazyColumn(
                Modifier.fillMaxSize(),
                list,
                contentPadding =
                    PaddingValues(start = 41.bp, top = 37.bp, end = 65.bp, bottom = 37.bp),
                verticalArrangement = Arrangement.spacedBy(PARAGRAPH_SPACE),
                userScrollEnabled = false,
            ) {
                items(project.paragraphs) {
                    BasicText(it, Modifier.widthIn(max = 1400.bp), style = Type.LicenceText)
                }
            }
            ScrollBar(
                list,
                project.paragraphs,
                Modifier.offset(x = 1701.bp, y = 37.bp).size(6.bp, 632.bp),
            )
        }
        if (list.canScrollForward || list.canScrollBackward) {
            BasicText(
                stringResource(Res.string.licence_scroll),
                Modifier.offset(x = 96.bp, y = 1004.bp),
                style = Type.FormNote.copy(color = Colors.TextSecondary),
            )
        }
    }
    LaunchedEffect(Unit) {
        withFrameNanos {}
        back.requestFocus()
    }
}

@Composable
private fun Header(title: String, line: String) {
    BasicText(
        title,
        Modifier.offset(x = 96.bp, y = 140.bp),
        style = Type.SettingsTitle,
        maxLines = 1,
    )
    BasicText(line, Modifier.offset(x = 96.bp, y = 212.bp), style = Type.LicenceLine, maxLines = 1)
}

/**
 * The bar: as long, in its track, as the part of the text shown. Only the paragraphs shown are laid
 * out, so the height of the text is worked out from the length of its [paragraphs].
 */
@Composable
private fun ScrollBar(list: LazyListState, paragraphs: List<String>, modifier: Modifier) {
    // The lines before each paragraph, then the lines of the whole text.
    val lines =
        remember(paragraphs) {
            paragraphs.runningFold(0) { lines, text ->
                lines + text.lines().sumOf { it.length / LINE_LENGTH + 1 }
            }
        }
    val lineHeight = Type.LicenceText.lineHeight
    Box(
        modifier.drawBehind {
            if (!list.canScrollForward && !list.canScrollBackward) return@drawBehind
            val corners = CornerRadius(size.width / 2)
            drawRoundRect(Colors.ScrollTrack, cornerRadius = corners)
            val shown = list.layoutInfo.viewportSize.height.toFloat()
            // Where paragraph i starts; with the count of paragraphs, the end of the last one.
            fun start(i: Int) = lines[i] * lineHeight.toPx() + i * PARAGRAPH_SPACE.toPx()
            val total = start(paragraphs.size).coerceAtLeast(shown + 1f)
            val at =
                if (list.canScrollForward)
                    (start(list.firstVisibleItemIndex) + list.firstVisibleItemScrollOffset) /
                        (total - shown)
                else 1f
            val length = size.height * shown / total
            drawRoundRect(
                Color.White,
                Offset(0f, (size.height - length) * at.coerceIn(0f, 1f)),
                Size(size.width, length),
                corners,
            )
        },
    )
}

/**
 * Scrolls a licence: in [AnFocus.NORMAL] at Normal after an arrow key, at once for a held key and
 * at the other levels.
 */
private class TextScroller(
    private val list: LazyListState,
    private val scope: CoroutineScope,
    private val animated: () -> Boolean,
) {
    private var job: Job? = null

    /** What the running scroll still has to do: a key pressed meanwhile adds to it. */
    private var left = 0f

    fun scrollBy(by: Float) {
        job?.cancel()
        left += by
        if (!animated()) {
            list.dispatchRawDelta(left)
            left = 0f
            return
        }
        val from = left
        job = scope.launch {
            list.scroll {
                animate(from, 0f, animationSpec = ease(AnFocus.NORMAL)) { value, _ ->
                    scrollBy(left - value)
                    left = value
                }
            }
        }
    }
}

@Composable
private fun rememberTextScroller(list: LazyListState): TextScroller {
    val scope = rememberCoroutineScope()
    val motion = LocalMotion.current
    val keys = LocalKeys.current
    return remember(list, scope, motion) {
        TextScroller(list, scope) { motion == Motion.Normal && keys.arrowMove() }
    }
}

/** About how many characters a line of a licence holds. */
private const val LINE_LENGTH = 105

/** How far Up and Down scroll a licence, in lines. */
private const val SCROLL_LINES = 5

/** Between two paragraphs of a licence. */
internal val PARAGRAPH_SPACE = 24.bp
