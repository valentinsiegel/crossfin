package dev.naison.crossfin.core

/**
 * Writes [message] and [cause] to the device log, for a developer. The only way the project's code
 * writes there, and only in debug builds: the release build removes the line.
 *
 * [message] is a fixed text with numbers, codes or format names: never an address, a title, a name
 * of a user or a [Secret]. A [cause] whose own message can hold one of these (a file that cannot be
 * decoded) is left out.
 */
expect fun log(message: String, cause: Throwable? = null)
