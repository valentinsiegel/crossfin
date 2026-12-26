package dev.naison.crossfin.ui.design

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shadow
import coil3.Bitmap
import coil3.Image
import coil3.size.Size
import coil3.transform.Transformation

/** Gives the logo as it is. */
internal actual val CropTransparentMargins: Transformation =
    object : Transformation() {
        override val cacheKey = "cropTransparentMargins"

        override suspend fun transform(input: Bitmap, size: Size): Bitmap = input
    }

/** Draws no shadow. */
internal actual fun Modifier.imageShadow(image: Image?, shadow: Shadow): Modifier = this
