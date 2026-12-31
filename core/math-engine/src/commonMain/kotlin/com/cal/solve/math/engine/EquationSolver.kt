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
import com.cal.solve.math.model.freeVariables
import com.cal.solve.math.model.toLatex
import com.cal.solve.math.model.toPlain
import com.ionspin.kotlin.bignum.integer.BigInteger
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Exact step-by-step solver for single-variable linear (`ax + b = 0`) and
 * quadratic (`ax^2 + bx + c = 0`) equations, including discriminant analysis,
 * exact rational roots, complex roots (`a ± bi`), and plug-back verification.
 */
object EquationSolver {

    fun solve(
        inputText: String,
        equation: Expr.Equation,
        preferences: TogglePreferences,
        mode: CalculatorMode,
        inputSource: InputSource,
    ): SolveResult {
        val vars = equation.freeVariables()
        val variable = vars.firstOrNull()
            ?: return solveIdentity(inputText, equation, preferences, mode, inputSource)
        if (vars.size > 1) {
            throw IllegalArgumentException(
                "Found multiple variables (${vars.sorted().joinToString()}). Single-variable linear/quadratic equations are supported in v1.",
            )
        }

        // Direct assignment form: `x = 5 * (5 + 5)` or `5 * (5 + 5) = x`
        // Evaluates the constant side directly with full-expression PEMDAS steps prefixed with `x = ...`.
        val directAssignment: Pair<String, Expr>? = when {
            equation.left is Expr.Var && equation.right.freeVariables().isEmpty() ->
                equation.left.name to equation.right
            equation.right is Expr.Var && equation.left.freeVariables().isEmpty() ->
                equation.right.name to equation.left
            else -> null
        }
        if (directAssignment != null) {
            val (vName, constSide) = directAssignment
            val rhsResult = ArithmeticSolver.solve(constSide.toPlain(), constSide, preferences, mode, inputSource)
            val prefixedSteps = rhsResult.steps.mapIndexed { pos, step ->
                step.copy(
                    index = pos + 1,
                    expressionLatex = "$vName = ${step.expressionLatex}",
                    expressionPlain = "$vName = ${step.expressionPlain}",
                    explanation = "",
                )
            }
            return SolveResult(
                inputText = inputText,
                canonicalLatex = equation.toLatex(),
                problemKind = ProblemKind.LINEAR_EQUATION,
                modeUsed = mode,
                inputSource = inputSource,
                finalAnswerPlain = "$vName = ${rhsResult.finalAnswerPlain}",
                finalAnswerLatex = "$vName = ${rhsResult.finalAnswerLatex}",
                decimalApprox = rhsResult.decimalApprox,
                steps = prefixedSteps,
                verification = rhsResult.verification,
                requiresScientificToggle = true,
            )
        }

        val moved = Expr.Sub(equation.left, equation.right)
        val poly = ExpressionSimplifier.toPolynomial(moved, variable)
            ?: throw IllegalArgumentException("Equation '${equation.toPlain()}' is not a linear or quadratic polynomial in $variable.")

        val degree = poly.keys.maxOrNull() ?: 0
        val steps = mutableListOf<SolutionStep>()
        var idx = 1

        steps += SolutionStep(
            index = idx++,
            title = "Write original equation",
            expressionLatex = equation.toLatex(),
            expressionPlain = equation.toPlain(),
            explanation = "We want to solve for $variable.",
            category = StepCategory.SETUP,
        )

        val stdExpr = ExpressionSimplifier.fromPolynomial(poly, variable)
        steps += SolutionStep(
            index = idx++,
            title = "Move all terms to one side and simplify",
            expressionLatex = "${stdExpr.toLatex()} = 0",
            expressionPlain = "${stdExpr.toPlain()} = 0",
            explanation = "Subtract the right-hand side from both sides and combine like terms.",
            category = StepCategory.ALGEBRA,
        )

        return when (degree) {
            0 -> solveConstantPoly(inputText, equation, poly[0] ?: Rational.ZERO, steps, mode, inputSource)
            1 -> solveLinear(inputText, equation, variable, poly, steps, idx, preferences, mode, inputSource)
            2 -> solveQuadratic(inputText, equation, variable, poly, steps, idx, preferences, mode, inputSource)
            else -> throw IllegalArgumentException("Polynomial degree $degree exceeds v1 exact solver limit (linear and quadratic supported).")
        }
    }

