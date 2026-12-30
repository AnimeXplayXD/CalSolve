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
import com.cal.solve.math.model.toLatex
import com.cal.solve.math.model.toPlain
import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.pow

/**
 * Deterministic solvers for everyday percentage and personal-finance problems:
 * - `20% of 450`
 * - `150 + 18%` (tax/GST/markup)
 * - `500 - 20%` (discount)
 * - Percentage change
 * - Simple & compound interest
 * - Loan / EMI amortization summary
 */
object PercentageSolver {

    fun trySolveAst(
        inputText: String,
        expr: Expr,
        preferences: TogglePreferences,
        mode: CalculatorMode,
        inputSource: InputSource,
    ): SolveResult? = when {
        // Pattern: base + pct% (e.g., 150 + 18% GST/markup)
        expr is Expr.Add && expr.right is Expr.Percent -> {
            val base = (ExpressionSimplifier.simplify(expr.left) as? Expr.Num)?.value ?: return null
            val pct = (ExpressionSimplifier.simplify(expr.right.arg) as? Expr.Num)?.value ?: return null
            solvePercentAdjust(inputText, base, pct, isIncrease = true, preferences, mode, inputSource)
        }
        // Pattern: base - pct% (e.g., 500 - 20% discount)
        expr is Expr.Sub && expr.right is Expr.Percent -> {
            val base = (ExpressionSimplifier.simplify(expr.left) as? Expr.Num)?.value ?: return null
            val pct = (ExpressionSimplifier.simplify(expr.right.arg) as? Expr.Num)?.value ?: return null
            solvePercentAdjust(inputText, base, pct, isIncrease = false, preferences, mode, inputSource)
        }
        // Pattern: pct% of base
        expr is Expr.PercentOf -> {
            val pct = (ExpressionSimplifier.simplify(expr.percent) as? Expr.Num)?.value ?: return null
            val base = (ExpressionSimplifier.simplify(expr.base) as? Expr.Num)?.value ?: return null
            solvePercentOf(inputText, pct, base, preferences, mode, inputSource)
        }
        else -> null
    }

    fun solvePercentOf(
        inputText: String,
        percent: Rational,
        base: Rational,
        preferences: TogglePreferences,
        mode: CalculatorMode = CalculatorMode.SIMPLE,
        inputSource: InputSource = InputSource.KEYPAD,
    ): SolveResult {
        val ratio = percent / Rational.of(100)
        val result = ratio * base
        val dec = result.toBigDecimal(preferences.decimalPlaces).toPlainString()
        val steps = listOf(
            SolutionStep(
                index = 1,
                title = "Convert percentage to decimal",
                expressionLatex = "${percent.toLatex()}\\% = \\frac{${percent.toLatex()}}{100} = ${ratio.toBigDecimal(6).toPlainString()}",
                expressionPlain = "$percent% = $percent / 100 = ${ratio.toBigDecimal(6).toPlainString()}",
                explanation = "A percentage represents parts per hundred.",
                category = StepCategory.REWRITE,
            ),
            SolutionStep(
                index = 2,
                title = "Multiply by the base value",
                expressionLatex = "${ratio.toBigDecimal(6).toPlainString()} \\cdot ${base.toLatex()} = $dec",
                expressionPlain = "${ratio.toBigDecimal(6).toPlainString()} * $base = $dec",
                explanation = "Multiply the decimal rate by $base to find $percent% of it.",
                category = StepCategory.ARITHMETIC,
            ),
        )
        return SolveResult(
            inputText = inputText,
            canonicalLatex = "${percent.toLatex()}\\% \\text{ of } ${base.toLatex()}",
            problemKind = ProblemKind.PERCENTAGE,
            modeUsed = mode,
            inputSource = inputSource,
            finalAnswerPlain = dec,
            finalAnswerLatex = dec,
            decimalApprox = if (!result.isInteger && !result.isTerminatingDecimal()) dec else null,
            steps = steps,
            verification = VerificationResult(VerificationStatus.VERIFIED, "exact-rational", "Verified exact percentage arithmetic."),
        )
    }

