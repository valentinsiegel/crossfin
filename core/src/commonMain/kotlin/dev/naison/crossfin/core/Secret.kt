package dev.naison.crossfin.core

import kotlin.jvm.JvmInline
import kotlinx.serialization.Serializable

/**
 * A value that gives access to an account: a password, an access token, the header that carries the
 * token. A log line, a string template or the toString of a class that holds it prints "Secret",
 * never the value. Saved as the plain text.
 */
@Serializable
@JvmInline
value class Secret(private val value: String) {
    /** The value itself, for the call that sends it or the field that edits it. */
    fun reveal(): String = value

    override fun toString(): String = "Secret"
}
