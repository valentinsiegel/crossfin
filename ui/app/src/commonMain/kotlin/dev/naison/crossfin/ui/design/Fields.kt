package dev.naison.crossfin.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import dev.naison.crossfin.ui.resources.Res
import dev.naison.crossfin.ui.resources.show_password
import org.jetbrains.compose.resources.stringResource

/**
 * Text field of the sign in forms, typed with the TV's keyboard. Label above, [icon] at the start.
 * Focused: ring only, the field stays dark. [enabled] false: dimmed while the form waits.
 * [onKeyboardClosed]: called when the keyboard opened from this field closes (board SignAddr checks
 * the address then).
 *
 * On a phone or a tablet (TbLSignCred, PhSignForm): no icon; a tap opens the system keyboard, and
 * the field being typed in has the gradient ring.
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
    onKeyboardClosed: (() -> Unit)? = null,
) {
    FieldLayout(label, modifier, enabled) {
        Field(
            value,
            onValueChange,
            icon,
            placeholder,
            enabled,
            keyboardType,
            VisualTransformation.None,
            endPadding = 22,
            onKeyboardClosed,
        )
    }
}

/** Password field with the eye button that shows or hides the password ([shown]). */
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
        val transformation =
            if (shown) VisualTransformation.None else PasswordVisualTransformation('•')
        Field(
            value,
            onValueChange,
            Icons.Lock,
            "",
            enabled,
            KeyboardType.Password,
            transformation,
            endPadding = 9,
            onKeyboardClosed = null,
        ) {
            PasswordToggle(shown, onShownChange, enabled)
        }
    }
}

/** Line under a field: an error in red, or a grey information line. */
@Composable
fun FormMessage(text: String, modifier: Modifier = Modifier, error: Boolean = true) {
    Row(
        modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.bp),
    ) {
        val color = if (error) Colors.Error else Colors.TextSecondary
        Icon(if (error) Icons.FormError else Icons.FormInfo, 26.bp, color)
        val style = if (error) Type.FormLine else Type.FormLine.copy(fontWeight = FontWeight.Normal)
        BasicText(text, style = style.copy(color = color))
    }
}

/** "Connecting to …", "Signing in…": white line with a wait icon. */
@Composable
fun FormWaiting(text: String, modifier: Modifier = Modifier, spinning: Boolean = false) {
    Row(
        modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.bp),
    ) {
        Icon(Icons.FormWaiting, 26.bp, Colors.Text, if (spinning) Modifier.spin() else Modifier)
        BasicText(text, style = Type.FormLine)
    }
}

/** Reason under a button that cannot be used ("Quick Connect is turned off on this server"). */
@Composable
fun FormNote(text: String, modifier: Modifier = Modifier) {
    BasicText(text, modifier, style = Type.FormNote.copy(color = Colors.TextSecondary))
}

@Composable
private fun FieldLayout(
    label: String,
    modifier: Modifier,
    enabled: Boolean,
    field: @Composable () -> Unit,
) {
    val touch = LocalTouch.current
    val phone = LocalPhone.current
    Column(
        modifier
            .then(if (touch) Modifier.formWidth() else Modifier.width(FORM_WIDTH))
            .alpha(if (enabled) 1f else WAITING_ALPHA),
        verticalArrangement =
            Arrangement.spacedBy(if (phone) 2.tdp else if (touch) 4.tdp else 8.bp),
    ) {
        if (touch) {
            val style =
                Type.FieldLabel.copy(
                    color = Colors.TextSecondary,
                    fontSize = if (phone) 13.tsp else 14.tsp,
                    lineHeight = 20.tsp,
                    fontWeight = FontWeight.Normal,
                )
            BasicText(label, Modifier.padding(start = 6.tdp), style = style)
        } else {
            BasicText(label, style = Type.FieldLabel)
        }
        field()
    }
}