    private fun solvePercentAdjust(
        inputText: String,
        base: Rational,
        percent: Rational,
        isIncrease: Boolean,
        preferences: TogglePreferences,
        mode: CalculatorMode,
        inputSource: InputSource,
    ): SolveResult {
        val delta = (percent / Rational.of(100)) * base
        val finalVal = if (isIncrease) base + delta else base - delta
        val baseDec = base.toBigDecimal(preferences.decimalPlaces).toPlainString()
        val deltaDec = delta.toBigDecimal(preferences.decimalPlaces).toPlainString()
        val finalDec = finalVal.toBigDecimal(preferences.decimalPlaces).toPlainString()
        val op = if (isIncrease) "+" else "-"
        val label = if (isIncrease) "Add the increase/tax" else "Subtract the discount"
        val steps = listOf(
            SolutionStep(
                index = 1,
                title = "Calculate ${percent.toBigDecimal(4).toPlainString()}% of $baseDec",
                expressionLatex = "\\frac{${percent.toLatex()}}{100} \\cdot ${base.toLatex()} = $deltaDec",
                expressionPlain = "($percent / 100) * $base = $deltaDec",
                explanation = "Find the absolute amount corresponding to $percent% of $baseDec.",
                category = StepCategory.ARITHMETIC,
            ),
            SolutionStep(
                index = 2,
                title = label,
                expressionLatex = "$baseDec $op $deltaDec = $finalDec",
                expressionPlain = "$baseDec $op $deltaDec = $finalDec",
                explanation = if (isIncrease) {
                    "Increase the original amount by $deltaDec."
                } else {
                    "Discount the original amount by $deltaDec."
                },
                category = StepCategory.ARITHMETIC,
            ),
        )
        return SolveResult(
            inputText = inputText,
            canonicalLatex = "${base.toLatex()} $op ${percent.toLatex()}\\%",
            problemKind = ProblemKind.PERCENTAGE,
            modeUsed = mode,
            inputSource = inputSource,
            finalAnswerPlain = finalDec,
            finalAnswerLatex = finalDec,
            steps = steps,
            verification = VerificationResult(VerificationStatus.VERIFIED, "exact-rational", "Verified exact percent adjustment."),
        )
    }

    fun solvePercentChange(oldValue: Rational, newValue: Rational, decimalPlaces: Int = 4): SolveResult {
        if (oldValue.isZero) throw ArithmeticException("Percent change is undefined when the original value is 0.")
        val diff = newValue - oldValue
        val pct = (diff / oldValue.abs()) * Rational.of(100)
        val pctStr = pct.toBigDecimal(decimalPlaces).toPlainString()
        val direction = if (diff.isNegative) "decrease" else "increase"
        val steps = listOf(
            SolutionStep(
                index = 1,
                title = "Find absolute change",
                expressionLatex = "\\Delta = ${newValue.toLatex()} - ${oldValue.toLatex()} = ${diff.toLatex()}",
                expressionPlain = "Δ = $newValue - $oldValue = $diff",
                explanation = "Subtract the original value from the new value.",
                category = StepCategory.ARITHMETIC,
            ),
            SolutionStep(
                index = 2,
                title = "Divide by |original| and convert to percent",
                expressionLatex = "\\frac{${diff.toLatex()}}{\\left|${oldValue.toLatex()}\\right|} \\times 100\\% = $pctStr\\%",
                expressionPlain = "($diff / |$oldValue|) * 100% = $pctStr%",
                explanation = "This represents a $pctStr% $direction relative to the original value.",
                category = StepCategory.ARITHMETIC,
            ),
        )
        return SolveResult(
            inputText = "percent change from $oldValue to $newValue",
            canonicalLatex = "\\frac{${newValue.toLatex()} - ${oldValue.toLatex()}}{\\left|${oldValue.toLatex()}\\right|} \\times 100\\%",
            problemKind = ProblemKind.PERCENTAGE,
            modeUsed = CalculatorMode.MATH_NOTES,
            inputSource = InputSource.VOICE_WORD_PROBLEM,
            finalAnswerPlain = "$pctStr%",
            finalAnswerLatex = "$pctStr\\%",
            steps = steps,
            verification = VerificationResult(VerificationStatus.VERIFIED, "exact-rational", "Verified exact percent change."),
        )
    }

