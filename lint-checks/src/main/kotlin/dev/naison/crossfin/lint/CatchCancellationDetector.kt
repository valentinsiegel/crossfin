package dev.naison.crossfin.lint

import com.android.tools.lint.client.api.UElementHandler
import com.android.tools.lint.detector.api.Detector
import com.android.tools.lint.detector.api.JavaContext
import com.android.tools.lint.detector.api.SourceCodeScanner
import com.intellij.psi.PsiClassType
import org.jetbrains.uast.UBinaryExpression
import org.jetbrains.uast.UCallExpression
import org.jetbrains.uast.UElement
import org.jetbrains.uast.UForEachExpression
import org.jetbrains.uast.ULambdaExpression
import org.jetbrains.uast.UThrowExpression
import org.jetbrains.uast.UTryExpression
import org.jetbrains.uast.visitor.AbstractUastVisitor

/**
 * A `try` that calls a suspend function and catches a wide exception type also catches the
 * cancellation of the coroutine. Such a catch throws again, or comes after a catch of
 * CancellationException that throws again.
 *
 * Not seen: a catch that throws only for some exceptions counts as throwing again.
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
                    val cancellation = types.any { it.endsWith(".CancellationException") }
                    val caught =
                        if (cancellation) "CancellationException"
                        else
                            types
                                .map { it.removePrefix("java.lang.").removePrefix("kotlin.") }
                                .firstOrNull { it in WIDE } ?: continue
                    if (!throwsAgain(clause.body)) {
                        val instead =
                            if (cancellation) "Write `throw e` in it."
                            else "Write `catch (e: CancellationException) { throw e }` before it."
                        context.report(
                            ISSUE,
                            clause,
                            context.getLocation(clause.parameters.firstOrNull() ?: clause),
                            "This catch of `$caught` also catches the cancellation of the " +
                                "coroutine, which then goes on. $instead $ASK",
                        )
                    }
                    if (cancellation) return
                }
            }

            /**
             * Whether [body] calls a suspend function in the coroutine that runs it: the lambda of
             * an inline function is looked into, any other lambda is not. A suspend lambda that is
             * called, a suspend operator and a `for` over a channel are suspend calls too.
             */
            private fun suspends(body: UElement): Boolean {
                var found = false
                body.accept(
                    object : AbstractUastVisitor() {
                        override fun visitLambdaExpression(node: ULambdaExpression) =
                            context.use(node)?.inline != true

                        override fun visitCallExpression(node: UCallExpression): Boolean {
                            val callee = node.resolve()
                            val last = callee?.parameterList?.parameters?.lastOrNull()?.type
                            // A suspend lambda is a FunctionN whose last argument is a
                            // Continuation.
                            val lambda = node.receiverType?.canonicalText.orEmpty()
                            if (
                                callee != null && context.evaluator.isSuspend(callee) ||
                                    last?.canonicalText?.startsWith(CONTINUATION) == true ||
                                    node.methodName == "invoke" && CONTINUATION in lambda
                            )
                                found = true
                            return false
                        }

                        override fun visitBinaryExpression(node: UBinaryExpression): Boolean {
                            if (node.resolveOperator()?.let(context.evaluator::isSuspend) == true)
                                found = true
                            return false
                        }

                        override fun visitForEachExpression(node: UForEachExpression): Boolean {
                            val iterated = node.iteratedValue.getExpressionType() as? PsiClassType
                            val iterator =
                                iterated?.resolve()?.findMethodsByName("iterator", true).orEmpty()
                            if (
                                iterator
                                    .mapNotNull { (it.returnType as? PsiClassType)?.resolve() }
                                    .flatMap { it.findMethodsByName("hasNext", true).asList() }
                                    .any(context.evaluator::isSuspend)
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
                    "keeps the cancelled coroutine running, and so does a catch of " +
                    "CancellationException that does not throw it again. Write " +
                    "`catch (e: CancellationException) { throw e }` before the wide catch.",
                CatchCancellationDetector::class.java,
            )
    }
}