/**
 * The field box. The text area takes the space between the icon and [end] (the eye button), so that
 * Right moves the focus from the text to the button.
 *
 * On the TV the D-pad focus and the typing are two steps (boards SignAddr, SignAddrKb, SignPass):
 * the text area takes the focus without the keyboard, OK opens it, and when the keyboard closes the
 * focus comes back to the text area. The value-based BasicTextField opens the keyboard as soon as
 * it has the focus (it ignores showKeyboardOnFocus), so it can take the focus only after OK.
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
    onKeyboardClosed: (() -> Unit)?,
    end: @Composable () -> Unit = {},
) {
    var areaFocused by remember { mutableStateOf(false) }
    var typing by remember { mutableStateOf(false) }
    val area = remember { FocusRequester() }
    val text = remember { FocusRequester() }
    val focused = areaFocused || typing
    val currentOnKeyboardClosed by rememberUpdatedState(onKeyboardClosed)
    val focusManager = LocalFocusManager.current
    val touch = LocalTouch.current
    LaunchedEffect(typing) { if (typing) text.requestFocus() }
    // Closed with the keyboard's own keys (Back, Done): the focus comes back to the text area. By
    // touch nothing keeps the focus, so that the ring goes with the keyboard.
    fun keyboardClosed() {
        if (typing) {
            typing = false
            if (touch) focusManager.clearFocus() else area.requestFocus()
            currentOnKeyboardClosed?.invoke()
        }
    }
    KeyboardClosedEffect(::keyboardClosed)
    val password = transformation != VisualTransformation.None
    // The text of a field on a phone or a tablet: 16 dp (TbLSignCred).
    val touchValue = Type.FieldValue.copy(fontSize = 16.tsp, fontWeight = FontWeight.Normal)
    val box =
        if (touch)
            Modifier.formWidth()
                .height(if (LocalPhone.current) 52.tdp else 56.tdp)
                .touchField(focused, if (focused) Colors.FieldFocused else Colors.Field)
                .padding(
                    start = if (LocalPhone.current) 14.tdp else 16.tdp,
                    end = if (LocalPhone.current) 2.tdp else 6.tdp,
                )
        else
            Modifier.size(FORM_WIDTH, 72.bp)
                .focusRing(focused, Corners.Card, ring = 5.bp)
                .background(if (focused) Colors.FieldFocused else Colors.Field, Corners.Card)
                .padding(start = 22.bp, end = endPadding.bp)
    Row(
        box,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.bp),
    ) {
        if (!touch) Icon(icon, 30.bp, Colors.Text)
        Box(
            Modifier.weight(1f)
                .then(
                    if (touch) Modifier.fillMaxHeight().openOnTap(enabled) { typing = true }
                    else Modifier,
                )
                .focusRequester(area)
                .onFocusChanged { areaFocused = it.isFocused }
                .onKeyEvent {
                    if (!enabled || !areaFocused || it.key !in OK_KEYS) return@onKeyEvent false
                    if (it.type == KeyEventType.KeyUp) typing = true
                    true
                }
                .focusable(enabled),
            contentAlignment = Alignment.CenterStart,
        ) {
            // The cursor at the end, also for a value set from outside: a text longer than the
            // field shows its end (board SignPassLong).
            var field by remember { mutableStateOf(TextFieldValue(value, TextRange(value.length))) }
            if (field.text != value) field = TextFieldValue(value, TextRange(value.length))
            BasicTextField(
                value = field,
                onValueChange = {
                    field = it
                    if (it.text != value) onValueChange(it.text)
                },
                modifier =
                    Modifier.focusRequester(text)
                        .focusProperties { canFocus = typing }
                        // A keyboard that reports no insets closes unseen, and the text keeps the
                        // focus. Up and Down then reach it, which an open keyboard keeps for
                        // itself: they leave the field.
                        .onPreviewKeyEvent {
                            val direction =
                                when (it.key) {
                                    Key.DirectionUp -> FocusDirection.Up
                                    Key.DirectionDown -> FocusDirection.Down
                                    else -> return@onPreviewKeyEvent false
                                }
                            if (it.type == KeyEventType.KeyDown) focusManager.moveFocus(direction)
                            true
                        }
                        // The focus moved away while typing, or a keyboard that reports no insets:
                        // typing ends here.
                        .onFocusChanged {
                            if (!it.isFocused && typing) {
                                typing = false
                                currentOnKeyboardClosed?.invoke()
                            }
                        },
                enabled = enabled,
                singleLine = true,
                textStyle =
                    when {
                        touch -> touchValue
                        password -> Type.FieldPassword
                        else -> Type.FieldValue
                    },
                // A name or an address: the keyboard corrects no word.
                keyboardOptions =
                    KeyboardOptions(autoCorrectEnabled = false, keyboardType = keyboardType),
                // Done reaches the app, Back does not.
                keyboardActions = KeyboardActions(onDone = { keyboardClosed() }),
                visualTransformation = transformation,
                cursorBrush = SolidColor(Colors.RingEnd),
                decorationBox = { inner ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (value.isEmpty())
                            BasicText(
                                placeholder,
                                style =
                                    (if (touch) touchValue else Type.FieldPlaceholder).copy(
                                        color = Colors.FieldPlaceholder,
                                    ),
                                maxLines = 1,
                            )
                        inner()
                    }
                },
            )
        }
        end()
    }
}

/**
 * The box of a text field on a phone or a tablet, filled with [fill]; the gradient ring of the one
 * being typed in ([typing]) is the 2 dp around it, inside this element (TbLSignCred, TbLSearch).
 */
