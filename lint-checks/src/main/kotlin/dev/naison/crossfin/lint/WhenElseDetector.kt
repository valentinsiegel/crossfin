package dev.naison.crossfin.lint

import com.android.tools.lint.client.api.UElementHandler
import com.android.tools.lint.detector.api.Detector
import com.android.tools.lint.detector.api.JavaContext
import com.android.tools.lint.detector.api.SourceCodeScanner
import com.intellij.psi.PsiClassType
import org.jetbrains.kotlin.psi.KtWhenExpression
import org.jetbrains.uast.UElement
import org.jetbrains.uast.USwitchExpression
import org.jetbrains.uast.UVariable
import org.jetbrains.uast.toUElement

/** A `when` over an enum or a sealed type of the project has no `else` branch. */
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
                val subject = (type as? PsiClassType)?.resolve() ?: return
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
        }

    companion object {
        val ISSUE =
            issue(
                "CrossfinWhenElseOnOwnType",
                "`else` in a `when` over an enum or sealed type of the project",
                "With an `else` branch, a case added later to the enum or sealed type is handled " +
                    "by it without anyone deciding so. Write one branch for each case: the " +
                    "compiler then stops at every `when` that misses the new case.",
                WhenElseDetector::class.java,
            )
    }
}
