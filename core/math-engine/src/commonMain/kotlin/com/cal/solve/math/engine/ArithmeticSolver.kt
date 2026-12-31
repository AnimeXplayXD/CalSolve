package com.cal.solve.math.engine

import com.cal.solve.contracts.CalculatorMode
import com.cal.solve.contracts.InputSource
import com.cal.solve.contracts.ProblemKind
import com.cal.solve.contracts.TogglePreferences
import com.cal.solve.math.model.Expr
import com.cal.solve.math.model.Rational
import com.cal.solve.math.model.SolutionStep
import com.cal.solve.math.model.SolveResult
import com.cal.solve.math.model.StepCategory
import com.cal.solve.math.model.VerificationResult
import com.cal.solve.math.model.VerificationStatus
import com.cal.solve.math.model.evaluateNumeric
import com.cal.solve.math.model.toLatex
import com.cal.solve.math.model.toPlain
import com.ionspin.kotlin.bignum.integer.BigInteger

/**
 * Exact PEMDAS/BODMAS step-by-step evaluator for arithmetic & constant scientific expressions.
 */
object ArithmeticSolver {

    fun solve(
        inputText: String,
        expr: Expr,
        preferences: TogglePreferences,
        mode: CalculatorMode,
        inputSource: InputSource,
    ): SolveResult {
        val steps = mutableListOf<SolutionStep>()
        var idx = 1
        // Try exact rational full-expression PEMDAS reduction step by step first.
        val exactAttempt = runCatching { reduceExactTrace(expr) }
        if (exactAttempt.isSuccess) {
            val (exactVal, traceExprs) = exactAttempt.getOrThrow()
            val dec = exactVal.toDecimalString(preferences.decimalPlaces)
            val useExact = preferences.preferExactFractions && !exactVal.isInteger && !exactVal.isTerminatingDecimal()
            val headlinePlain = if (useExact) exactVal.toPlainString(true) else dec
            val headlineLatex = if (useExact) exactVal.toLatex(true) else dec
            val decimalApprox = if (useExact) dec else null

            var lastPlain: String? = null
            traceExprs.forEachIndexed { pos, node ->
                val isLast = pos == traceExprs.lastIndex
                val plain = if (isLast) headlinePlain else node.toPlain()
                val latex = if (isLast) headlineLatex else node.toLatex()
                if (plain != lastPlain) {
                    steps += SolutionStep(
                        index = idx++,
                        title = if (pos == 0) "Start with the expression" else if (isLast) "Final value" else "Simplify step",
                        expressionLatex = latex,
                        expressionPlain = plain,
                        explanation = "",
                        category = if (pos == 0) StepCategory.SETUP else StepCategory.ARITHMETIC,
                    )
                    lastPlain = plain
                }
            }

            return SolveResult(
                inputText = inputText,
                canonicalLatex = expr.toLatex(),
                problemKind = ProblemKind.ARITHMETIC,
                modeUsed = mode,
                inputSource = inputSource,
                finalAnswerPlain = headlinePlain,
                finalAnswerLatex = headlineLatex,
                decimalApprox = decimalApprox,
                steps = steps,
                verification = VerificationResult(
                    status = VerificationStatus.VERIFIED,
                    method = "exact-rational",
                    detail = "Computed using exact arbitrary-precision fraction arithmetic (no floating-point drift).",
                ),
            )
        }

        // Propagate fatal math domain errors (division by zero, 0^0) instead of hiding them.
        val cause = exactAttempt.exceptionOrNull()
        if (cause is ArithmeticException) throw cause

        // Fallback to high-precision double evaluation for irrational functions (sin, cos, ln, sqrt(2), pi, e).
        steps += SolutionStep(
            index = idx++,
            title = "Start with the expression",
            expressionLatex = expr.toLatex(),
            expressionPlain = expr.toPlain(),
            explanation = "",
            category = StepCategory.SETUP,
        )
        val simplified = ExpressionSimplifier.simplify(expr)
        if (simplified != expr && simplified.toPlain() != expr.toPlain()) {
            steps += SolutionStep(
                index = idx++,
                title = "Simplify algebraically",
                expressionLatex = simplified.toLatex(),
                expressionPlain = simplified.toPlain(),
                explanation = "",
                category = StepCategory.SIMPLIFY,
            )
        }
        val numVal = simplified.evaluateNumeric(emptyMap(), preferences.angleMode)
        if (!numVal.isFinite()) throw ArithmeticException("Expression evaluates to an undefined or infinite value.")

        val formatted = formatDouble(numVal, preferences.decimalPlaces)
        val angleNote = if (expr.toPlain().containsAnyFunc("sin", "cos", "tan", "sec", "csc", "cot", "asin", "acos", "atan")) {
            " using ${preferences.angleMode.name} angle mode"
        } else {
            ""
        }
        steps += SolutionStep(
            index = idx,
            title = "Evaluate numerically",
            expressionLatex = formatted,
            expressionPlain = formatted,
            explanation = "",
            category = StepCategory.ARITHMETIC,
        )

        return SolveResult(
            inputText = inputText,
            canonicalLatex = expr.toLatex(),
            problemKind = ProblemKind.ARITHMETIC,
            modeUsed = mode,
            inputSource = inputSource,
            finalAnswerPlain = formatted,
            finalAnswerLatex = formatted,
            decimalApprox = null,
            steps = steps,
            verification = VerificationResult(
                status = VerificationStatus.APPROXIMATE_CHECK_PASSED,
                method = "ieee-754-eval",
                detail = "Evaluated numerically$angleNote.",
            ),
            requiresScientificToggle = true,
        )
    }

