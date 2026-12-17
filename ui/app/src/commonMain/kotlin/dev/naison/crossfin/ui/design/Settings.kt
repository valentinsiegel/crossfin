package dev.naison.crossfin.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow

/**
 * Category of the Settings list (boards SetLay2, SetNav). [selected]: the category shown on the
 * right. Focused: ring and white fill, not enlarged.
 */
@Composable
fun SettingsCategory(text: String, icon: ImageVector, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    var focused by remember { mutableStateOf(false) }
    val color = when {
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
fun SettingsSection(title: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .background(Colors.Window, Corners.Window)
            .border(1.bp, Colors.WindowBorder, Corners.Window)
            .padding(1.bp),
    ) {
        Box(
            Modifier.fillMaxWidth().height(63.bp).background(Colors.Field, SECTION_HEADER).padding(horizontal = 40.bp),
            contentAlignment = Alignment.CenterStart,
        ) {
            BasicText(title, style = Type.SettingsSection, maxLines = 1)
        }
        Box(Modifier.fillMaxWidth().height(1.bp).background(Colors.WindowBorder))
        Column(Modifier.padding(start = 16.bp, top = 12.bp, end = 16.bp, bottom = 16.bp), content = content)
    }
}

/**
 * Line of a settings section: name and description, then the [value] and an [arrow] when the line
 * opens something. [selected]: white outline while its window is open. [divider]: thin line under
 * it, for every line but the last of a section. Focused: ring and white fill, not enlarged.
 */
@Composable
fun SettingRow(
    name: String,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    value: String? = null,
    arrow: Boolean = false,
    selected: Boolean = false,
    divider: Boolean = false,
) {
    var focused by remember { mutableStateOf(false) }
    val secondary = if (focused) SETTING_FOCUSED_SECONDARY else Colors.TextSecondary
    Row(
        modifier
            .focusClick(onClick, { focused = it })
            .semantics { role = Role.Button }
            .fillMaxWidth()
            .height(96.bp)
            .then(if (divider && !focused) Modifier.drawBehind { drawRect(SETTING_DIVIDER, Offset(0f, size.height), Size(size.width, 1.bp.toPx())) } else Modifier)
            .focusRing(focused, Corners.Card, ring = 4.bp)
            .background(if (focused) Colors.Text else Color.Transparent, Corners.Card)
            .selectedOutline(selected && !focused, Corners.Card)
            .padding(horizontal = 24.bp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(24.bp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.bp)) {
            BasicText(name, style = Type.SettingName.copy(color = if (focused) Color.Black else Colors.Text), maxLines = 1)
            BasicText(
                description,
                style = Type.SettingDescription.copy(color = secondary),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (value != null) BasicText(value, style = Type.SettingValue.copy(color = secondary), maxLines = 1)
        if (arrow) Icon(Icons.ChevronRight, 24.bp, if (focused) Color.Black else Colors.Text)
    }
}

private val SECTION_HEADER = RoundedCornerShape(topStart = 23.bp, topEnd = 23.bp)
private val SETTING_DIVIDER = Color(0x1AFFFFFF)
private val SETTING_FOCUSED_SECONDARY = Color(0xFF444444)