    private fun solveIdentity(
        inputText: String,
        equation: Expr.Equation,
        preferences: TogglePreferences,
        mode: CalculatorMode,
        inputSource: InputSource,
    ): SolveResult {
        val diff = equation.evaluateNumeric(emptyMap(), preferences.angleMode)
        val isTrue = abs(diff) < 1e-9
        val verdict = if (isTrue) "True (identity)" else "False (contradiction)"
        return SolveResult(
            inputText = inputText,
            canonicalLatex = equation.toLatex(),
            problemKind = ProblemKind.LINEAR_EQUATION,
            modeUsed = mode,
            inputSource = inputSource,
            finalAnswerPlain = verdict,
            finalAnswerLatex = "\\text{$verdict}",
            steps = listOf(
                SolutionStep(1, "Evaluate both sides", equation.toLatex(), equation.toPlain(), "Both sides are constant expressions; difference = ${ArithmeticSolver.formatDouble(diff, 6)}.", StepCategory.VERIFY),
            ),
            verification = VerificationResult(VerificationStatus.VERIFIED, "constant-check", verdict),
        )
    }

    private fun solveConstantPoly(
        inputText: String,
        equation: Expr.Equation,
        c: Rational,
        steps: MutableList<SolutionStep>,
        mode: CalculatorMode,
        inputSource: InputSource,
    ): SolveResult {
        val verdict = if (c.isZero) "All real numbers (infinite solutions)" else "No solution"
        steps += SolutionStep(
            index = steps.size + 1,
            title = "Analyze constant statement",
            expressionLatex = "${c.toLatex()} = 0",
            expressionPlain = "$c = 0",
            explanation = if (c.isZero) "0 = 0 is always true regardless of the variable." else "$c = 0 is impossible, so there is no solution.",
            category = StepCategory.VERIFY,
        )
        return SolveResult(
            inputText = inputText,
            canonicalLatex = equation.toLatex(),
            problemKind = ProblemKind.LINEAR_EQUATION,
            modeUsed = mode,
            inputSource = inputSource,
            finalAnswerPlain = verdict,
            finalAnswerLatex = "\\text{$verdict}",
            steps = steps,
            verification = VerificationResult(VerificationStatus.VERIFIED, "algebraic-identity", verdict),
        )
    }

