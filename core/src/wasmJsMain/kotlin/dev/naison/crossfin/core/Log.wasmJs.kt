package dev.naison.crossfin.core

actual fun log(message: String, cause: Throwable?) {
    println(if (cause == null) message else "$message: $cause")
}
