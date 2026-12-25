package dev.naison.crossfin.ui.design

import androidx.compose.animation.core.animate
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import coil3.decode.DataSource
import dev.naison.crossfin.core.Image
import dev.naison.crossfin.core.ImageUrls
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Size in pixels asked of the server for each kind of picture: the largest any screen draws at
 * 1080p, so that every screen shares the same picture in the cache and scales it down.
 */
enum class Picture(val width: Int, val height: Int) {
    /**
     * Film and show posters: rows of Home, Search and the cast detail; the library grid draws them
     * smaller.
     */
    Poster(208, 312),

    /** Landscape pictures of episodes and of "Continue watching". */
    Still(396, 225),

    /** Person photos: the cast detail's portrait; the cast cards draw them smaller. */
    Person(232, 348),

    /**
     * Full screen in the player while it loads; Home and the detail screens draw it at 1280 × 720.
     */
    Backdrop(1920, 1080),

    /** Twice the largest logo box (detail screens), for 4K TVs. */
    Logo(1440, 400),
}

/** URL of [image] at the size of [picture]; null without an image. */
fun ImageUrls.url(image: Image?, picture: Picture): String? = image?.let {
    url(it, picture.width, picture.height)
}

/** What a picture shows, to choose its "no picture" icon (board ShImgKinds). */
enum class ImageKind(
    internal val icon: ImageVector,
    internal val iconSize: Int,
) {
    Film(Icons.NoImageFilm, 72),
    Show(Icons.NoImageShow, 72),
    Episode(Icons.NoImageEpisode, 64),
    Person(Icons.NoImagePerson, 72),
}

/**
 * A picture that arrives after its screen fades in at Normal (AnImgNorm); one already in the memory
 * cache when its screen appears, and every picture at Minimal (AnImgMin), shows at once. Give
 * [arrived] to the picture's onSuccess and [modifier] to the picture.
 */
@Stable
class LateFade internal constructor(private val scope: CoroutineScope, private val motion: Motion) {
    private var alpha by mutableFloatStateOf(1f)
    private var job: Job? = null

    /** Draws the picture at its fade's opacity; nothing at Minimal and None. */
    val modifier: Modifier =
        if (motion == Motion.Normal) Modifier.graphicsLayer { alpha = this@LateFade.alpha }
        else Modifier

    fun arrived(success: AsyncImagePainter.State.Success) {
        if (motion != Motion.Normal || success.result.dataSource == DataSource.MEMORY_CACHE) return
        job?.cancel()
        alpha = 0f
        job = scope.launch {
            animate(0f, 1f, animationSpec = ease(AnImg.NORMAL)) { value, _ -> alpha = value }
        }
    }
}

/** The [LateFade] of a picture loaded from [model]. */
@Composable
fun rememberLateFade(model: Any?): LateFade {
    val scope = rememberCoroutineScope()
    val motion = LocalMotion.current
    return remember(model, scope, motion) { LateFade(scope, motion) }
}

/**
 * Picture of an item, cropped to fill its box. [model] is what Coil loads (usually a URL); with no
 * model, or when loading fails, the box shows the "no picture" icon of [kind]. While the picture
 * loads, the box stays empty; a late picture fades in ([LateFade]).
 */
@Composable
fun ItemImage(
    model: String?,
    kind: ImageKind,
    modifier: Modifier = Modifier,
    alpha: Float = 1f,
    iconSize: Dp = kind.iconSize.bp,
    shape: Shape = Corners.Card,
) {
    var failed by remember(model) { mutableStateOf(false) }
    val fade = rememberLateFade(model)
    Box(modifier.clip(shape).background(Colors.ImageBox), contentAlignment = Alignment.Center) {
        if (model == null || failed) {
            Icon(kind.icon, iconSize, Colors.NoImageIcon)
        } else {
            AsyncImage(
                model = model,
                contentDescription = null,
                modifier = Modifier.fillMaxSize().then(fade.modifier),
                contentScale = ContentScale.Crop,
                alpha = alpha,
                onSuccess = fade::arrived,
                onError = { failed = true },
            )
        }
    }
}

/** Photo at the top left of the cast detail: 232×348 px, larger "no picture" icon. */
@Composable
fun Portrait(model: String?, modifier: Modifier = Modifier) {
    ItemImage(model, ImageKind.Person, modifier.size(232.bp, 348.bp), iconSize = 104.bp)
}
