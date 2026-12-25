package dev.naison.crossfin.lint

import com.android.tools.lint.client.api.UElementHandler
import com.android.tools.lint.detector.api.Detector
import com.android.tools.lint.detector.api.JavaContext
import com.android.tools.lint.detector.api.SourceCodeScanner
import com.intellij.psi.PsiClass
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiMember
import org.jetbrains.uast.UCallExpression
import org.jetbrains.uast.UCallableReferenceExpression
import org.jetbrains.uast.UElement
import org.jetbrains.uast.UImportStatement
import org.jetbrains.uast.USimpleNameReferenceExpression
import org.jetbrains.uast.getParentOfType

/** Functions, objects and properties the project's main code does not use, by qualified name. */
class ForbiddenCallDetector : Detector(), SourceCodeScanner {
    override fun getApplicableUastTypes(): List<Class<out UElement>> =
        listOf(
            UCallExpression::class.java,
            USimpleNameReferenceExpression::class.java,
            UCallableReferenceExpression::class.java,
        )

    override fun createUastHandler(context: JavaContext): UElementHandler? {
        if (context.isTestSource) return null
        return object : UElementHandler() {
            override fun visitCallExpression(node: UCallExpression) =
                reference(node, node.resolve(), node.methodName)

            override fun visitSimpleNameReferenceExpression(node: USimpleNameReferenceExpression) {
                if (node.getParentOfType<UImportStatement>() == null) {
                    reference(node, node.resolve(), node.identifier)
                }
            }

            override fun visitCallableReferenceExpression(node: UCallableReferenceExpression) =
                reference(node, node.resolve(), node.callableName)

            /**
             * The names come from what [node] resolves to, so an import alias or a typealias does
             * not hide it. A property is read through a getter. runBlocking resolves to a method
             * named runBlockingK: the name [written] is tried too.
             */
            private fun reference(node: UElement, resolved: PsiElement?, written: String?) {
                when (resolved) {
                    is PsiClass -> report(node, listOfNotNull(resolved.qualifiedName))
                    is PsiMember ->
                        report(
                            node,
                            listOfNotNull(
                                    resolved.name,
                                    resolved.name?.removePrefix("get"),
                                    written,
                                )
                                .flatMap { names(resolved, it) },
                        )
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
        private val LOGGER =
            Rule(
                "call `log(message, cause)` of module core, which writes in debug builds only. " +
                    "The message holds no address, title, user name or secret.",
                "/core/Log.android.kt",
            )
        /** The file that creates the app's `AppCoroutines`, which the dependency graphs give. */
        private const val APP = "/CrossfinApp.kt"
        private val DISPATCHER =
            Rule(
                "take `AppCoroutines` (module core) in the constructor, which the dependency " +
                    "graph gives, and use its `io` or `default`, so that a test can replace it.",
                APP,
            )
        private val MAIN =
            Rule(
                "to wait on the main thread's clock, call `mainDelay`; for work on the main " +
                    "thread that goes on after its screen, launch in the `scope` of " +
                    "`AppCoroutines` (module core), taken in the constructor.",
                APP,
                "/ui/design/Motion.kt",
            )
        private val BLOCKS = Rule("it blocks the thread. Use `delay`.")
        private val REQUEST =
            Rule(
                "network requests are made by the data module and by the updater.",
                "/data/jellyfin/",
                "/AndroidUpdater.kt",
            )
        private val SCOPE =
            Rule(
                "use a scope that is given: `viewModelScope`, `rememberCoroutineScope()`, or " +
                    "for work that goes on after its screen the `scope` of `AppCoroutines` " +
                    "(module core), taken in the constructor.",
                APP,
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
                "kotlinx.coroutines.Dispatchers.Main" to MAIN,
                "kotlinx.coroutines.Dispatchers.Unconfined" to DISPATCHER,
                "kotlin.io.println" to LOGGER,
                "kotlin.io.print" to LOGGER,
                "android.util.Log.*" to LOGGER,
                "java.io.PrintStream.*" to LOGGER,
                "java.lang.Throwable.printStackTrace" to LOGGER,
                "java.lang.Thread.sleep" to BLOCKS,
                "java.util.concurrent.TimeUnit.sleep" to BLOCKS,
                "kotlin.runCatching" to
                    Rule(
                        "it also catches the cancellation of the coroutine. Use `try` and catch " +
                            "the exceptions that are expected.",
                    ),
                "java.net.URL.openConnection" to REQUEST,
                "java.net.URL.openStream" to REQUEST,
            )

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
