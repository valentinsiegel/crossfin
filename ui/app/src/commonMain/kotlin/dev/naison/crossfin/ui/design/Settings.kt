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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * Category of the Settings list (boards SetLay2, SetNav). [selected]: the category shown on the
 * right. Focused: ring and white fill, not enlarged. On a phone or a tablet: its name alone on a 52
 * dp line, the selected one outlined (TbLSettings).
 */
@Composable
fun SettingsCategory(
    text: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (LocalTouch.current) return TouchSettingsCategory(text, selected, onClick, modifier)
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

@Composable
private fun TouchSettingsCategory(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    Box(
        modifier
            .tap(onClick = onClick)
            .semantics {
                role = Role.Tab
                this.selected = selected
            }
            .fillMaxWidth()
            .height(52.tdp)
            .then(
                if (selected) Modifier.border(2.tdp, Colors.Selected, TouchCorners.Card)
                else Modifier,
            )
            // The board's 16 dp are inside the 2 dp outline.
            .padding(horizontal = 18.tdp),
        contentAlignment = Alignment.CenterStart,
    ) {
        val style =
            if (selected) Type.SettingsCategoryCurrent
            else Type.SettingsCategory.copy(color = Colors.TextSecondary)
        BasicText(text, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** A category of Settings on a phone: its name on a line of a panel, which opens it (PhSet1). */
@Composable
fun PhoneSettingsCategory(text: String, divider: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.tap(Ripple(RectangleShape), onClick = onClick)
            .semantics { role = Role.Button }
            .fillMaxWidth()
            .height(56.tdp)
            .settingDivider(divider)
            .padding(start = 16.tdp, end = 12.tdp),
        horizontalArrangement = Arrangement.spacedBy(12.tdp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(
            text,
            Modifier.weight(1f),
            style = Type.SettingsCategoryCurrent.sized(16),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Icon(Icons.ChevronRight, 20.tdp, Colors.TextSecondary)
    }
}

/** The line under a setting by touch, 1 dp, if there is one. */
private fun Modifier.settingDivider(shown: Boolean) =
    if (!shown) this
    else
        drawBehind {
            drawRect(
                Colors.SettingDivider,
                Offset(0f, size.height),
                Size(size.width, 1.tdp.toPx()),
            )
        }

/**
 * Group of settings under a grey header ("Signed in", "Sign in"). On a phone or a tablet: the title
 * over a dark panel (TbLSettings).
 */
@Composable
fun SettingsSection(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (LocalTouch.current) {
        Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.tdp)) {
            BasicText(
                title,
                Modifier.padding(start = 4.tdp),
                style =
                    if (LocalPhone.current) Type.SettingsSection.sized(18, 24)
                    else Type.SettingsSection.sized(20, 26),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Column(
                Modifier.fillMaxWidth().clip(TouchCorners.Panel).background(Colors.TouchPanel),
                content = content,
            )
        }
        return
    }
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
 *
 * On a phone or a tablet (TbLSettings, TbPSettings): a line of 64 dp at least, the description on
 * as many lines as it needs, a tap in place of OK; a line with a switch shows no "On" or "Off". On
 * a phone the value is under the description (PhSet1Cat).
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
    if (LocalTouch.current) {
        TouchSettingRow(
            name,
            description,
            onClick,
            modifier,
            value.takeIf { toggle == null },
            arrow,
            divider,
            waiting,
            strong,
            toggle,
            enabled,
        )
        return
    }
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

@Composable
private fun TouchSettingRow(
    name: String,
    description: String?,
    onClick: () -> Unit,
    modifier: Modifier,
    value: String?,
    arrow: Boolean,
    divider: Boolean,
    waiting: Boolean,
    strong: Boolean,
    toggle: Boolean?,
    enabled: Boolean,
) {
    val primary = if (enabled) Colors.Text else Colors.SettingDimmedName
    val secondary = if (enabled) Colors.TextSecondary else Colors.SettingDimmed
    Row(
        modifier
            .then(
                if (enabled) Modifier.tap(Ripple(RectangleShape), onClick = onClick) else Modifier,
            )
            .semantics { role = Role.Button }
            .fillMaxWidth()
            .heightIn(min = 64.tdp)
            .settingDivider(divider)
            .padding(start = 16.tdp, top = 12.tdp, end = 12.tdp, bottom = 12.tdp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.tdp),
    ) {
        val phone = LocalPhone.current
        Column(Modifier.weight(1f)) {
            val nameStyle =
                if (phone) Type.SettingName.sized(15, 20)
                else Type.SettingName.copy(lineHeight = 21.tsp)
            BasicText(name, style = nameStyle.copy(color = primary))
            if (description != null) {
                val style =
                    if (phone) Type.SettingDescription.sized(13, 18)
                    else Type.SettingDescription.sized(14, 19)
                BasicText(description, style = style.copy(color = secondary))
            }
            if (phone && value != null)
                Row(
                    Modifier.padding(top = 2.tdp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.tdp),
                ) {
                    if (waiting) Icon(Icons.FormWaiting, 14.tdp, secondary, Modifier.spin())
                    val style =
                        Type.SettingValue.sized(13, 18)
                            .copy(color = primary, fontWeight = FontWeight.SemiBold)
                    BasicText(value, style = style)
                }
        }
        if (value != null && !phone) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.tdp),
            ) {
                if (waiting) Icon(Icons.FormWaiting, 16.tdp, secondary, Modifier.spin())
                val style = Type.SettingValue.copy(color = secondary, fontSize = 15.tsp)
                BasicText(
                    value,
                    style =
                        if (strong) style.copy(color = primary, fontWeight = FontWeight.SemiBold)
                        else style,
                    maxLines = 1,
                )
            }
        }
        if (toggle != null) {
            if (enabled) Toggle(toggle, Colors.Text, Colors.TouchToggleOff)
            else Toggle(toggle, Colors.ToggleDimmed, Colors.ToggleDimmed)
        }
        if (arrow) Icon(Icons.ChevronRight, 20.tdp, secondary)
    }
}

/**
 * The on/off switch of a setting row: a pill with its knob at the end when on, in [onColor] or
 * [offColor]. At Normal the knob slides and its colour changes with it (AnSwitchNorm). On a phone
 * or a tablet it is 44 × 26 dp with a knob of 16 dp (TbLSettings).
 */
@Composable
internal fun Toggle(on: Boolean, onColor: Color, offColor: Color) {
    val touch = LocalTouch.current
    val width: Dp = if (touch) 44.tdp else 60.bp
    val height: Dp = if (touch) 26.tdp else 32.bp
    val outline: Dp = if (touch) 2.tdp else 2.bp
    val inset: Dp = if (touch) 5.tdp else 4.bp
    val knobSize: Dp = if (touch) 16.tdp else 20.bp
    val travel: Dp = if (touch) 18.tdp else KNOB_TRAVEL
    val motion = LocalMotion.current
    val knob =
        animateFloatAsState(
            if (on) 1f else 0f,
            if (motion == Motion.Normal) ease(AnSwitch.NORMAL) else snap(),
        )
    // The knob's place and the colour are read when the switch is laid out and drawn: a slide does
    // not compose it again at each frame.
    Box(
        Modifier.size(width, height)
            .drawWithCache {
                // The pill's 2 px outline, drawn as Modifier.border draws it.
                val line = Stroke(ceil(outline.toPx()))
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
            .padding(inset),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier.offset { IntOffset((travel.toPx() * knob.value).roundToInt(), 0) }
                .size(knobSize)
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