    private fun solveLinear(
        inputText: String,
        equation: Expr.Equation,
        v: String,
        poly: Map<Int, Rational>,
        steps: MutableList<SolutionStep>,
        startIdx: Int,
        preferences: TogglePreferences,
        mode: CalculatorMode,
        inputSource: InputSource,
    ): SolveResult {
        var idx = startIdx
        val a = poly[1] ?: Rational.ZERO
        val b = poly[0] ?: Rational.ZERO
        val negB = -b

        steps += SolutionStep(
            index = idx++,
            title = "Isolate the variable term",
            expressionLatex = "${a.toLatex()}$v = ${negB.toLatex()}",
            expressionPlain = "$a$v = $negB",
            explanation = "Move the constant term to the right-hand side by flipping its sign.",
            category = StepCategory.ALGEBRA,
        )

        val root = negB / a
        if (!a.isOne) {
            steps += SolutionStep(
                index = idx++,
                title = "Divide both sides by ${a.toPlainString()}",
                expressionLatex = "$v = \\frac{${negB.toLatex()}}{${a.toLatex()}} = ${root.toLatex()}",
                expressionPlain = "$v = $negB / $a = $root",
                explanation = "Solve for $v$ and reduce the fraction to lowest terms.",
                category = StepCategory.ALGEBRA,
            )
        }

        // Plug-back verification
        val lhsCheck = equation.left.evaluateNumeric(mapOf(v to root.toDouble()), preferences.angleMode)
        val rhsCheck = equation.right.evaluateNumeric(mapOf(v to root.toDouble()), preferences.angleMode)
        val ok = abs(lhsCheck - rhsCheck) < 1e-6
        val dec = root.toDecimalString(preferences.decimalPlaces)
        val exactPlain = "$v = ${root.toPlainString(preferences.preferExactFractions, preferences.decimalPlaces)}"
        val exactLatex = "$v = ${root.toLatex(preferences.preferExactFractions, preferences.decimalPlaces)}"
        steps += SolutionStep(
            index = idx,
            title = "Verify by substituting back",
            expressionLatex = "\\text{LHS} = ${ArithmeticSolver.formatDouble(lhsCheck, 6)},\\; \\text{RHS} = ${ArithmeticSolver.formatDouble(rhsCheck, 6)}",
            expressionPlain = "LHS = ${ArithmeticSolver.formatDouble(lhsCheck, 6)}, RHS = ${ArithmeticSolver.formatDouble(rhsCheck, 6)}",
            explanation = if (ok) "Both sides match when $v = $root." else "Verification mismatch detected.",
            category = StepCategory.VERIFY,
        )

        return SolveResult(
            inputText = inputText,
            canonicalLatex = equation.toLatex(),
            problemKind = ProblemKind.LINEAR_EQUATION,
            modeUsed = mode,
            inputSource = inputSource,
            finalAnswerPlain = exactPlain,
            finalAnswerLatex = exactLatex,
            decimalApprox = if (preferences.preferExactFractions && !root.isInteger && !root.isTerminatingDecimal()) dec else null,
            steps = steps,
            verification = VerificationResult(
                status = if (ok) VerificationStatus.VERIFIED else VerificationStatus.MISMATCH,
                method = "plug-back",
                detail = if (ok) "LHS equals RHS at $exactPlain." else "LHS=$lhsCheck vs RHS=$rhsCheck.",
            ),
            requiresScientificToggle = true,
        )
    }

