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
import java.math.BigDecimal
import java.math.RoundingMode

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
        steps += SolutionStep(
            index = idx++,
            title = "Start with the expression",
            expressionLatex = expr.toLatex(),
            expressionPlain = expr.toPlain(),
            explanation = "Evaluate following standard order of operations (Parentheses, Exponents, Multiplication/Division, Addition/Subtraction).",
            category = StepCategory.SETUP,
        )

        // Try exact rational reduction step by step first.
        val exactAttempt = runCatching { evaluateExactWithTrace(expr, steps) { idx++ } }
        if (exactAttempt.isSuccess) {
            val exactVal = exactAttempt.getOrThrow()
            val dec = exactVal.toBigDecimal(preferences.decimalPlaces).toPlainString()
            val useExact = preferences.preferExactFractions && !exactVal.isInteger && !exactVal.isTerminatingDecimal()
            val headlinePlain = if (useExact) exactVal.toPlainString(true) else dec
            val headlineLatex = if (useExact) exactVal.toLatex(true) else dec
            val decimalApprox = if (useExact) dec else null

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
        val simplified = ExpressionSimplifier.simplify(expr)
        if (simplified != expr) {
            steps += SolutionStep(
                index = idx++,
                title = "Simplify algebraically",
                expressionLatex = simplified.toLatex(),
                expressionPlain = simplified.toPlain(),
                explanation = "Combine exact constants and remove trivial operations before numeric evaluation.",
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
            expressionLatex = "${simplified.toLatex()} \\approx $formatted",
            expressionPlain = "${simplified.toPlain()} ≈ $formatted",
            explanation = "Compute value to ${preferences.decimalPlaces} decimal places$angleNote.",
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

    private fun evaluateExactWithTrace(
        expr: Expr,
        steps: MutableList<SolutionStep>,
        nextIndex: () -> Int,
    ): Rational = when (expr) {
        is Expr.Num -> expr.value
        is Expr.Const, is Expr.Var, is Expr.Func, is Expr.Equation, is Expr.DerivativeExpr, is Expr.IntegralExpr ->
            throw NonRationalSignal()
        is Expr.Neg -> {
            val v = evaluateExactWithTrace(expr.operand, steps, nextIndex)
            val res = -v
            if (expr.operand !is Expr.Num) {
                steps += SolutionStep(
                    index = nextIndex(),
                    title = "Apply negation",
                    expressionLatex = "-\\left(${v.toLatex()}\\right) = ${res.toLatex()}",
                    expressionPlain = "-($v) = $res",
                    explanation = "Flip the sign of the sub-expression.",
                    category = StepCategory.ARITHMETIC,
                )
            }
            res
        }
        is Expr.Percent -> {
            val v = evaluateExactWithTrace(expr.arg, steps, nextIndex)
            val res = v / Rational.of(100)
            steps += SolutionStep(
                index = nextIndex(),
                title = "Convert percent to fraction/decimal",
                expressionLatex = "${v.toLatex()}\\% = \\frac{${v.toLatex()}}{100} = ${res.toLatex()}",
                expressionPlain = "$v% = $v / 100 = $res",
                explanation = "Divide percentage value by 100.",
                category = StepCategory.REWRITE,
            )
            res
        }
        is Expr.PercentOf -> {
            val p = evaluateExactWithTrace(expr.percent, steps, nextIndex)
            val b = evaluateExactWithTrace(expr.base, steps, nextIndex)
            val frac = p / Rational.of(100)
            val res = frac * b
            steps += SolutionStep(
                index = nextIndex(),
                title = "Compute percentage of base",
                expressionLatex = "\\frac{${p.toLatex()}}{100} \\cdot ${b.toLatex()} = ${res.toLatex()}",
                expressionPlain = "($p / 100) * $b = $res",
                explanation = "Convert $p% to ${frac.toBigDecimal(6).toPlainString()} and multiply by $b.",
                category = StepCategory.ARITHMETIC,
            )
            res
        }
        is Expr.Factorial -> {
            val v = evaluateExactWithTrace(expr.arg, steps, nextIndex)
            if (!v.isInteger || v.isNegative || v.numerator > java.math.BigInteger.valueOf(30)) {
                throw NonRationalSignal()
            }
            val n = v.numerator.toInt()
            val simplified = ExpressionSimplifier.simplify(Expr.Factorial(Expr.Num(v))) as Expr.Num
            steps += SolutionStep(
                index = nextIndex(),
                title = "Evaluate factorial",
                expressionLatex = "$n! = ${simplified.value.toLatex()}",
                expressionPlain = "$n! = ${simplified.value}",
                explanation = "Multiply consecutive positive integers from 1 to $n.",
                category = StepCategory.ARITHMETIC,
            )
            simplified.value
        }
        is Expr.Pow -> {
            val b = evaluateExactWithTrace(expr.base, steps, nextIndex)
            val e = evaluateExactWithTrace(expr.exponent, steps, nextIndex)
            if (!e.isInteger || e.numerator.abs() > java.math.BigInteger.valueOf(30)) {
                throw NonRationalSignal()
            }
            val res = b.pow(e.numerator.toInt())
            steps += SolutionStep(
                index = nextIndex(),
                title = "Evaluate exponent",
                expressionLatex = "${Expr.Pow(Expr.Num(b), Expr.Num(e)).toLatex()} = ${res.toLatex()}",
                expressionPlain = "$b^$e = $res",
                explanation = "Raise $b to the power $e.",
                category = StepCategory.ARITHMETIC,
            )
            res
        }
        is Expr.Mul -> {
            val l = evaluateExactWithTrace(expr.left, steps, nextIndex)
            val r = evaluateExactWithTrace(expr.right, steps, nextIndex)
            val res = l * r
            steps += SolutionStep(
                index = nextIndex(),
                title = "Multiply",
                expressionLatex = "${l.toLatex()} \\cdot ${r.toLatex()} = ${res.toLatex()}",
                expressionPlain = "$l * $r = $res",
                explanation = "Compute product of $l and $r.",
                category = StepCategory.ARITHMETIC,
            )
            res
        }
        is Expr.Div -> {
            val l = evaluateExactWithTrace(expr.left, steps, nextIndex)
            val r = evaluateExactWithTrace(expr.right, steps, nextIndex)
            val res = l / r
            steps += SolutionStep(
                index = nextIndex(),
                title = "Divide",
                expressionLatex = "\\frac{${l.toLatex()}}{${r.toLatex()}} = ${res.toLatex()}",
                expressionPlain = "$l / $r = $res",
                explanation = "Divide $l by $r and reduce fraction to lowest terms.",
                category = StepCategory.ARITHMETIC,
            )
            res
        }
        is Expr.Add -> {
            val l = evaluateExactWithTrace(expr.left, steps, nextIndex)
            val r = evaluateExactWithTrace(expr.right, steps, nextIndex)
            val res = l + r
            steps += SolutionStep(
                index = nextIndex(),
                title = "Add",
                expressionLatex = "${l.toLatex()} + ${r.toLatex()} = ${res.toLatex()}",
                expressionPlain = "$l + $r = $res",
                explanation = "Sum $l and $r.",
                category = StepCategory.ARITHMETIC,
            )
            res
        }
        is Expr.Sub -> {
            val l = evaluateExactWithTrace(expr.left, steps, nextIndex)
            val r = evaluateExactWithTrace(expr.right, steps, nextIndex)
            val res = l - r
            steps += SolutionStep(
                index = nextIndex(),
                title = "Subtract",
                expressionLatex = "${l.toLatex()} - ${r.toLatex()} = ${res.toLatex()}",
                expressionPlain = "$l - $r = $res",
                explanation = "Subtract $r from $l.",
                category = StepCategory.ARITHMETIC,
            )
            res
        }
    }

    private fun String.containsAnyFunc(vararg names: String): Boolean =
        names.any { this.contains("$it(") }

    fun formatDouble(value: Double, places: Int): String {
        val bd = BigDecimal.valueOf(value).setScale(places, RoundingMode.HALF_UP).stripTrailingZeros()
        return if (bd.compareTo(BigDecimal.ZERO) == 0) "0" else bd.toPlainString()
    }
}
