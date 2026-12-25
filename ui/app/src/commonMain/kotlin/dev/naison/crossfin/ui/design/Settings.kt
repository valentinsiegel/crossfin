package dev.naison.crossfin.ui.design

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * Category of the Settings list (boards SetLay2, SetNav). [selected]: the category shown on the
 * right. Focused: ring and white fill, not enlarged.
 */
@Composable
fun SettingsCategory(
    text: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    val color =
        when {
            focused -> Color.Black
            selected -> Colors.Text
            else -> Colors.TextSecondary
        }
    Row(
        modifier
            .focusClick(onClick, { focused = it })
            .semantics {
                role = Role.Tab
                this.selected = selected
            }
            .fillMaxWidth()
            .height(64.bp)
            .focusRing(focused, Corners.Full, ring = 5.bp)
            .background(if (focused) Colors.Text else Color.Transparent, Corners.Full)
            .selectedOutline(selected && !focused, Corners.Full)
            .padding(horizontal = 24.bp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.bp),
    ) {
        Icon(icon, 28.bp, color)
        val style = if (focused || selected) Type.SettingsCategoryCurrent else Type.SettingsCategory
        BasicText(text, style = style.copy(color = color), maxLines = 1)
    }
}

/** Group of settings under a grey header ("Signed in", "Sign in"). */
@Composable
fun SettingsSection(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .fillMaxWidth()
            .background(Colors.Window, Corners.Window)
            .border(1.bp, Colors.WindowBorder, Corners.Window)
            .padding(1.bp),
    ) {
        Box(
            Modifier.fillMaxWidth()
                .height(63.bp)
                .background(Colors.Field, SECTION_HEADER)
                .padding(horizontal = 40.bp),
            contentAlignment = Alignment.CenterStart,
        ) {
            BasicText(title, style = Type.SettingsSection, maxLines = 1)
        }
        Box(Modifier.fillMaxWidth().height(1.bp).background(Colors.WindowBorder))
        Column(
            Modifier.padding(start = 16.bp, top = 12.bp, end = 16.bp, bottom = 16.bp),
            content = content,
        )
    }
}

/**
 * Line of a settings section: name and description, then the [value] and an [arrow] when the line
 * opens something. [selected]: white outline while its window is open. [divider]: thin line under
 * it, for every line but the last of a section. Focused: ring and white fill, not enlarged.
 * [waiting]: a turning arc before the value (SetAboutChecking). [strong]: the value in the name's
 * colour and weight (SetAboutFound). [toggle]: the on/off switch after the value (SetAbout).
 * [enabled] false: dimmed and focus skips it (SetAboutNoAuto). No [description]: a lower line
 * (SetLic).
 */
@Composable
fun SettingRow(
    name: String,
    description: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    value: String? = null,
    arrow: Boolean = false,
    selected: Boolean = false,
    divider: Boolean = false,
    waiting: Boolean = false,
    strong: Boolean = false,
    toggle: Boolean? = null,
    enabled: Boolean = true,
) {
    var focused by remember { mutableStateOf(false) }
    val primary =
        when {
            focused -> Color.Black
            enabled -> Colors.Text
            else -> Colors.SettingDimmedName
        }
    val secondary =
        when {
            focused -> Colors.FocusedSecondary
            enabled -> Colors.TextSecondary
            else -> Colors.SettingDimmed
        }
    Row(
        modifier
            .focusClick(onClick, { focused = it }, enabled)
            .semantics { role = Role.Button }
            .fillMaxWidth()
            .height(if (description != null) 96.bp else 80.bp)
            .then(
                if (divider && !focused)
                    Modifier.drawBehind {
                        drawRect(
                            Colors.SettingDivider,
                            Offset(0f, size.height),
                            Size(size.width, 1.bp.toPx()),
                        )
                    }
                else Modifier,
            )
            .focusRing(focused, Corners.Card, ring = 4.bp)
            .background(if (focused) Colors.Text else Color.Transparent, Corners.Card)
            .selectedOutline(selected && !focused, Corners.Card)
            .padding(horizontal = 24.bp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(24.bp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.bp)) {
            BasicText(name, style = Type.SettingName.copy(color = primary), maxLines = 1)
            if (description != null) {
                BasicText(
                    description,
                    style = Type.SettingDescription.copy(color = secondary),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (value != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.bp),
            ) {
                if (waiting) Icon(Icons.FormWaiting, 22.bp, secondary, Modifier.spin())
                val style =
                    if (strong)
                        Type.SettingValue.copy(color = primary, fontWeight = FontWeight.SemiBold)
                    else Type.SettingValue.copy(color = secondary)
                BasicText(value, style = style, maxLines = 1)
            }
        }
        if (toggle != null) {
            if (enabled) Toggle(toggle, toggleColor(true, focused), toggleColor(false, focused))
            else Toggle(toggle, Colors.ToggleDimmed, Colors.ToggleDimmed)
        }
        if (arrow) Icon(Icons.ChevronRight, 24.bp, primary)
    }
}

/**
 * The on/off switch of a setting row: a pill with its knob at the end when on, in [onColor] or
 * [offColor]. At Normal the knob slides and its colour changes with it (AnSwitchNorm).
 */
@Composable
internal fun Toggle(on: Boolean, onColor: Color, offColor: Color) {
    val motion = LocalMotion.current
    val knob =
        animateFloatAsState(
            if (on) 1f else 0f,
            if (motion == Motion.Normal) ease(AnSwitch.NORMAL) else snap(),
        )
    // The knob's place and the colour are read when the switch is laid out and drawn: a slide does
    // not compose it again at each frame.
    Box(
        Modifier.size(60.bp, 32.bp)
            .drawWithCache {
                // The pill's 2 px outline, drawn as Modifier.border draws it.
                val line = Stroke(ceil(2.bp.toPx()))
                val half = line.width / 2
                onDrawBehind {
                    drawRoundRect(
                        lerp(offColor, onColor, knob.value),
                        topLeft = Offset(half, half),
                        size = Size(size.width - line.width, size.height - line.width),
                        cornerRadius = CornerRadius(size.height / 2 - half),
                        style = line,
                    )
                }
            }
            .padding(4.bp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier.offset { IntOffset((KNOB_TRAVEL.toPx() * knob.value).roundToInt(), 0) }
                .size(20.bp)
                .drawBehind {
                    drawRoundRect(
                        lerp(offColor, onColor, knob.value),
                        cornerRadius = CornerRadius(size.minDimension / 2),
                    )
                },
        )
    }
}

/** How far the knob moves: the pill's inside, 48 px, less the knob. */
private val KNOB_TRAVEL = 28.bp

/**
 * The colour of an on/off switch (SetHome): white when on, faded when off; black on a focused line.
 */
internal fun toggleColor(on: Boolean, focused: Boolean): Color =
    when {
        focused -> if (on) Color.Black else Colors.ToggleOffFocused
        else -> if (on) Colors.Text else Colors.ToggleOff
    }

private val SECTION_HEADER = RoundedCornerShape(topStart = 23.bp, topEnd = 23.bp)