internal fun Modifier.touchField(typing: Boolean, fill: Color): Modifier =
    then(
            if (typing) Modifier.background(Brush.linearGradient(RingColors), TOUCH_RING)
            else Modifier,
        )
        .padding(2.tdp)
        .background(fill, TouchCorners.Card)

/** By touch a tap on the text of a field opens the keyboard at once ([open]). */
private fun Modifier.openOnTap(enabled: Boolean, open: () -> Unit): Modifier =
    pointerInput(enabled) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            if (enabled && waitForUpOrCancellation(PointerEventPass.Initial) != null) open()
        }
    }

/**
 * Calls [onClosed] when the keyboard hides. Back closes the keyboard without the app receiving it:
 * only the window insets tell. On Android they need an edge-to-edge window.
 */
@Composable
internal fun KeyboardClosedEffect(onClosed: () -> Unit) {
    val ime = WindowInsets.ime
    val density = LocalDensity.current
    val currentOnClosed by rememberUpdatedState(onClosed)
    LaunchedEffect(ime, density) {
        var shown = false
        snapshotFlow { ime.getBottom(density) > 0 }
            .collect { open ->
                if (!open && shown) currentOnClosed()
                shown = open
            }
    }
}

@Composable
private fun PasswordToggle(shown: Boolean, onShownChange: (Boolean) -> Unit, enabled: Boolean) {
    var focused by remember { mutableStateOf(false) }
    val label = stringResource(Res.string.show_password)
    val touch = LocalTouch.current
    Box(
        Modifier.focusClick({ onShownChange(!shown) }, { focused = it }, enabled, enlarge = 1.06f)
            .semantics {
                role = Role.Switch
                contentDescription = label
                toggleableState = ToggleableState(shown)
            }
            .size(if (touch) 44.tdp else 48.bp)
            .focusRing(focused, Corners.Full, ring = 5.bp)
            .background(if (focused) Colors.Text else Color.Transparent, CircleShape)
            // Board SignCred: password shown, focus elsewhere.
            .selectedOutline(shown && !focused, Corners.Full),
        contentAlignment = Alignment.Center,
    ) {
        val color =
            when {
                focused -> Color.Black
                shown -> Colors.Text
                else -> Colors.TextSecondary
            }
        Icon(if (shown) Icons.Eye else Icons.EyeOff, if (touch) 20.tdp else 26.bp, color)
    }
}

/** Fields of a form that waits for the server (boards SignAddrWait, SignPassWait). */
private const val WAITING_ALPHA = 0.4f

/** Width of the fields and of the buttons of a form. */
internal val FORM_WIDTH = 640.bp

/**
 * The same by touch: 420 dp on a tablet (TbLSignCred); on a phone, the width of the column it is in
 * (PhSignForm).
 */
@Composable
fun Modifier.formWidth(): Modifier = if (LocalPhone.current) fillMaxWidth() else width(420.tdp)

private val TOUCH_RING = RoundedCornerShape(12.tdp)
