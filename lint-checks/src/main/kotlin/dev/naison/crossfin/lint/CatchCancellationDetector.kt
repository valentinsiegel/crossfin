package dev.naison.crossfin.lint

import com.android.tools.lint.client.api.UElementHandler
import com.android.tools.lint.detector.api.Detector
import com.android.tools.lint.detector.api.JavaContext
import com.android.tools.lint.detector.api.SourceCodeScanner
import org.jetbrains.uast.UCallExpression
import org.jetbrains.uast.UElement
import org.jetbrains.uast.ULambdaExpression
import org.jetbrains.uast.UThrowExpression
import org.jetbrains.uast.UTryExpression
import org.jetbrains.uast.visitor.AbstractUastVisitor

/**
 * A `try` that calls a suspend function and catches a wide exception type also catches the
 * cancellation of the coroutine. Such a catch throws again, or comes after a catch of
 * CancellationException.
 */
class CatchCancellationDetector : Detector(), SourceCodeScanner {
    override fun getApplicableUastTypes(): List<Class<out UElement>> =
        listOf(UTryExpression::class.java)

    override fun createUastHandler(context: JavaContext) =
        object : UElementHandler() {
            override fun visitTryExpression(node: UTryExpression) {
                if (!suspends(node.tryClause)) return
                for (clause in node.catchClauses) {
                    val types = clause.types.map { it.canonicalText }
                    if (types.any { it.endsWith(".CancellationException") }) return
                    val wide =
                        types.firstOrNull {
                            it.removePrefix("java.lang.").removePrefix("kotlin.") in WIDE
                        } ?: continue
                    if (throwsAgain(clause.body)) continue
                    context.report(
                        ISSUE,
                        clause,
                        context.getLocation(clause.parameters.firstOrNull() ?: clause),
                        "This catch of `${wide.substringAfterLast('.')}` also catches the " +
                            "cancellation of the coroutine, which then goes on. Write " +
                            "`catch (e: CancellationException) { throw e }` before it. $ASK",
                    )
                }
            }

            /**
             * Whether [body] calls a suspend function in the coroutine that runs it: the lambda of
             * an inline function is looked into, any other lambda is not.
             */
            private fun suspends(body: UElement): Boolean {
                var found = false
                body.accept(
                    object : AbstractUastVisitor() {
                        override fun visitLambdaExpression(node: ULambdaExpression) =
                            context.use(node)?.inline != true

                        override fun visitCallExpression(node: UCallExpression): Boolean {
                            val callee = node.resolve() ?: return false
                            val last = callee.parameterList.parameters.lastOrNull()?.type
                            if (
                                context.evaluator.isSuspend(callee) ||
                                    last?.canonicalText?.startsWith(CONTINUATION) == true
                            )
                                found = true
                            return false
                        }
                    },
                )
                return found
            }

            private fun throwsAgain(body: UElement): Boolean {
                var found = false
                body.accept(
                    object : AbstractUastVisitor() {
                        override fun visitLambdaExpression(node: ULambdaExpression) = true

                        override fun visitThrowExpression(node: UThrowExpression): Boolean {
                            found = true
                            return false
                        }

                        override fun visitCallExpression(node: UCallExpression): Boolean {
                            if (node.methodName == "ensureActive") found = true
                            return false
                        }
                    },
                )
                return found
            }
        }

    companion object {
        private const val CONTINUATION = "kotlin.coroutines.Continuation"

        /** CancellationException is an IllegalStateException. */
        private val WIDE =
            setOf("Throwable", "Exception", "RuntimeException", "IllegalStateException")

        val ISSUE =
            issue(
                "CrossfinCatchWithoutCancellation",
                "A wide catch around a suspend call that also catches cancellation",
                "A coroutine is cancelled with a CancellationException thrown by the suspend " +
                    "function it waits in. A catch of `Exception`, `Throwable`, " +
                    "`RuntimeException` or `IllegalStateException` that does not throw it again " +
                    "keeps the cancelled coroutine running. Write " +
                    "`catch (e: CancellationException) { throw e }` before the wide catch.",
                CatchCancellationDetector::class.java,
            )
    }
}
