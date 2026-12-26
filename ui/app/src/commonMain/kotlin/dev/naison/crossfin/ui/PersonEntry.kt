package dev.naison.crossfin.ui

import dev.naison.crossfin.core.Credit
import dev.naison.crossfin.core.ImageUrls
import dev.naison.crossfin.ui.design.ImageSize
import dev.naison.crossfin.ui.design.url

/** A cast or guest card of the show and film details, and of the player. */
data class PersonEntry(
    val personId: String,
    val name: String,
    val role: String?,
    val image: String?,
)

fun Credit.toEntry(images: ImageUrls) =
    PersonEntry(personId, name, character, images.url(image, ImageSize.Person))
