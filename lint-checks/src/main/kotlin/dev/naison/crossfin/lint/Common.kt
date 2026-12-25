package dev.naison.crossfin.lint

import com.android.tools.lint.detector.api.Category
import com.android.tools.lint.detector.api.Detector
import com.android.tools.lint.detector.api.Implementation
import com.android.tools.lint.detector.api.Issue
import com.android.tools.lint.detector.api.JavaContext
import com.android.tools.lint.detector.api.Scope
import com.android.tools.lint.detector.api.Severity
import com.intellij.psi.PsiParameter
import org.jetbrains.kotlin.analysis.api.analyze
import org.jetbrains.kotlin.analysis.api.resolution.singleFunctionCallOrNull
import org.jetbrains.kotlin.analysis.api.resolution.symbol
import org.jetbrains.kotlin.analysis.api.symbols.KaNamedFunctionSymbol
import org.jetbrains.kotlin.psi.KtElement
import org.jetbrains.uast.UCallExpression
import org.jetbrains.uast.ULambdaExpression
import org.jetbrains.uast.getParentOfType

/** The package of the project's own code. */
internal const val OWN = "dev.naison.crossfin."

/** The end of every message. */
internal const val ASK = "Do not suppress or baseline this without the owner's agreement."

private val CROSSFIN = Category.create("Crossfin", 100)

/** An error of the project, checked in main sources. [explanation] says what to write instead. */
internal fun issue(id: String, brief: String, explanation: String, detector: Class<out Detector>) =
    Issue.create(
        id = id,
        briefDescription = brief,
        explanation = "$explanation $ASK",
        category = CROSSFIN,
        priority = 8,
        severity = Severity.ERROR,
        implementation = Implementation(detector, Scope.JAVA_FILE_SCOPE),
    )

/** How a lambda written as an argument of a call is used by the function called. */
internal class LambdaUse(val parameter: PsiParameter, val inline: Boolean)

/** The use of [lambda], or null when it is not written as an argument of a call that resolves. */
internal fun JavaContext.use(lambda: ULambdaExpression): LambdaUse? {
    val call = lambda.getParentOfType<UCallExpression>(true) ?: return null
    val callee = call.resolve() ?: return null
    val parameter =
        evaluator
            .computeArgumentMapping(call, callee)
            .entries
            .firstOrNull {
                it.key.sourcePsi == lambda.sourcePsi
            }
            ?.value ?: return null
    // JavaEvaluator.isInline says no for a function of a library: the Analysis API is asked too.
    val source = call.sourcePsi as? KtElement
    val inline =
        evaluator.isInline(callee) ||
            source != null &&
                analyze(source) {
                    val symbol = source.resolveToCall()?.singleFunctionCallOrNull()?.symbol
                    (symbol as? KaNamedFunctionSymbol)?.isInline == true
                }
    return LambdaUse(parameter, inline)
}
