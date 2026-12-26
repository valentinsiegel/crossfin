package dev.naison.crossfin.ui.design

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.naison.crossfin.ui.resources.Res
import dev.naison.crossfin.ui.resources.back
import dev.naison.crossfin.ui.resources.error_server_text
import dev.naison.crossfin.ui.resources.error_server_text_touch
import dev.naison.crossfin.ui.resources.settings_ass_text
import dev.naison.crossfin.ui.resources.settings_ass_text_touch
import dev.naison.crossfin.ui.resources.settings_cache_size_text
import dev.naison.crossfin.ui.resources.settings_cache_size_text_touch
import dev.naison.crossfin.ui.resources.settings_h264_text
import dev.naison.crossfin.ui.resources.settings_h264_text_touch
import dev.naison.crossfin.ui.resources.settings_hdr_choice_text
import dev.naison.crossfin.ui.resources.settings_hdr_choice_text_touch
import dev.naison.crossfin.ui.resources.settings_hdr_text
import dev.naison.crossfin.ui.resources.settings_hdr_text_touch
import dev.naison.crossfin.ui.resources.settings_hdr_window_text
import dev.naison.crossfin.ui.resources.settings_hdr_window_text_touch
import dev.naison.crossfin.ui.resources.settings_hevc_text
import dev.naison.crossfin.ui.resources.settings_hevc_text_touch
import dev.naison.crossfin.ui.resources.settings_jump_text
import dev.naison.crossfin.ui.resources.settings_jump_text_touch
import dev.naison.crossfin.ui.resources.settings_pgs_text
import dev.naison.crossfin.ui.resources.settings_pgs_text_touch
import dev.naison.crossfin.ui.resources.settings_rows_window_text
import dev.naison.crossfin.ui.resources.settings_rows_window_text_touch
import dev.naison.crossfin.ui.resources.settings_server_text
import dev.naison.crossfin.ui.resources.settings_server_text_touch
import dev.naison.crossfin.ui.resources.settings_sign_out_ask
import dev.naison.crossfin.ui.resources.settings_sign_out_ask_touch
import dev.naison.crossfin.ui.resources.settings_sign_out_text
import dev.naison.crossfin.ui.resources.settings_sign_out_text_touch
import dev.naison.crossfin.ui.resources.settings_software_decoding_text
import dev.naison.crossfin.ui.resources.settings_software_decoding_text_touch
import dev.naison.crossfin.ui.resources.settings_still_watching_text
import dev.naison.crossfin.ui.resources.settings_still_watching_text_touch
import dev.naison.crossfin.ui.resources.settings_text_colour_text
import dev.naison.crossfin.ui.resources.settings_text_colour_window_text
import dev.naison.crossfin.ui.resources.settings_update_automatically_impossible
import dev.naison.crossfin.ui.resources.settings_update_automatically_impossible_touch
import dev.naison.crossfin.ui.resources.settings_update_found_text
import dev.naison.crossfin.ui.resources.settings_update_found_text_touch
import dev.naison.crossfin.ui.resources.settings_user_text
import dev.naison.crossfin.ui.resources.settings_user_text_touch
import dev.naison.crossfin.ui.resources.settings_version_text
import dev.naison.crossfin.ui.resources.settings_version_text_touch
import dev.naison.crossfin.ui.resources.sign_quick_unreachable
import dev.naison.crossfin.ui.resources.sign_quick_unreachable_touch
import dev.naison.crossfin.ui.resources.update_open_tv_settings
import dev.naison.crossfin.ui.resources.update_open_tv_settings_touch
import dev.naison.crossfin.ui.resources.update_permission_text
import dev.naison.crossfin.ui.resources.update_permission_text_touch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * True on a phone or a tablet, used by touch: no focus ring, nothing enlarged, and the layouts of
 * the tablet boards (TbL…, TbP…). False on a TV.
 */
val LocalTouch = staticCompositionLocalOf { false }

/**
 * Gives [content] the device kind. On a tablet the TV layout is drawn at two thirds of its size (TV
 * px × 2/3 = dp, tablet rules): a board pixel ([bp]) is 0.5 dp on the TV, so the density is 4/3 of
 * the device's.
 */
@Composable
fun ProvideTouch(touch: Boolean, content: @Composable () -> Unit) {
    if (!touch) return content()
    val density = LocalDensity.current
    CompositionLocalProvider(
        LocalTouch provides true,
        LocalDensity provides Density(density.density * TOUCH_SCALE, density.fontScale),
        content = content,
    )
}

private const val TOUCH_SCALE = 4f / 3f

/** A size of a tablet board, in the device's dp: 1.5 board px of the TV (see [ProvideTouch]). */
val Int.tdp: Dp
    get() = (this * 0.75f).dp

/** A text size of a tablet board. */
val Int.tsp: TextUnit
    get() = (this * 0.75f).sp

/** Whether the window is higher than wide. */
@Composable
fun isPortrait(): Boolean = LocalWindowInfo.current.containerSize.let { it.height > it.width }