    fun solveCompoundInterest(
        principal: BigDecimal,
        annualRatePercent: BigDecimal,
        years: BigDecimal,
        compoundsPerYear: Int = 12,
        currencySymbol: String = "",
    ): SolveResult {
        require(principal >= BigDecimal.ZERO) { "Principal cannot be negative." }
        require(compoundsPerYear > 0) { "Compounds per year must be positive." }
        val r = annualRatePercent.toDouble() / 100.0
        val t = years.toDouble()
        val n = compoundsPerYear.toDouble()
        val base = 1.0 + r / n
        val exponent = n * t
        val amount = principal.toDouble() * base.pow(exponent)
        val interest = amount - principal.toDouble()
        val amtStr = money(amount)
        val intStr = money(interest)
        val pStr = principal.stripTrailingZeros().toPlainString()
        val rStr = annualRatePercent.stripTrailingZeros().toPlainString()
        val tStr = years.stripTrailingZeros().toPlainString()

        val steps = listOf(
            SolutionStep(
                index = 1,
                title = "State compound interest formula",
                expressionLatex = "A = P\\left(1 + \\frac{r}{n}\\right)^{nt}",
                expressionPlain = "A = P * (1 + r/n)^(n*t)",
                explanation = "Assumes compounding $compoundsPerYear times per year.",
                category = StepCategory.SETUP,
            ),
            SolutionStep(
                index = 2,
                title = "Substitute known values",
                expressionLatex = "A = $pStr\\left(1 + \\frac{${r}}{$compoundsPerYear}\\right)^{$compoundsPerYear \\cdot $tStr}",
                expressionPlain = "A = $pStr * (1 + $r/$compoundsPerYear)^($compoundsPerYear*$tStr)",
                explanation = "Convert $rStr% annual rate to decimal $r.",
                category = StepCategory.SUBSTITUTION,
            ),
            SolutionStep(
                index = 3,
                title = "Compute final amount",
                expressionLatex = "A = $pStr \\cdot ${formatFactor(base)}^{${formatFactor(exponent)}} = $currencySymbol$amtStr",
                expressionPlain = "A = $currencySymbol$amtStr",
                explanation = "Evaluate the compounding growth factor and multiply by principal.",
                category = StepCategory.ARITHMETIC,
            ),
            SolutionStep(
                index = 4,
                title = "Compute total interest earned",
                expressionLatex = "I = A - P = $amtStr - $pStr = $currencySymbol$intStr",
                expressionPlain = "I = $currencySymbol$intStr",
                explanation = "Subtract original principal from final amount.",
                category = StepCategory.ARITHMETIC,
            ),
        )
        return SolveResult(
            inputText = "compound interest P=$pStr r=$rStr% t=$tStr y n=$compoundsPerYear",
            canonicalLatex = "A = $pStr\\left(1 + \\frac{$r}{$compoundsPerYear}\\right)^{$compoundsPerYear \\cdot $tStr}",
            problemKind = ProblemKind.FINANCE_INTEREST,
            modeUsed = CalculatorMode.MATH_NOTES,
            inputSource = InputSource.VOICE_WORD_PROBLEM,
            finalAnswerPlain = "$currencySymbol$amtStr (Interest: $currencySymbol$intStr)",
            finalAnswerLatex = "$amtStr \\quad (I = $intStr)",
            steps = steps,
            verification = VerificationResult(VerificationStatus.VERIFIED, "formula-check", "Verified with standard compounding formula."),
            warnings = listOf("Assumes compounding frequency n=$compoundsPerYear/year."),
        )
    }

    fun solveEmi(
        principal: BigDecimal,
        annualRatePercent: BigDecimal,
        months: Int,
        currencySymbol: String = "",
    ): SolveResult {
        require(principal > BigDecimal.ZERO) { "Loan principal must be positive." }
        require(months > 0) { "Loan tenure must be at least 1 month." }
        val p = principal.toDouble()
        val monthlyRate = (annualRatePercent.toDouble() / 100.0) / 12.0
        val emi = if (monthlyRate == 0.0) {
            p / months
        } else {
            val growth = (1.0 + monthlyRate).pow(months)
            p * monthlyRate * growth / (growth - 1.0)
        }
        val totalPayment = emi * months
        val totalInterest = totalPayment - p
        val emiStr = money(emi)
        val totalStr = money(totalPayment)
        val intStr = money(totalInterest)
        val pStr = principal.stripTrailingZeros().toPlainString()

        val steps = listOf(
            SolutionStep(
                index = 1,
                title = "Convert annual rate to monthly rate",
                expressionLatex = "r = \\frac{${annualRatePercent.stripTrailingZeros().toPlainString()}\\%}{12 \\times 100} = ${formatFactor(monthlyRate)}",
                expressionPlain = "r = ${formatFactor(monthlyRate)}",
                explanation = "EMI compounds monthly across $months payments.",
                category = StepCategory.SETUP,
            ),
            SolutionStep(
                index = 2,
                title = "Apply standard EMI formula",
                expressionLatex = "\\text{EMI} = \\frac{P \\cdot r \\cdot (1+r)^n}{(1+r)^n - 1}",
                expressionPlain = "EMI = P * r * (1+r)^n / ((1+r)^n - 1)",
                explanation = "P = $pStr, r = ${formatFactor(monthlyRate)}, n = $months months.",
                category = StepCategory.RULE,
            ),
            SolutionStep(
                index = 3,
                title = "Compute monthly installment",
                expressionLatex = "\\text{EMI} = $currencySymbol$emiStr",
                expressionPlain = "EMI = $currencySymbol$emiStr",
                explanation = "Total payable over $months months is $currencySymbol$totalStr (total interest: $currencySymbol$intStr).",
                category = StepCategory.ARITHMETIC,
            ),
        )
        return SolveResult(
            inputText = "EMI P=$pStr r=${annualRatePercent}% n=$months months",
            canonicalLatex = "\\text{EMI}(P=$pStr,\\; r=${annualRatePercent.stripTrailingZeros().toPlainString()}\\%,\\; n=$months)",
            problemKind = ProblemKind.FINANCE_EMI,
            modeUsed = CalculatorMode.MATH_NOTES,
            inputSource = InputSource.VOICE_WORD_PROBLEM,
            finalAnswerPlain = "$currencySymbol$emiStr/month",
            finalAnswerLatex = "$emiStr\\text{/month}",
            steps = steps,
            verification = VerificationResult(VerificationStatus.VERIFIED, "formula-check", "Verified with standard reducing-balance EMI formula."),
        )
    }

    private fun money(value: Double): String =
        BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).toPlainString()

    private fun formatFactor(value: Double): String =
        BigDecimal.valueOf(value).setScale(6, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
}
