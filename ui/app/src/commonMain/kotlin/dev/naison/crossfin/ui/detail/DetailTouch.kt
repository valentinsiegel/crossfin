package dev.naison.crossfin.ui.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import coil3.compose.AsyncImage
import dev.naison.crossfin.ui.design.Colors
import dev.naison.crossfin.ui.design.Corners
import dev.naison.crossfin.ui.design.LocalDisplay
import dev.naison.crossfin.ui.design.LocalPhone
import dev.naison.crossfin.ui.design.Logo
import dev.naison.crossfin.ui.design.Placeholder
import dev.naison.crossfin.ui.design.Type
import dev.naison.crossfin.ui.design.placeholderFill
import dev.naison.crossfin.ui.design.rememberLateFade
import dev.naison.crossfin.ui.design.sized
import dev.naison.crossfin.ui.design.tdp
import dev.naison.crossfin.ui.resources.Res
import dev.naison.crossfin.ui.resources.loading
import org.jetbrains.compose.resources.stringResource

/*
 * Parts that the show, film and cast details share on a phone or a tablet (boards TbLShow, TbPShow,
 * TbLFilm, TbPFilm, TbLPerson, TbPPerson). Sizes are the boards' dp.
 */

/**
 * Picture at the top of the show and film details, cropped to fill [modifier]'s box, under
 * [shades]. Grey while it loads, without one, or with "Background images" off.
 */
@Composable
internal fun TouchBackdrop(
    model: String?,
    modifier: Modifier,
    shades: @Composable BoxScope.() -> Unit,
) {
    Box(modifier.clipToBounds().background(Colors.Backdrop)) {
        if (model != null && LocalDisplay.current.backgroundImages) {
            val fade = rememberLateFade(model)
            AsyncImage(
                model,
                null,
                Modifier.fillMaxSize().then(fade.modifier),
                contentScale = ContentScale.Crop,
                onSuccess = fade::arrived,
            )
        }
        shades()
    }
}

/**
 * The picture of the show and film details in portrait (boards TbPShow, TbPFilm): the screen's
 * [width], 16:9 or [height] high, its lower part ([shade]) fading to black behind the texts.
 */
@Composable
internal fun TouchPortraitBackdrop(
    model: String?,
    width: Dp,
    height: Dp = touchPortraitImage(width),
    shade: Dp = height * 2 / 3,
) {
    TouchBackdrop(model, Modifier.size(width, height)) {
        Box(
            Modifier.align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(shade)
                .background(PORTRAIT_SHADE),
        )
    }
}

/**
 * The picture of the show and film details of a phone: the screen's width, 300 dp high (PhShow1,
 * PhFilm1). The header starts [PHONE_HEADER_TOP] from its top.
 */
@Composable
internal fun PhoneBackdrop(model: String?) =
    TouchBackdrop(model, Modifier.fillMaxWidth().height(300.tdp)) {
        PhoneImageShades(top = 100, topShade = Colors.PhoneDetailTopShade, bottom = 220)
    }

/** Top of the header of the show and film details of a phone. */
internal val PHONE_HEADER_TOP = 180.tdp

/** The shades of a picture at the top of a phone's screen, [top] and [bottom] dp high. */
@Composable
internal fun BoxScope.PhoneImageShades(top: Int, topShade: Color, bottom: Int) {
    Box(
        Modifier.align(Alignment.TopCenter)
            .fillMaxWidth()
            .height(top.tdp)
            .background(Brush.verticalGradient(listOf(topShade, Color.Transparent))),
    )
    Box(
        Modifier.align(Alignment.BottomCenter)
            .fillMaxWidth()
            .height(bottom.tdp)
            .background(PORTRAIT_SHADE),
    )
}

/** Height of the show's [TouchPortraitBackdrop]; the header starts 120 dp above its bottom. */
internal fun touchPortraitImage(width: Dp): Dp = width * 9 / 16

/**
 * Title of the show and film details: the logo at the bottom left of a box 67 dp high (100 dp in
 * [portrait]), 480 dp wide at most; else the text, on two lines at most. On a phone the box is 68
 * dp high and the logo 220 × 60 dp at most (PhShow1).
 */
@Composable
internal fun TouchTitle(title: String, logo: String?, portrait: Boolean) {
    var failed by remember(logo) { mutableStateOf(false) }
    val phone = LocalPhone.current
    val height =
        when {
            phone -> 68
            portrait -> 100
            else -> 67
        }
    Box(Modifier.heightIn(min = height.tdp), contentAlignment = Alignment.BottomStart) {
        // The logo's sizes are board px of the TV: 1.5 per dp.
        if (logo != null && !failed) {
            if (phone) Logo(logo, title, 330, 90, { failed = true })
            else Logo(logo, title, 720, height * 3 / 2, { failed = true })
        } else if (phone) PhoneTitle(title)
        else
            BasicText(
                title,
                style = Type.DetailTitle,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
    }
}

/** A title of a phone without a logo, on two lines at most. No board: the title of PhSignServer. */
@Composable
internal fun PhoneTitle(title: String) {
    BasicText(
        title,
        style = Type.DetailTitle.sized(28, 34),
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
}

/**
 * Grey blocks in place of the header of the show and film details while they load: title, facts,
 * three lines of summary and two buttons, as the TV draws them (boards SdLoad, FiLoad). [title] and
 * [facts]: what the opener knows shows instead of its block (board SdLoadKnown).
 */
@Composable
internal fun TouchHeaderLoading(
    portrait: Boolean,
    title: (@Composable () -> Unit)? = null,
    facts: String? = null,
) {
    val label = stringResource(Res.string.loading)
    val phone = LocalPhone.current
    Column(Modifier.semantics { contentDescription = label }) {
        if (title != null) title()
        else
            Box(
                Modifier.height(if (portrait && !phone) 100.tdp else if (phone) 68.tdp else 67.tdp),
                contentAlignment = Alignment.BottomStart,
            ) {
                Placeholder(if (phone) 200.tdp else 290.tdp, if (phone) 32.tdp else 38.tdp)
            }
        if (facts.isNullOrEmpty()) Placeholder(250.tdp, 12.tdp, Modifier.padding(top = 14.tdp))
        else
            BasicText(
                facts,
                Modifier.padding(top = 10.tdp),
                style = if (phone) Type.DetailMeta.sized(13, 20) else Type.DetailMeta,
                maxLines = 1,
            )
        (if (phone) listOf(320, 260, 290) else listOf(480, 360, 420)).forEachIndexed { i, width ->
            Placeholder(width.tdp, 12.tdp, Modifier.padding(top = if (i == 0) 22.tdp else 12.tdp))
        }
        Row(
            Modifier.padding(top = 28.tdp),
            horizontalArrangement = Arrangement.spacedBy(if (phone) 10.tdp else 12.tdp),
        ) {
            if (phone) {
                Box(Modifier.weight(1f).height(48.tdp).placeholderFill(Corners.Full))
                Placeholder(48.tdp, 48.tdp)
                return@Row
            }
            Placeholder(190.tdp, 48.tdp)
            Placeholder(130.tdp, 48.tdp)
        }
    }
}

/** Black over the lower part of a portrait picture: 80 % at 40 % of its height from the bottom. */
internal val PORTRAIT_SHADE =
    Brush.verticalGradient(0f to Color.Transparent, 0.6f to Colors.TouchShade, 1f to Color.Black)
