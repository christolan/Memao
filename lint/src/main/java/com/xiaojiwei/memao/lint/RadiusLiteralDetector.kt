package com.xiaojiwei.memao.lint

import com.android.tools.lint.client.api.UElementHandler
import com.android.tools.lint.detector.api.Category
import com.android.tools.lint.detector.api.Detector
import com.android.tools.lint.detector.api.Implementation
import com.android.tools.lint.detector.api.Issue
import com.android.tools.lint.detector.api.JavaContext
import com.android.tools.lint.detector.api.Scope
import com.android.tools.lint.detector.api.Severity
import com.android.tools.lint.detector.api.SourceCodeScanner
import org.jetbrains.uast.UCallExpression
import org.jetbrains.uast.UElement
import org.jetbrains.uast.UExpression
import org.jetbrains.uast.UNamedExpression
import org.jetbrains.uast.UParenthesizedExpression

class RadiusLiteralDetector : Detector(), SourceCodeScanner {
    override fun getApplicableUastTypes(): List<Class<out UElement>> = listOf(UCallExpression::class.java)

    override fun createUastHandler(context: JavaContext): UElementHandler = object : UElementHandler() {
        override fun visitCallExpression(node: UCallExpression) {
            if (isCornerToken(context.file.path)) return
            val name = calleeName(node) ?: return
            if (!isComposeRadius(node, name)) return
            val literal = when {
                name in SHAPE_FACTORIES -> true
                name == CORNER_RADIUS -> hasNumericRadius(node)
                else -> false
            }
            if (literal) context.report(ISSUE, node, context.getLocation(node), MESSAGE)
        }
    }

    companion object {
        private const val MESSAGE = "Use an `MmCorner` variable instead of a hard-coded corner radius"
        private const val CORNER_RADIUS = "CornerRadius"
        private val SHAPE_FACTORIES = setOf(
            "RoundedCornerShape",
            "AbsoluteRoundedCornerShape",
            "CutCornerShape",
            "CornerSize",
        )
        private val NUMERIC_RADIUS = Regex("""^-?\d+(?:\.\d+)?[fFL]?(?:\.dp|\.px)?$""")
        private val CALLEE = Regex("""^(?:[\w.]+\.)?([A-Za-z_][A-Za-z0-9_]*)\s*\(""")

        val ISSUE: Issue = Issue.create(
            "RadiusLiteral",
            "Hard-coded corner radius",
            "Corner radii belong to the `MmCorner` scale. Call sites use those variables so a radius cannot be a numeric literal.",
            Category.CORRECTNESS,
            8,
            Severity.ERROR,
            Implementation(RadiusLiteralDetector::class.java, Scope.JAVA_FILE_SCOPE),
        )

        internal fun isCornerToken(path: String): Boolean =
            path.replace('\\', '/').endsWith("ui/theme/Corner.kt")

        private fun calleeName(node: UCallExpression): String? {
            node.methodName?.let { return it }
            return CALLEE.find(node.asSourceString().trim())?.groupValues?.get(1)
        }

        private fun isComposeRadius(node: UCallExpression, name: String): Boolean {
            if (name !in SHAPE_FACTORIES && name != CORNER_RADIUS) return false
            val owner = node.resolve()?.containingClass?.qualifiedName ?: return true
            return owner.startsWith("androidx.compose.")
        }

        private fun hasNumericRadius(node: UCallExpression): Boolean {
            if (node.valueArguments.any(::isNumericRadius)) return true
            val inside = node.asSourceString().substringAfter('(', "").substringBeforeLast(')')
            return inside.split(',').any { part ->
                val value = part.filterNot(Char::isWhitespace).substringAfter('=')
                NUMERIC_RADIUS.matches(value)
            }
        }

        private fun isNumericRadius(expression: UExpression): Boolean {
            var current = expression
            while (current is UNamedExpression || current is UParenthesizedExpression) {
                current = when (current) {
                    is UNamedExpression -> current.expression
                    else -> (current as UParenthesizedExpression).expression
                }
            }
            val text = current.asSourceString().filterNot(Char::isWhitespace)
            return NUMERIC_RADIUS.matches(text)
        }
    }
}
