package dev.naison.crossfin.ui.signin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import dev.naison.crossfin.ui.design.Colors
import dev.naison.crossfin.ui.design.IconButton
import dev.naison.crossfin.ui.design.Icons
import dev.naison.crossfin.ui.design.LocalTouch
import dev.naison.crossfin.ui.design.TOUCH_FORM_WIDTH
import dev.naison.crossfin.ui.design.Type
import dev.naison.crossfin.ui.design.bp
import dev.naison.crossfin.ui.design.tdp
import dev.naison.crossfin.ui.design.touchMargin
import dev.naison.crossfin.ui.design.touchTop
import dev.naison.crossfin.ui.design.tsp
import dev.naison.crossfin.ui.resources.Res
import dev.naison.crossfin.ui.resources.back
import org.jetbrains.compose.resources.stringResource

/** Back button of a sign in screen on a phone or a tablet, at the screen's margin (TbLSignCred). */
@Composable
internal fun BoxScope.TouchBack(onBack: () -> Unit) {
    BoxWithConstraints(Modifier.matchParentSize()) {
        val portrait = maxHeight > maxWidth
        IconButton(
            Icons.Back,
            stringResource(Res.string.back),
            onBack,
            Modifier.padding(start = touchMargin(portrait), top = touchTop(portrait)),
            Colors.TopBarButton,
        )
    }
}

/**
 * A form on a phone or a tablet (TbLSignCred, TbPSignCred): a column of 420 dp in the centre, 40 dp
 * from the top in landscape, where the keyboard takes the lower part, and 260 dp in portrait. No
 * avatar; the [title] at the left, an optional [status] line, the [fields] and the [buttons]. It
 * scrolls under a finger when the keyboard leaves it too little room.
 */
@Composable
internal fun TouchFormScreen(
    title: String,
    onBack: () -> Unit,
    status: (@Composable () -> Unit)?,
    fields: @Composable ColumnScope.() -> Unit,
    buttons: @Composable ColumnScope.() -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val portrait = maxHeight > maxWidth
        TouchBack(onBack)
        Column(
            Modifier.align(Alignment.TopCenter)
                .fillMaxHeight()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(top = if (portrait) 260.tdp else 40.tdp, bottom = 24.tdp)
                .width(TOUCH_FORM_WIDTH),
        ) {
            BasicText(
                title,
                Modifier.padding(start = 6.tdp),
                style = Type.FormTitle.copy(fontSize = 32.tsp, lineHeight = 40.tsp),
                // "Connectez-vous à votre serveur" is wider than the form.
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (status != null) Box(Modifier.padding(top = 12.bp)) { status() }
            Column(
                Modifier.padding(top = 20.tdp),
                verticalArrangement = Arrangement.spacedBy(14.tdp),
                content = fields,
            )
            Column(
                Modifier.padding(top = 24.tdp),
                verticalArrangement = Arrangement.spacedBy(10.tdp),
                content = buttons,
            )
        }
    }
}

/**
 * The size of a button of a form: on a phone or a tablet, 420 × 48 dp as the fields (TbLSignCred).
 */
@Composable
internal fun Modifier.formButton(): Modifier =
    if (LocalTouch.current) size(TOUCH_FORM_WIDTH, 48.tdp) else this