    private class NonRationalSignal : RuntimeException()

    /**
     * Repeatedly reduces the leftmost innermost exact rational sub-expression, preserving the
     * full surrounding expression at every step (e.g. `5 * (5 + 5)` -> `5 * 10` -> `50`).
     */
    private fun reduceExactTrace(initial: Expr): Pair<Rational, List<Expr>> {
        // Validate the entire AST is exact-rational-reducible before building steps.
        val trace = mutableListOf<Expr>()
        var current = initial
        trace += current
        var guard = 0
        while (current !is Expr.Num) {
            if (++guard > 128) throw NonRationalSignal()
            val next = reduceOnce(current) ?: throw NonRationalSignal()
            current = next
            trace += current
        }
        return current.value to trace
    }

    private fun reduceOnce(expr: Expr): Expr? = when (expr) {
        is Expr.Num -> null
        is Expr.Const, is Expr.Var, is Expr.Func, is Expr.Equation, is Expr.DerivativeExpr, is Expr.IntegralExpr ->
            throw NonRationalSignal()
        is Expr.Neg -> {
            if (expr.operand is Expr.Num) {
                Expr.Num(-expr.operand.value)
            } else {
                reduceOnce(expr.operand)?.let { Expr.Neg(it) }
            }
        }
        is Expr.Percent -> {
            if (expr.arg is Expr.Num) {
                Expr.Num(expr.arg.value / Rational.of(100))
            } else {
                reduceOnce(expr.arg)?.let { Expr.Percent(it) }
            }
        }
        is Expr.PercentOf -> when {
            expr.percent !is Expr.Num -> reduceOnce(expr.percent)?.let { Expr.PercentOf(it, expr.base) }
            expr.base !is Expr.Num -> reduceOnce(expr.base)?.let { Expr.PercentOf(expr.percent, it) }
            else -> Expr.Num((expr.percent.value / Rational.of(100)) * expr.base.value)
        }
        is Expr.Factorial -> {
            if (expr.arg !is Expr.Num) {
                reduceOnce(expr.arg)?.let { Expr.Factorial(it) }
            } else {
                val v = expr.arg.value
                if (!v.isInteger || v.isNegative || v.numerator > BigInteger.fromLong(30L)) {
                    throw NonRationalSignal()
                }
                ExpressionSimplifier.simplify(Expr.Factorial(Expr.Num(v))) as Expr.Num
            }
        }
        is Expr.Pow -> when {
            expr.base !is Expr.Num -> reduceOnce(expr.base)?.let { Expr.Pow(it, expr.exponent) }
            expr.exponent !is Expr.Num -> reduceOnce(expr.exponent)?.let { Expr.Pow(expr.base, it) }
            else -> {
                val e = expr.exponent.value
                if (!e.isInteger || e.numerator.abs() > BigInteger.fromLong(30L)) {
                    throw NonRationalSignal()
                }
                Expr.Num(expr.base.value.pow(e.numerator.intValue(exactRequired = false)))
            }
        }
        is Expr.Mul -> when {
            expr.left !is Expr.Num -> reduceOnce(expr.left)?.let { Expr.Mul(it, expr.right) }
            expr.right !is Expr.Num -> reduceOnce(expr.right)?.let { Expr.Mul(expr.left, it) }
            else -> Expr.Num(expr.left.value * expr.right.value)
        }
        is Expr.Div -> when {
            expr.left !is Expr.Num -> reduceOnce(expr.left)?.let { Expr.Div(it, expr.right) }
            expr.right !is Expr.Num -> reduceOnce(expr.right)?.let { Expr.Div(expr.left, it) }
            else -> Expr.Num(expr.left.value / expr.right.value)
        }
        is Expr.Add -> when {
            expr.left !is Expr.Num -> reduceOnce(expr.left)?.let { Expr.Add(it, expr.right) }
            expr.right !is Expr.Num -> reduceOnce(expr.right)?.let { Expr.Add(expr.left, it) }
            else -> Expr.Num(expr.left.value + expr.right.value)
        }
        is Expr.Sub -> when {
            expr.left !is Expr.Num -> reduceOnce(expr.left)?.let { Expr.Sub(it, expr.right) }
            expr.right !is Expr.Num -> reduceOnce(expr.right)?.let { Expr.Sub(expr.left, it) }
            else -> Expr.Num(expr.left.value - expr.right.value)
        }
    }

    private fun String.containsAnyFunc(vararg names: String): Boolean =
        names.any { this.contains("$it(") }

    fun formatDouble(value: Double, places: Int): String = Rational.formatDoublePlain(value, places)
}
