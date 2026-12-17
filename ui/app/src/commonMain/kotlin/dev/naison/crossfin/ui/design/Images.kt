package dev.naison.crossfin.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import coil3.compose.AsyncImage

/** What a picture shows, to choose its "no picture" icon (board ShImgKinds). */
enum class ImageKind(internal val icon: androidx.compose.ui.graphics.vector.ImageVector, internal val iconSize: Int) {
    Film(Icons.NoImageFilm, 72),
    Show(Icons.NoImageShow, 72),
    Episode(Icons.NoImageEpisode, 64),
    Person(Icons.NoImagePerson, 72),
}

/**
 * Picture of an item, cropped to fill its box. [model] is what Coil loads (usually a URL); with no
 * model, or when loading fails, the box shows the "no picture" icon of [kind]. While the picture
 * loads, the box stays empty.
 */
@Composable
fun ItemImage(
    model: Any?,
    kind: ImageKind,
    modifier: Modifier = Modifier,
    alpha: Float = 1f,
    iconSize: Dp = kind.iconSize.bp,
    shape: Shape = Corners.Card,
) {
    var failed by remember(model) { mutableStateOf(false) }
    Box(modifier.clip(shape).background(Colors.ImageBox), contentAlignment = Alignment.Center) {
        if (model == null || failed) {
            Icon(kind.icon, iconSize, Colors.NoImageIcon)
        } else {
            AsyncImage(
                model = model,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                alpha = alpha,
                onError = { failed = true },
            )
        }
    }
}

/** Photo at the top left of the cast detail: 232×348 px, larger "no picture" icon. */
@Composable
fun Portrait(model: Any?, modifier: Modifier = Modifier) {
    ItemImage(model, ImageKind.Person, modifier.size(232.bp, 348.bp), iconSize = 104.bp)
}
