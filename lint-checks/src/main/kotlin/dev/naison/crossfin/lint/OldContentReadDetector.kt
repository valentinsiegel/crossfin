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
import org.jetbrains.uast.UExpression
import org.jetbrains.uast.ULabeledExpression
import org.jetbrains.uast.ULambdaExpression
import org.jetbrains.uast.UParenthesizedExpression
import org.jetbrains.uast.USimpleNameReferenceExpression
import org.jetbrains.uast.toUElement
import org.jetbrains.uast.visitor.AbstractUastVisitor

/**
 * A composable annotated with @KeepsOldContent also composes its content for a value that is going
 * away. That content must get what it shows from the lambda's parameter: a variable of the
 * enclosing function holds the new state.
 *
 * Reported: a local variable, a local function or a parameter declared outside the content lambda
 * and used while the content is composed; a content that is not written as a lambda, which cannot
 * be checked. Not reported: a read inside a callback (a lambda that is neither composable nor given
 * to an inline function), a callback parameter of the enclosing function, and the types of
 * [ALLOWED]. A function annotated with @KeepsOldContent may pass its own composable parameter on:
 * its callers are checked. Top-level and member declarations, CompositionLocals among them, are not
 * local variables: what is read through `this` is not seen.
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
                    .filter { composable(it.value) }
                    .keys
                    .forEach { argument ->
                        val content = lambda(argument)
                        if (content != null) {
                            check(context, callee.name, content)
                        } else if (
                            !passedOn((argument as? USimpleNameReferenceExpression)?.resolve())
                        ) {
                            context.report(
                                ISSUE,
                                argument,
                                context.getLocation(argument),
                                "The content of `${callee.name}` is not written as a lambda " +
                                    "here: what it reads cannot be checked. Write the lambda " +
                                    "here, or annotate this function with `@KeepsOldContent` " +
                                    "when it passes its own parameter. $ASK",
                            )
                        }
                    }
            }
        }

    /** The lambda that [argument] is, in parentheses or under a label too. */
    private fun lambda(argument: UExpression?): ULambdaExpression? =
        when (argument) {
            is ULambdaExpression -> argument
            is UParenthesizedExpression -> lambda(argument.expression)
            is ULabeledExpression -> lambda(argument.expression)
            else -> null
        }

    /** Whether [parameter] is a parameter of a function annotated with @KeepsOldContent. */
    private fun passedOn(parameter: PsiElement?): Boolean {
        val function = parameter.toUElement()?.sourcePsi?.parent?.parent as? KtNamedFunction
        return function?.annotationEntries.orEmpty().any {
            it.shortName?.asString() == ANNOTATION.substringAfterLast('.')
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
                    val resolved = node.resolve()
                    val declaration = resolved.toUElement()?.sourcePsi ?: return false
                    val parameter = declaration is KtParameter && !declaration.hasValOrVar()
                    val local =
                        parameter ||
                            declaration is KtDestructuringDeclarationEntry ||
                            declaration is KtProperty && declaration.isLocal ||
                            declaration is KtNamedFunction && declaration.isLocal
                    if (!local || PsiTreeUtil.isAncestor(contentPsi, declaration, false)) {
                        return false
                    }
                    val type =
                        (resolved as? PsiVariable)
                            ?.type
                            ?.canonicalText
                            .orEmpty()
                            .substringBefore('<')
                    // A composable parameter is content: only an annotated function passes it on.
                    val function =
                        type.startsWith("kotlin.jvm.functions.Function") &&
                            parameter &&
                            declaration.parent?.parent is KtNamedFunction
                    val callback =
                        function &&
                            (declaration.typeReference?.text?.contains("@Composable") != true ||
                                passedOn(resolved))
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
