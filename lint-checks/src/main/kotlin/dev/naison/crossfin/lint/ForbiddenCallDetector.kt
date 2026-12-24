package dev.naison.crossfin.lint

import com.android.tools.lint.client.api.UElementHandler
import com.android.tools.lint.detector.api.Detector
import com.android.tools.lint.detector.api.JavaContext
import com.android.tools.lint.detector.api.SourceCodeScanner
import com.intellij.psi.PsiClass
import com.intellij.psi.PsiMember
import org.jetbrains.uast.UCallExpression
import org.jetbrains.uast.UElement
import org.jetbrains.uast.USimpleNameReferenceExpression

/** Functions, objects and properties the project's main code does not use, by qualified name. */
class ForbiddenCallDetector : Detector(), SourceCodeScanner {
    override fun getApplicableUastTypes(): List<Class<out UElement>> =
        listOf(UCallExpression::class.java, USimpleNameReferenceExpression::class.java)

    override fun createUastHandler(context: JavaContext): UElementHandler? {
        if (context.isTestSource) return null
        return object : UElementHandler() {
            override fun visitCallExpression(node: UCallExpression) {
                val callee = node.resolve() ?: return
                // runBlocking resolves to a method named runBlockingK: the name written is tried
                // too.
                report(node, names(callee, callee.name) + names(callee, node.methodName.orEmpty()))
            }

            override fun visitSimpleNameReferenceExpression(node: USimpleNameReferenceExpression) {
                if (node.identifier !in READS) return
                when (val resolved = node.resolve()) {
                    is PsiClass -> report(node, listOfNotNull(resolved.qualifiedName))
                    // A property of an object is read through its getter or its field.
                    is PsiMember -> report(node, names(resolved, node.identifier))
                }
            }

            /**
             * Class.member and Class.*; package.function for a top-level function, which the JVM
             * puts in a class named after its file.
             */
            private fun names(member: PsiMember, name: String): List<String> {
                val owner = member.containingClass?.qualifiedName ?: return emptyList()
                val file = owner.substringAfterLast('.').substringBefore("__").endsWith("Kt")
                return listOfNotNull(
                    "$owner.$name",
                    "$owner.*",
                    "${owner.substringBeforeLast('.')}.$name".takeIf { file },
                )
            }

            private fun report(node: UElement, names: List<String>) {
                val name = names.firstOrNull { it in FORBIDDEN } ?: return
                val rule = FORBIDDEN.getValue(name)
                val path = context.file.invariantSeparatorsPath
                if (rule.allowedIn.any { it in path }) return
                val shown = name.removeSuffix(".*")
                context.report(
                    ISSUE,
                    node,
                    context.getLocation(node),
                    "`$shown` is not used here: ${rule.instead} $ASK",
                )
            }
        }
    }

    /** What to write [instead], and the parts of a file path where the name is [allowedIn]. */
    private class Rule(val instead: String, vararg val allowedIn: String)

    companion object {
        private val LOGGER = Rule("call the project's logger.")
        private val DISPATCHER =
            Rule(
                "take the dispatcher from the project's dispatcher provider, so that a test can replace it.",
            )
        private val SCOPE =
            Rule(
                "use a scope that is given, such as `viewModelScope` or an injected one, so that its work stops with its owner.",
            )

        private val FORBIDDEN: Map<String, Rule> =
            mapOf(
                "kotlinx.coroutines.runBlocking" to
                    Rule("it blocks the thread. Make the caller a suspend function."),
                "kotlinx.coroutines.GlobalScope" to SCOPE,
                "kotlinx.coroutines.CoroutineScope" to SCOPE,
                "kotlinx.coroutines.MainScope" to SCOPE,
                "kotlinx.coroutines.Dispatchers.IO" to DISPATCHER,
                "kotlinx.coroutines.Dispatchers.Default" to DISPATCHER,
                "kotlinx.coroutines.Dispatchers.Main" to DISPATCHER,
                "kotlinx.coroutines.Dispatchers.Unconfined" to DISPATCHER,
                "kotlin.io.println" to LOGGER,
                "kotlin.io.print" to LOGGER,
                "android.util.Log.*" to LOGGER,
                "java.lang.Thread.sleep" to Rule("it blocks the thread. Use `delay`."),
                "kotlin.runCatching" to
                    Rule(
                        "it also catches the cancellation of the coroutine. Use `try` and catch " +
                            "the exceptions that are expected.",
                    ),
                "java.net.URL.openConnection" to
                    Rule(
                        "network requests are made by the data module and by the updater.",
                        "/data/",
                        "Updater",
                    ),
            )

        /** The names of [FORBIDDEN] that are read and not called. */
        private val READS = setOf("GlobalScope", "IO", "Default", "Main", "Unconfined")

        val ISSUE =
            issue(
                "CrossfinForbiddenCall",
                "A function, object or property the project does not use",
                "Some functions block a thread, start work nobody can stop, hide the " +
                    "cancellation of a coroutine, or go around the one place of the project " +
                    "that does the job. The message says what to write instead.",
                ForbiddenCallDetector::class.java,
            )
    }
}