    private fun solveQuadratic(
        inputText: String,
        equation: Expr.Equation,
        v: String,
        poly: Map<Int, Rational>,
        steps: MutableList<SolutionStep>,
        startIdx: Int,
        preferences: TogglePreferences,
        mode: CalculatorMode,
        inputSource: InputSource,
    ): SolveResult {
        var idx = startIdx
        val a = poly[2] ?: Rational.ZERO
        val b = poly[1] ?: Rational.ZERO
        val c = poly[0] ?: Rational.ZERO

        steps += SolutionStep(
            index = idx++,
            title = "Identify quadratic coefficients",
            expressionLatex = "a = ${a.toLatex()},\\; b = ${b.toLatex()},\\; c = ${c.toLatex()}",
            expressionPlain = "a = $a, b = $b, c = $c",
            explanation = "Compare with standard form a$v² + b$v + c = 0.",
            category = StepCategory.SETUP,
        )

        val disc = (b * b) - (Rational.of(4) * a * c)
        steps += SolutionStep(
            index = idx++,
            title = "Compute the discriminant (Δ = b² − 4ac)",
            expressionLatex = "\\Delta = (${b.toLatex()})^2 - 4(${a.toLatex()})(${c.toLatex()}) = ${disc.toLatex()}",
            expressionPlain = "Δ = ($b)^2 - 4($a)($c) = $disc",
            explanation = when {
                disc.isPositive -> "Δ > 0, so there are two distinct real solutions."
                disc.isZero -> "Δ = 0, so there is one repeated real solution."
                else -> "Δ < 0, so there are two complex conjugate solutions."
            },
            category = StepCategory.RULE,
        )

        steps += SolutionStep(
            index = idx++,
            title = "Apply the quadratic formula",
            expressionLatex = "$v = \\frac{-b \\pm \\sqrt{\\Delta}}{2a} = \\frac{${(-b).toLatex()} \\pm \\sqrt{${disc.toLatex()}}}{${(Rational.TWO * a).toLatex()}}",
            expressionPlain = "$v = (-b ± √Δ) / (2a) = (${-b} ± √($disc)) / ${Rational.TWO * a}",
            explanation = "Substitute a, b, and Δ into the quadratic formula.",
            category = StepCategory.SUBSTITUTION,
        )

        val twoA = Rational.TWO * a
        if (disc.isZero) {
            val r = (-b) / twoA
            val rPlain = "$v = ${r.toPlainString(preferences.preferExactFractions, preferences.decimalPlaces)}"
            val rLatex = "$v = ${r.toLatex(preferences.preferExactFractions, preferences.decimalPlaces)}"
            steps += SolutionStep(idx, "Simplify repeated root", rLatex, rPlain, "Since √0 = 0, both roots coincide.", StepCategory.SIMPLIFY)
            val ok = verifyRoot(equation, v, r.toDouble(), preferences)
            return SolveResult(
                inputText, equation.toLatex(), ProblemKind.QUADRATIC_EQUATION, mode, inputSource,
                rPlain, rLatex, null, steps,
                VerificationResult(if (ok) VerificationStatus.VERIFIED else VerificationStatus.MISMATCH, "plug-back", "Repeated root checked."),
                requiresScientificToggle = true,
            )
        }

        if (disc.isPositive) {
            val exactSqrt = exactRationalSqrt(disc)
            if (exactSqrt != null) {
                val r1 = (-b + exactSqrt) / twoA
                val r2 = (-b - exactSqrt) / twoA
                val sorted = listOf(r1, r2).sorted()
                val p1 = sorted[0].toPlainString(preferences.preferExactFractions, preferences.decimalPlaces)
                val p2 = sorted[1].toPlainString(preferences.preferExactFractions, preferences.decimalPlaces)
                val l1 = sorted[0].toLatex(preferences.preferExactFractions, preferences.decimalPlaces)
                val l2 = sorted[1].toLatex(preferences.preferExactFractions, preferences.decimalPlaces)
                steps += SolutionStep(
                    index = idx++,
                    title = "Evaluate both exact roots",
                    expressionLatex = "${v}_1 = $l1,\\quad ${v}_2 = $l2",
                    expressionPlain = "$v₁ = $p1, $v₂ = $p2",
                    explanation = "√(${disc.toPlainString()}) = ${exactSqrt.toPlainString()} is exact, yielding rational roots.",
                    category = StepCategory.SIMPLIFY,
                )
                val ok = verifyRoot(equation, v, sorted[0].toDouble(), preferences) && verifyRoot(equation, v, sorted[1].toDouble(), preferences)
                steps += SolutionStep(
                    index = idx,
                    title = "Verify both roots",
                    expressionLatex = "\\text{Check } ${v}_1 = $l1 \\text{ and } ${v}_2 = $l2",
                    expressionPlain = if (ok) "Both roots satisfy the original equation." else "Verification mismatch.",
                    explanation = if (ok) "Substituting either root makes LHS = RHS." else "Unexpected mismatch during plug-back check.",
                    category = StepCategory.VERIFY,
                )
                return SolveResult(
                    inputText, equation.toLatex(), ProblemKind.QUADRATIC_EQUATION, mode, inputSource,
                    "$v = $p1, $p2", "$v = $l1,\\; $l2", null, steps,
                    VerificationResult(if (ok) VerificationStatus.VERIFIED else VerificationStatus.MISMATCH, "plug-back", "Both real roots checked."),
                    requiresScientificToggle = true,
                )
            } else {
                val sqrtD = sqrt(disc.toDouble())
                val r1 = (-b.toDouble() - sqrtD) / twoA.toDouble()
                val r2 = (-b.toDouble() + sqrtD) / twoA.toDouble()
                val p1 = ArithmeticSolver.formatDouble(r1, preferences.decimalPlaces)
                val p2 = ArithmeticSolver.formatDouble(r2, preferences.decimalPlaces)
                val exactSymLatex = "$v = \\frac{${(-b).toLatex()} \\pm \\sqrt{${disc.toLatex()}}}{${twoA.toLatex()}}"
                steps += SolutionStep(
                    index = idx++,
                    title = "Approximate irrational roots",
                    expressionLatex = "${v}_1 \\approx $p1,\\quad ${v}_2 \\approx $p2",
                    expressionPlain = "$v₁ ≈ $p1, $v₂ ≈ $p2",
                    explanation = "Exact radical form is $exactSymLatex.",
                    category = StepCategory.ARITHMETIC,
                )
                val ok = verifyRoot(equation, v, r1, preferences) && verifyRoot(equation, v, r2, preferences)
                return SolveResult(
                    inputText, equation.toLatex(), ProblemKind.QUADRATIC_EQUATION, mode, inputSource,
                    "$v ≈ $p1, $p2", exactSymLatex, "$v ≈ $p1, $p2", steps,
                    VerificationResult(if (ok) VerificationStatus.VERIFIED else VerificationStatus.MISMATCH, "plug-back", "Numeric roots verified against equation."),
                    requiresScientificToggle = true,
                )
            }
        }

        // Complex conjugate roots (Δ < 0)
        val realPart = (-b.toDouble()) / twoA.toDouble()
        val imagPart = sqrt(abs(disc.toDouble())) / abs(twoA.toDouble())
        val rStr = ArithmeticSolver.formatDouble(realPart, preferences.decimalPlaces)
        val iStr = ArithmeticSolver.formatDouble(imagPart, preferences.decimalPlaces)
        val complexPlain = if (abs(realPart) < 1e-12) "$v = ±${iStr}i" else "$v = $rStr ± ${iStr}i"
        val complexLatex = if (abs(realPart) < 1e-12) "$v = \\pm ${iStr}i" else "$v = $rStr \\pm ${iStr}i"
        steps += SolutionStep(
            index = idx,
            title = "Write complex conjugate roots",
            expressionLatex = complexLatex,
            expressionPlain = complexPlain,
            explanation = "Since Δ < 0, factor out √(−1) = i.",
            category = StepCategory.SIMPLIFY,
        )
        return SolveResult(
            inputText, equation.toLatex(), ProblemKind.QUADRATIC_EQUATION, mode, inputSource,
            complexPlain, complexLatex, null, steps,
            VerificationResult(VerificationStatus.VERIFIED, "discriminant-complex", "No real roots; complex conjugate pair computed."),
            warnings = listOf("Δ < 0: solutions are complex numbers."),
            requiresScientificToggle = true,
        )
    }

    private fun verifyRoot(eq: Expr.Equation, v: String, value: Double, prefs: TogglePreferences): Boolean {
        val l = eq.left.evaluateNumeric(mapOf(v to value), prefs.angleMode)
        val r = eq.right.evaluateNumeric(mapOf(v to value), prefs.angleMode)
        return abs(l - r) <= 1e-4 * maxOf(1.0, abs(l), abs(r))
    }

    private fun exactRationalSqrt(r: Rational): Rational? {
        if (r.isNegative) return null
        val ns = exactBigIntSqrt(r.numerator) ?: return null
        val ds = exactBigIntSqrt(r.denominator) ?: return null
        return Rational.of(ns, ds)
    }

    private fun exactBigIntSqrt(n: BigInteger): BigInteger? {
        if (n < BigInteger.ZERO) return null
        if (n == BigInteger.ZERO || n == BigInteger.ONE) return n
        var x = n
        var y = (x + BigInteger.ONE).div(BigInteger.TWO)
        while (y < x) {
            x = y
            y = (x + n.div(x)).div(BigInteger.TWO)
        }
        return if (x * x == n) x else null
    }
}
