package dev.naison.crossfin.lint

import com.android.tools.lint.client.api.UElementHandler
import com.android.tools.lint.detector.api.Detector
import com.android.tools.lint.detector.api.JavaContext
import com.android.tools.lint.detector.api.SourceCodeScanner
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiParameter
import com.intellij.psi.PsiVariable
import com.intellij.psi.util.PsiTreeUtil
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtDestructuringDeclarationEntry
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtParameter
import org.jetbrains.kotlin.psi.KtProperty
import org.jetbrains.uast.UCallExpression
import org.jetbrains.uast.UElement
import org.jetbrains.uast.ULambdaExpression
import org.jetbrains.uast.USimpleNameReferenceExpression
import org.jetbrains.uast.toUElement
import org.jetbrains.uast.visitor.AbstractUastVisitor

/**
 * A composable annotated with @KeepsOldContent also composes its content for a value that is going
 * away. That content must get what it shows from the lambda's parameter: a variable of the
 * enclosing function holds the new state.
 *
 * Reported: a local variable or a parameter declared outside the content lambda and read while the
 * content is composed. Not reported: a read inside a callback (a lambda that is neither composable
 * nor given to an inline function), a function-typed parameter of the enclosing function, and the
 * types of [ALLOWED]. Top-level and member declarations, CompositionLocals among them, are not
 * local variables.
 */
class OldContentReadDetector : Detector(), SourceCodeScanner {
    override fun getApplicableUastTypes(): List<Class<out UElement>> =
        listOf(UCallExpression::class.java)

    override fun createUastHandler(context: JavaContext) =
        object : UElementHandler() {
            override fun visitCallExpression(node: UCallExpression) {
                val callee = node.resolve() ?: return
                val annotations = context.evaluator.getAnnotations(callee, false)
                if (annotations.none { it.qualifiedName == ANNOTATION }) return
                context.evaluator
                    .computeArgumentMapping(node, callee)
                    .filter { (argument, parameter) ->
                        argument is ULambdaExpression && composable(parameter)
                    }
                    .forEach { check(context, callee.name, it.key as ULambdaExpression) }
            }
        }

    private fun check(context: JavaContext, host: String, content: ULambdaExpression) {
        val contentPsi = content.sourcePsi ?: return
        val reported = mutableSetOf<PsiElement>()
        content.body.accept(
            object : AbstractUastVisitor() {
                override fun visitLambdaExpression(node: ULambdaExpression): Boolean {
                    val use = context.use(node)
                    return use == null || !(use.inline || composable(use.parameter))
                }

                // The name in `name()` is not visited as a reference when it is a variable.
                override fun visitCallExpression(node: UCallExpression): Boolean {
                    val name = (node.sourcePsi as? KtCallExpression)?.calleeExpression
                    (name.toUElement() as? USimpleNameReferenceExpression)?.let(::read)
                    return false
                }

                override fun visitSimpleNameReferenceExpression(
                    node: USimpleNameReferenceExpression,
                ) = read(node)

                private fun read(node: USimpleNameReferenceExpression): Boolean {
                    val variable = node.resolve() as? PsiVariable ?: return false
                    val declaration = variable.toUElement()?.sourcePsi ?: return false
                    val parameter = declaration is KtParameter && !declaration.hasValOrVar()
                    val local =
                        parameter ||
                            declaration is KtDestructuringDeclarationEntry ||
                            declaration is KtProperty && declaration.isLocal
                    if (!local || PsiTreeUtil.isAncestor(contentPsi, declaration, false)) {
                        return false
                    }
                    val type = variable.type.canonicalText.substringBefore('<')
                    val callback =
                        type.startsWith("kotlin.jvm.functions.Function") &&
                            parameter &&
                            declaration.parent?.parent is KtNamedFunction
                    val actions = type.startsWith(OWN) && type.endsWith("Actions")
                    if (callback || actions || type in ALLOWED || !reported.add(declaration)) {
                        return false
                    }
                    val name = node.identifier
                    context.report(
                        ISSUE,
                        node,
                        context.getLocation(node),
                        "The content of `$host` reads `$name` of the enclosing function. " +
                            "`$host` also composes the content that is going away, which then " +
                            "gets the new `$name`. Put what the content shows in the value " +
                            "given to `$host` and read it from the lambda's parameter. $ASK",
                    )
                    return false
                }
            },
        )
    }

    /** Whether the lambda given for [parameter] is composable. */
    private fun composable(parameter: PsiParameter): Boolean {
        val source = (parameter.toUElement()?.sourcePsi as? KtParameter)?.typeReference?.text
        // A composable function of a library takes a Composer.
        return source?.contains("@Composable")
            ?: parameter.type.canonicalText.contains("androidx.compose.runtime.Composer")
    }

    companion object {
        private const val ANNOTATION = "dev.naison.crossfin.ui.design.KeepsOldContent"

        /**
         * Types that hold no screen data, besides the project's `...Actions` interfaces: the
         * content going away may share them with the new one.
         */
        private val ALLOWED =
            setOf(
                "androidx.compose.ui.Modifier",
                "androidx.compose.ui.focus.FocusRequester",
                "dev.naison.crossfin.ui.FocusMemory",
                "dev.naison.crossfin.ui.design.Arrival",
            )

        val ISSUE =
            issue(
                "CrossfinOldContentOuterRead",
                "Content kept on screen reads a variable of the enclosing function",
                "A composable annotated with `@KeepsOldContent` keeps composing the content of " +
                    "the value that is going away. If that content reads a variable of the " +
                    "enclosing function, it shows the new state in the old content. Write " +
                    "`Crossfade(state, { it.page }, ...) { shown -> Page(shown) }`, not " +
                    "`Crossfade(state.page, { it }, ...) { page -> Page(state) }`. Callbacks, " +
                    "`Modifier`, `FocusRequester`, `FocusMemory`, `Arrival` and the `...Actions` " +
                    "interfaces may be read from the enclosing function.",
                OldContentReadDetector::class.java,
            )
    }
}
