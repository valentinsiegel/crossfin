package dev.naison.crossfin.konsist

import com.lemonappdev.konsist.api.Konsist
import com.lemonappdev.konsist.api.container.KoScope
import com.lemonappdev.konsist.api.declaration.KoFileDeclaration
import com.lemonappdev.konsist.api.provider.KoLocationProvider
import com.lemonappdev.konsist.api.provider.KoNameProvider
import com.lemonappdev.konsist.api.provider.KoTextProvider
import java.io.File
import org.junit.Rule
import org.junit.rules.TestName

internal const val APP = "dev.naison.crossfin"
internal const val ASK =
    "Do not add an entry to a known-list or a suppression without the owner's agreement."

internal val root = File(Konsist.projectRootPath)

/** The scanned modules, as paths from the root. The build script gives them. */
internal val modules = System.getProperty("modules").split(',')

internal val all = Konsist.scopeFromDirectories(modules.map { "$it/src" })
internal val main = all.slice { !it.sourceSetName.contains("test", ignoreCase = true) }
internal val tests = all - main

internal fun KoScope.module(path: String) = slice { it.rel.startsWith("$path/") }

internal val core = main.module("core")
internal val data = main.module("data/jellyfin")
internal val ui = main.module("ui/app")

internal val KoFileDeclaration.rel: String
    get() = path.removePrefix("$root/")

/**
 * A place that breaks a rule. [key] names it in a known-list: the file and a name, no line number,
 * so the entry stays valid when the code moves. [at] is `path:line`.
 */
internal data class Place(val key: String, val at: String)

internal fun KoLocationProvider.place(name: String): Place {
    val at = location.removePrefix("$root/").substringBeforeLast(':')
    return Place("${at.substringBeforeLast(':')} $name", at)
}

/** Fails when a rule has nothing to look at: the rule would pass without checking anything. */
internal fun <T> List<T>.some(what: String): List<T> = apply {
    if (isEmpty()) throw AssertionError("Found no $what: the rule checks nothing. Repair the rule.")
}

/**
 * The failure message of a rule, or null when [found] and [known] hold the same places. A place
 * that is not in [known] fails, and so does an entry of [known] that no longer breaks the rule: a
 * known-list only gets shorter.
 */
internal fun problem(
    rule: String,
    why: String,
    instead: String,
    found: List<Place>,
    known: Set<String>,
): String? {
    val new = found.filter { it.key !in known }
    val fixed = known - found.map { it.key }.toSet()
    if (new.isEmpty() && fixed.isEmpty()) return null
    return buildString {
        appendLine("Rule: $rule.")
        appendLine("Why: $why")
        appendLine("Write instead: $instead")
        if (new.isNotEmpty()) appendLine("Places that break the rule:")
        new.forEach {
            appendLine("  ${it.at}  ${it.key.removePrefix(it.at.substringBefore(':')).trim()}")
        }
        if (fixed.isNotEmpty()) appendLine("No longer breaking the rule, remove from the list:")
        fixed.forEach { appendLine("  $it") }
        append(ASK)
    }
}

/** Base of the rule classes: the name of the test is the rule. */
abstract class Rules {
    @get:Rule val test = TestName()

    internal fun check(
        why: String,
        instead: String,
        found: List<Place>,
        known: Set<String> = emptySet(),
    ) {
        problem(test.methodName, why, instead, found, known)?.let { throw AssertionError("\n$it") }
    }
}

/**
 * This Kotlin text with its comments replaced by spaces, and the content of its string literals too
 * unless [keepStrings]. Code inside `${ }` is kept. Line numbers do not change.
 */
internal fun String.codeOnly(keepStrings: Boolean = false): String {
    val out = StringBuilder(length)
    // The string literals being read, by their quote, and "{" for each open brace inside one.
    val open = ArrayDeque<String>()
    var i = 0
    fun keep(count: Int) = repeat(count) { out.append(this[i++]) }
    fun drop(count: Int) = repeat(count) { out.append(if (this[i++] == '\n') '\n' else ' ') }
    fun until(end: String) = indexOf(end, i).let { if (it < 0) length - i else it - i }
    while (i < length) {
        val quote = open.lastOrNull()?.takeIf { it != "{" }
        when {
            quote != null && startsWith("\${", i) -> keep(2).also { open.addLast("{") }
            quote == "\"" && this[i] == '\\' -> if (keepStrings) keep(2) else drop(2)
            quote != null && startsWith(quote, i) -> keep(quote.length).also { open.removeLast() }
            quote != null -> if (keepStrings) keep(1) else drop(1)
            startsWith("//", i) -> drop(until("\n"))
            startsWith("/*", i) -> drop(minOf(length - i, until("*/") + 2))
            startsWith("\"\"\"", i) -> keep(3).also { open.addLast("\"\"\"") }
            this[i] == '"' -> keep(1).also { open.addLast("\"") }
            this[i] == '\'' -> keep(CHAR.matchAt(this, i)?.value?.length ?: 1)
            this[i] == '{' && open.isNotEmpty() -> keep(1).also { open.addLast("{") }
            this[i] == '}' && open.isNotEmpty() -> keep(1).also { open.removeLast() }
            else -> keep(1)
        }
    }
    return out.toString()
}

private val CHAR = Regex("""'(\\.[^']*|[^\\'])'""")

/**
 * The places where [pattern] matches the code of these files (see [codeOnly]), one for each
 * top-level declaration. Its key is the file, the declaration and, above one, the number of lines
 * that match: `x3`.
 */
internal fun KoScope.matches(pattern: Regex, keepStrings: Boolean = false): List<Place> =
    files.flatMap { file ->
        val declarations =
            file.declarations(includeNested = false, includeLocal = false).mapNotNull {
                if (it !is KoLocationProvider || it !is KoTextProvider) return@mapNotNull null
                val first = it.location.substringBeforeLast(':').substringAfterLast(':').toInt()
                (first until first + it.text.lines().size) to (it as? KoNameProvider)?.name
            }
        file.text
            .codeOnly(keepStrings)
            .lines()
            .withIndex()
            .filter { pattern.containsMatchIn(it.value) }
            .groupBy({ (index) -> declarations.firstOrNull { index + 1 in it.first }?.second }) {
                it.index + 1
            }
            .map { (name, lines) ->
                val count = if (lines.size > 1) " x${lines.size}" else ""
                Place(
                    "${file.rel} ${name ?: "(file)"}$count",
                    "${file.rel}:${lines.joinToString(",")}",
                )
            }
    }
