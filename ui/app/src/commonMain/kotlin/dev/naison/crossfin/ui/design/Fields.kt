package dev.naison.crossfin.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import dev.naison.crossfin.ui.resources.Res
import dev.naison.crossfin.ui.resources.show_password
import org.jetbrains.compose.resources.stringResource

/**
 * Text field of the sign in forms, typed with the TV's keyboard. Label above, [icon] at the start.
 * Focused: ring only, the field stays dark. [enabled] false: dimmed while the form waits.
 */
@Suppress("DEPRECATION")
@Composable
fun TextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    enabled: Boolean = true,
    keyboardType: KeyboardType = KeyboardType.Text,
) {
    FieldLayout(label, modifier, enabled) {
        Field(value, onValueChange, icon, placeholder, enabled, keyboardType, VisualTransformation.None, endPadding = 22)
    }
}

/**
 * Password field with the eye button that shows or hides the password ([shown]).
 */
@Suppress("DEPRECATION")
@Composable
fun PasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    shown: Boolean,
    onShownChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    FieldLayout(label, modifier, enabled) {
        val transformation = if (shown) VisualTransformation.None else PasswordVisualTransformation('•')
        Field(value, onValueChange, Icons.Lock, "", enabled, KeyboardType.Password, transformation, endPadding = 9) {
            PasswordToggle(shown, onShownChange, enabled)
        }
    }
}

/** Line under a field: an error in red, or a grey information line. */
@Composable
fun FormMessage(text: String, modifier: Modifier = Modifier, error: Boolean = true) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.bp)) {
        val color = if (error) Colors.Error else Colors.TextSecondary
        Icon(if (error) Icons.FormError else Icons.FormInfo, 26.bp, color)
        val style = if (error) Type.FormLine else Type.FormLine.copy(fontWeight = FontWeight.Normal)
        BasicText(text, style = style.copy(color = color))
    }
}

/** "Connecting to …", "Signing in…": white line with a wait icon. */
@Composable
fun FormWaiting(text: String, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.bp)) {
        Icon(Icons.FormWaiting, 26.bp, Colors.Text)
        BasicText(text, style = Type.FormLine)
    }
}

/** Reason under a button that cannot be used ("Quick Connect is turned off on this server"). */
@Composable
fun FormNote(text: String, modifier: Modifier = Modifier) {
    BasicText(text, modifier, style = Type.FormNote.copy(color = Colors.TextSecondary))
}

@Composable
private fun FieldLayout(label: String, modifier: Modifier, enabled: Boolean, field: @Composable () -> Unit) {
    Column(
        modifier.width(640.bp).alpha(if (enabled) 1f else WAITING_ALPHA),
        verticalArrangement = Arrangement.spacedBy(8.bp),
    ) {
        BasicText(label, style = Type.FieldLabel)
        field()
    }
}

/**
 * The field box. The text field takes the space between the icon and [end] (the eye button), so
 * that Right moves the focus from the text to the button.
 *
 * This is the value-based BasicTextField, deprecated for the state-based one: on Android it is the
 * one whose D-pad handling (arrows move the focus, OK opens the keyboard) was checked in foundation.
 */
@Suppress("DEPRECATION")
@Composable
private fun Field(
    value: String,
    onValueChange: (String) -> Unit,
    icon: ImageVector,
    placeholder: String,
    enabled: Boolean,
    keyboardType: KeyboardType,
    transformation: VisualTransformation,
    endPadding: Int,
    end: @Composable () -> Unit = {},
) {
    var focused by remember { mutableStateOf(false) }
    val password = transformation != VisualTransformation.None
    Row(
        Modifier
            .size(640.bp, 72.bp)
            .focusRing(focused, Corners.Card, ring = 5.bp)
            .background(if (focused) Colors.FieldFocused else Colors.Field, Corners.Card)
            .padding(start = 22.bp, end = endPadding.bp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.bp),
    ) {
        Icon(icon, 30.bp, Colors.Text)
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.weight(1f).onFocusChanged { focused = it.isFocused },
            enabled = enabled,
            singleLine = true,
            textStyle = if (password) Type.FieldPassword else Type.FieldValue,
            // The TV keyboard opens on OK, not when the focus arrives (boards SignPass, SignAddrKb).
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType, showKeyboardOnFocus = false),
            visualTransformation = transformation,
            cursorBrush = SolidColor(Colors.RingEnd),
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) BasicText(placeholder, style = Type.FieldPlaceholder.copy(color = Colors.FieldPlaceholder), maxLines = 1)
                    inner()
                }
            },
        )
        end()
    }
}

@Composable
private fun PasswordToggle(shown: Boolean, onShownChange: (Boolean) -> Unit, enabled: Boolean) {
    var focused by remember { mutableStateOf(false) }
    val label = stringResource(Res.string.show_password)
    Box(
        Modifier
            .enlarge(focused, 1.06f)
            .focusClick({ onShownChange(!shown) }, { focused = it }, enabled)
            .semantics {
                role = Role.Switch
                contentDescription = label
                toggleableState = ToggleableState(shown)
            }
            .size(48.bp)
            .focusRing(focused, Corners.Full, ring = 5.bp)
            .background(if (focused) Colors.Text else Color.Transparent, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(if (shown) Icons.Eye else Icons.EyeOff, 26.bp, if (focused) Color.Black else Colors.TextSecondary)
    }
}

/** Fields of a form that waits for the server (boards SignAddrWait, SignPassWait). */
private const val WAITING_ALPHA = 0.4f
