package dev.naison.crossfin.ui.design

/**
 * On a composable that also composes its content for a value that is going away. Its content lambda
 * gets what it shows from the lambda's parameter: a variable of the enclosing function holds the
 * new state. The lint check CrossfinOldContentOuterRead reports the calls that do not.
 */
@Target(AnnotationTarget.FUNCTION)
@Retention(AnnotationRetention.BINARY)
annotation class KeepsOldContent
