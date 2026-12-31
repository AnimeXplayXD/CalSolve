package com.cal.solve.math.engine

import com.cal.solve.contracts.CalculatorMode
import com.cal.solve.contracts.InputSource
import com.cal.solve.contracts.ProblemIR
import com.cal.solve.contracts.ProblemKind
import com.cal.solve.contracts.TogglePreferences
import com.cal.solve.math.model.Expr
import com.cal.solve.math.model.FeatureDisabledException
import com.cal.solve.math.model.SolveResult
import com.cal.solve.math.model.usesScientificFeatures
import com.cal.solve.math.parser.MathParser

/**
 * Single deterministic entry point for `:core:math-engine`.
 *
 * Key product guarantees enforced here:
 * 1. **Modular toggles:** When [mode] is [CalculatorMode.SIMPLE] and
 *    [TogglePreferences.scientificEnabled] is `false`, scientific/calculus tokens are rejected
 *    with a clear [FeatureDisabledException] pointing the user to the Scientific or Math Notes toggle.
 * 2. **Apple Math Notes-style Step-by-Step toggle:** ALL solvers compute the full `steps` list
 *    upfront inside [SolveResult]. Use [SolveResult.projectForUi] with [TogglePreferences.stepByStepEnabled]
 *    so default view shows **just the answer**, and flipping the toggle ON immediately displays the
 *    full one-go step-by-step guide for the current answer AND all future answers.
 */
class CalSolveEngine(
    private val verifier: CasVerifier = NumericCasVerifier,
) {

    fun solve(
        input: String,
        preferences: TogglePreferences = TogglePreferences(),
        mode: CalculatorMode = if (preferences.scientificEnabled) CalculatorMode.SCIENTIFIC else CalculatorMode.SIMPLE,
        inputSource: InputSource = InputSource.KEYPAD,
    ): SolveResult {
        val sanitizedInput = MathParser.sanitizeExpression(input)
        val expr = MathParser.parse(input)

        val scientificRequired = expr.usesScientificFeatures()
        val scientificAllowed = mode == CalculatorMode.MATH_NOTES ||
            mode == CalculatorMode.SCIENTIFIC ||
            preferences.scientificEnabled

        if (scientificRequired && !scientificAllowed) {
            throw FeatureDisabledException(
                requiredToggle = "scientificEnabled",
                message = "Enable 'Functions / Scientific' or switch to 'Math Notes' to evaluate '${sanitizedInput.trim()}'.",
            )
        }

        // Check percentage adjustments first (150 + 18%, 500 - 20%, 20% of 450)
        PercentageSolver.trySolveAst(sanitizedInput, expr, preferences, mode, inputSource)?.let {
            return it
        }

        return when (expr) {
            is Expr.Equation -> EquationSolver.solve(sanitizedInput, expr, preferences, mode, inputSource)
            is Expr.DerivativeExpr -> DerivativeSolver.solve(sanitizedInput, expr, mode, inputSource, verifier)
            is Expr.IntegralExpr -> IntegralSolver.solve(sanitizedInput, expr, preferences, mode, inputSource, verifier)
            else -> ArithmeticSolver.solve(sanitizedInput, expr, preferences, mode, inputSource)
        }
    }

    /**
     * Solves a structured [ProblemIR] emitted by Milestone 4's on-device parser (Ink, Camera, or Voice)
     * after the user has confirmed the editable preview.
     */
    fun solveFromIr(
        ir: ProblemIR,
        preferences: TogglePreferences = TogglePreferences(),
    ): SolveResult {
        val mode = CalculatorMode.MATH_NOTES
        return when (ir.problemType) {
            ProblemKind.FINANCE_INTEREST -> {
                val p = findNumericQuantity(ir, "principal", "p")
                val r = findNumericQuantity(ir, "rate", "r")
                val t = findNumericQuantity(ir, "years", "time", "t")
                val nRaw = ir.givenQuantities.firstOrNull { it.label.lowercase() in setOf("compounds", "n") }
                    ?.value?.let(::cleanNumericString)
                val n = nRaw?.toDoubleOrNull()?.toInt()?.takeIf { it > 0 } ?: 12
                PercentageSolver.solveCompoundInterest(p, r, t, n)
            }
            ProblemKind.FINANCE_EMI -> {
                val p = findNumericQuantity(ir, "principal", "loan", "p")
                val r = findNumericQuantity(ir, "rate", "r")
                val tenureSpec = ir.givenQuantities.firstOrNull { q ->
                    listOf("months", "tenure", "n", "years", "time").any { it.equals(q.label, ignoreCase = true) }
                } ?: throw IllegalArgumentException("Missing required quantity (months/tenure/n) in ProblemIR.")
                val rawNum = cleanNumericString(tenureSpec.value).toDoubleOrNull()
                    ?: throw IllegalArgumentException("Invalid loan tenure '${tenureSpec.value}'.")
                val unitLower = (tenureSpec.unit ?: tenureSpec.label).lowercase()
                val months = if (unitLower.contains("year") || unitLower == "yr" || unitLower == "y") {
                    (rawNum * 12.0).toInt()
                } else {
                    rawNum.toInt()
                }
                PercentageSolver.solveEmi(p, r, months)
            }
            else -> solve(
                input = ir.normalizedExpression,
                preferences = preferences,
                mode = mode,
                inputSource = ir.source,
            )
        }
    }

    private fun findNumericQuantity(ir: ProblemIR, vararg labels: String): String {
        val raw = ir.givenQuantities.firstOrNull { q -> labels.any { it.equals(q.label, ignoreCase = true) } }?.value
            ?: throw IllegalArgumentException("Missing required quantity (${labels.joinToString("/")}) in ProblemIR.")
        val cleaned = cleanNumericString(raw)
        require(cleaned.isNotEmpty()) { "Invalid numeric value '$raw'." }
        return cleaned
    }

    private fun cleanNumericString(raw: String): String {
        val noCurrencyOrCommas = raw.trim()
            .replace(Regex("""[₹$€£¥,%]"""), "")
            .replace(Regex("""\b(?:INR|USD|EUR|GBP|Rs\.?)\b""", RegexOption.IGNORE_CASE), "")
            .trim()
        return Regex("""-?\d+(?:\.\d+)?""").find(noCurrencyOrCommas)?.value.orEmpty()
    }
}
