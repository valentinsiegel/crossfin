package dev.naison.crossfin.lint

import com.android.tools.lint.client.api.UElementHandler
import com.android.tools.lint.detector.api.Detector
import com.android.tools.lint.detector.api.JavaContext
import com.android.tools.lint.detector.api.SourceCodeScanner
import com.intellij.psi.PsiClassType
import com.intellij.psi.PsiType
import com.intellij.psi.PsiTypeParameter
import org.jetbrains.kotlin.lexer.KtTokens
import org.jetbrains.kotlin.psi.KtBinaryExpression
import org.jetbrains.kotlin.psi.KtExpression
import org.jetbrains.kotlin.psi.KtIsExpression
import org.jetbrains.kotlin.psi.KtParenthesizedExpression
import org.jetbrains.kotlin.psi.KtWhenConditionWithExpression
import org.jetbrains.kotlin.psi.KtWhenExpression
import org.jetbrains.uast.UElement
import org.jetbrains.uast.UExpression
import org.jetbrains.uast.USwitchExpression
import org.jetbrains.uast.UVariable
import org.jetbrains.uast.toUElement

/**
 * A `when` over an enum or a sealed type of the project has no `else` branch. A `when` without
 * subject counts when every branch tests the same expression with `==` or `is`.
 */
class WhenElseDetector : Detector(), SourceCodeScanner {
    override fun getApplicableUastTypes(): List<Class<out UElement>> =
        listOf(USwitchExpression::class.java)

    override fun createUastHandler(context: JavaContext) =
        object : UElementHandler() {
            override fun visitSwitchExpression(node: USwitchExpression) {
                val source = node.sourcePsi as? KtWhenExpression ?: return
                val orElse = source.elseExpression?.parent ?: return
                val type =
                    source.subjectVariable?.let { (it.toUElement() as? UVariable)?.type }
                        ?: node.expression?.getExpressionType()
                        ?: tested(source)
                var subject = (type as? PsiClassType)?.resolve() ?: return
                // A type parameter stands for its upper bound.
                if (subject is PsiTypeParameter) {
                    subject = subject.extendsListTypes.firstOrNull()?.resolve() ?: return
                }
                if (subject.qualifiedName?.startsWith(OWN) != true) return
                if (!subject.isEnum && !context.evaluator.isSealed(subject)) return
                context.report(
                    ISSUE,
                    orElse,
                    context.getLocation(orElse),
                    "This `when` over `${subject.name}` has an `else` branch: write one branch " +
                        "for each case it stands for. $ASK",
                )
            }

            /**
             * The type of the one expression that every branch tests, in a `when` without subject.
             */
            private fun tested(source: KtWhenExpression): PsiType? {
                val tested =
                    source.entries
                        .flatMap { it.conditions.asList() }
                        .flatMap {
                            operands((it as? KtWhenConditionWithExpression)?.expression)
                        }
                val first = tested.firstOrNull() ?: return null
                if (tested.any { it?.text != first.text }) return null
                return (first.toUElement() as? UExpression)?.getExpressionType()
            }

            /** `a` of `a == X`, of `a is X` and of both sides of `||`; null for any other test. */
            private fun operands(test: KtExpression?): List<KtExpression?> =
                when {
                    test is KtParenthesizedExpression -> operands(test.expression)
                    test is KtIsExpression -> listOf(test.leftHandSide)
                    test is KtBinaryExpression && test.operationToken == KtTokens.OROR ->
                        operands(test.left) + operands(test.right)
                    test is KtBinaryExpression && test.operationToken == KtTokens.EQEQ ->
                        listOf(test.left)
                    else -> listOf(null)
                }
        }

    companion object {
        val ISSUE =
            issue(
                "CrossfinWhenElseOnOwnType",
                "`else` in a `when` over an enum or sealed type of the project",
                "With an `else` branch, a case added later to the enum or sealed type is handled " +
                    "by it without anyone deciding so. Write one branch for each case: the " +
                    "compiler then stops at every `when` that misses the new case. An `if` with " +
                    "an `else` is not checked.",
                WhenElseDetector::class.java,
            )
    }
}