/** Side margin of a tablet screen: 64 dp in landscape, 32 dp in portrait (TbLHome, TbPHome). */
fun touchMargin(portrait: Boolean): Dp = if (portrait) 32.tdp else 64.tdp

/** Side margin of the screens on this device: [ScreenMargin] on the TV, else [touchMargin]. */
@Composable
fun screenMargin(): Dp = if (LocalTouch.current) touchMargin(isPortrait()) else ScreenMargin

/**
 * A tap is [onClick], touch and hold is [onLongClick]. The [ripple] shows the touch; with
 * [presses], the picture of the element shows it instead ([pressedImage]).
 */
fun Modifier.tap(
    ripple: Ripple? = Ripple(TouchCorners.Card),
    presses: MutableInteractionSource? = null,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
): Modifier =
    combinedClickable(
        interactionSource = presses,
        indication = ripple.takeIf { presses == null },
        onLongClick = onLongClick,
        onClick = onClick,
    )

/** Top of the top bar of a tablet screen: 24 dp under the status bar, 28 dp in portrait. */
@Composable
fun touchTop(portrait: Boolean = isPortrait()): Dp = statusBar() + if (portrait) 28.tdp else 24.tdp

/** Height of the system's status bar; 0 while it is hidden, unless a camera is there. */
@Composable fun statusBar(): Dp = WindowInsets.safeDrawing.asPaddingValues().calculateTopPadding()

/** Top of the header of a detail screen in landscape: 24 dp under the Back button (TbLFilm). */
@Composable fun touchHeaderTop(portrait: Boolean): Dp = touchTop(portrait) + 72.tdp

/** Corners of the tablet boards: 10 dp on cards and pictures, 16 dp on panels. */
object TouchCorners {
    val Card = RoundedCornerShape(10.tdp)
    val Image = RoundedCornerShape(12.tdp)
    val Panel = RoundedCornerShape(16.tdp)
}

/**
 * The text to show for [text]: on a phone or a tablet, its variant when the TV's text names the TV,
 * the remote or a key ("this device", "tap").
 */
@Composable
fun deviceText(text: StringResource): StringResource =
    if (LocalTouch.current) TOUCH_TEXTS[text] ?: text else text

private val TOUCH_TEXTS by lazy {
    mapOf(
        Res.string.error_server_text to Res.string.error_server_text_touch,
        Res.string.sign_quick_unreachable to Res.string.sign_quick_unreachable_touch,
        Res.string.settings_hdr_text to Res.string.settings_hdr_text_touch,
        Res.string.settings_hdr_window_text to Res.string.settings_hdr_window_text_touch,
        Res.string.settings_hdr_choice_text to Res.string.settings_hdr_choice_text_touch,
        Res.string.settings_user_text to Res.string.settings_user_text_touch,
        Res.string.settings_server_text to Res.string.settings_server_text_touch,
        Res.string.settings_sign_out_text to Res.string.settings_sign_out_text_touch,
        Res.string.settings_sign_out_ask to Res.string.settings_sign_out_ask_touch,
        Res.string.settings_version_text to Res.string.settings_version_text_touch,
        Res.string.settings_update_found_text to Res.string.settings_update_found_text_touch,
        Res.string.settings_update_automatically_impossible to
            Res.string.settings_update_automatically_impossible_touch,
        Res.string.update_permission_text to Res.string.update_permission_text_touch,
        Res.string.update_open_tv_settings to Res.string.update_open_tv_settings_touch,
        Res.string.settings_still_watching_text to Res.string.settings_still_watching_text_touch,
        Res.string.settings_jump_text to Res.string.settings_jump_text_touch,
        Res.string.settings_rows_window_text to Res.string.settings_rows_window_text_touch,
        Res.string.settings_ass_text to Res.string.settings_ass_text_touch,
        Res.string.settings_pgs_text to Res.string.settings_pgs_text_touch,
        Res.string.settings_h264_text to Res.string.settings_h264_text_touch,
        Res.string.settings_hevc_text to Res.string.settings_hevc_text_touch,
        Res.string.settings_software_decoding_text to
            Res.string.settings_software_decoding_text_touch,
        Res.string.settings_cache_size_text to Res.string.settings_cache_size_text_touch,
        // No focus by touch: the preview shows the colour in use.
        Res.string.settings_text_colour_window_text to Res.string.settings_text_colour_text,
    )
}

/**
 * Top of a tablet screen with a title (TbLSettings, TbPSettings): Back, then the [title], 80 dp
 * over the content.
 */
@Composable
fun TouchTitleBar(
    title: String,
    portrait: Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .padding(horizontal = touchMargin(portrait))
            .padding(top = touchTop(portrait))
            .height(48.tdp),
        horizontalArrangement = Arrangement.spacedBy(16.tdp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(
            Icons.Back,
            stringResource(Res.string.back),
            onBack,
            fill = Colors.TopBarButton,
        )
        BasicText(
            title,
            style = Type.SettingsTitle.copy(fontSize = 32.tsp, lineHeight = 40.tsp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
