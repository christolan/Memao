package com.xiaojiwei.memao.lint

import com.android.tools.lint.checks.infrastructure.LintDetectorTest
import com.android.tools.lint.detector.api.Detector
import com.android.tools.lint.detector.api.Issue

class RadiusLiteralDetectorTest : LintDetectorTest() {
    override fun getDetector(): Detector = RadiusLiteralDetector()
    override fun getIssues(): List<Issue> = listOf(RadiusLiteralDetector.ISSUE)

    fun testDpLiteral() {
        check(call("RoundedCornerShape(8.dp)")).expectErrorCount(1)
    }

    fun testNamedDpLiterals() {
        check(call("RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)")).expectErrorCount(1)
    }

    fun testPercentLiteral() {
        check(call("RoundedCornerShape(percent = 25)")).expectErrorCount(1)
    }

    fun testPositionalPercent() {
        check(call("RoundedCornerShape(50)")).expectErrorCount(1)
    }

    fun testZeroDp() {
        check(call("RoundedCornerShape(0.dp)")).expectErrorCount(1)
    }

    fun testCornerRadiusLiteral() {
        check(call("CornerRadius(8f)")).expectErrorCount(1)
    }

    fun testOtherShapeFactories() {
        check(call("AbsoluteRoundedCornerShape(4.dp)\nCutCornerShape(4.dp)")).expectErrorCount(2)
    }

    fun testVariableStillBuildsShape() {
        check(call("RoundedCornerShape(MmCorner.widget)")).expectErrorCount(1)
    }

    fun testComputedCornerRadius() {
        check(call("CornerRadius(bounds.height / 2)")).expectClean()
    }

    fun testCornerVariable() {
        check(
            """
            package sample
            fun ok() = MmCorner.widget
            """.trimIndent(),
        ).expectClean()
    }

    fun testUnrelatedDp() {
        check(
            """
            package sample
            fun pad() = 12.dp
            """.trimIndent(),
        ).expectClean()
    }

    fun testTokenFile() {
        lint().files(
            kotlin(
                "src/main/java/com/xiaojiwei/memao/ui/theme/Corner.kt",
                """
                package com.xiaojiwei.memao.ui.theme
                val widget = RoundedCornerShape(12.dp)
                val brand = RoundedCornerShape(percent = 25)
                val zero = RoundedCornerShape(0.dp)
                """.trimIndent(),
            ),
        ).allowMissingSdk().allowCompilationErrors().run().expectClean()
    }

    private fun check(source: String) =
        lint().files(kotlin(source)).allowMissingSdk().allowCompilationErrors().run()

    private fun call(expression: String) = """
        package sample
        fun sample() {
            $expression
        }
    """.trimIndent()
}
