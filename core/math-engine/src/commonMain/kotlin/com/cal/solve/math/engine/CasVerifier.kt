package com.cal.solve.math.engine

import com.cal.solve.contracts.AngleMode
import com.cal.solve.math.model.Expr
import com.cal.solve.math.model.Rational
import com.cal.solve.math.model.VerificationResult
import com.cal.solve.math.model.VerificationStatus
import com.cal.solve.math.model.evaluateNumeric
import com.cal.solve.math.model.numericIntegrateSimpson
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

/**
 * Pluggable verifier interface so CalSolve stays bloat-free with pure Kotlin by default,
 * while permitting an optional external CAS adapter later if needed.
 */
interface CasVerifier {
    fun verifyEquivalent(
        expected: Expr,
        actual: Expr,
        variable: String,
        angleMode: AngleMode = AngleMode.RAD,
    ): VerificationResult

    fun verifyDerivative(
        original: Expr,
        derivative: Expr,
        variable: String,
        angleMode: AngleMode = AngleMode.RAD,
    ): VerificationResult

    fun verifyAntiderivative(
        integrand: Expr,
        antiderivative: Expr,
        variable: String,
        angleMode: AngleMode = AngleMode.RAD,
    ): VerificationResult

    fun verifyDefiniteIntegral(
        integrand: Expr,
        lower: Expr,
        upper: Expr,
        symbolicValue: Double,
        variable: String,
        angleMode: AngleMode = AngleMode.RAD,
    ): VerificationResult
}

object NumericCasVerifier : CasVerifier {

    private val samplePoints = listOf(0.37, 0.73, 1.19, 1.61, 2.13, 2.71)

    override fun verifyEquivalent(
        expected: Expr,
        actual: Expr,
        variable: String,
        angleMode: AngleMode,
    ): VerificationResult {
        var compared = 0
        var maxRelErr = 0.0
        for (x in samplePoints) {
            val v1 = runCatching { expected.evaluateNumeric(mapOf(variable to x), angleMode) }.getOrNull() ?: continue
            val v2 = runCatching { actual.evaluateNumeric(mapOf(variable to x), angleMode) }.getOrNull() ?: continue
            if (!v1.isFinite() || !v2.isFinite()) continue
            val scale = maxOf(1.0, abs(v1), abs(v2))
            val relErr = abs(v1 - v2) / scale
            maxRelErr = maxOf(maxRelErr, relErr)
            compared++
            if (relErr > 1e-4) {
                return VerificationResult(
                    status = VerificationStatus.MISMATCH,
                    method = "multi-point-numeric",
                    detail = "Diverged at $variable=$x (expected=$v1, actual=$v2).",
                )
            }
        }
        return if (compared > 0) {
            VerificationResult(
                status = VerificationStatus.APPROXIMATE_CHECK_PASSED,
                method = "multi-point-numeric",
                detail = "Matched at $compared sample points (max rel error ${formatSci(maxRelErr)}).",
            )
        } else {
            VerificationResult(
                status = VerificationStatus.SKIPPED,
                method = "multi-point-numeric",
                detail = "No finite real sample points available.",
            )
        }
    }

    override fun verifyDerivative(
        original: Expr,
        derivative: Expr,
        variable: String,
        angleMode: AngleMode,
    ): VerificationResult {
        var compared = 0
        var maxRelErr = 0.0
        for (x in samplePoints) {
            val h = 1e-6 * maxOf(1.0, abs(x))
            val fPlus = runCatching { original.evaluateNumeric(mapOf(variable to (x + h)), angleMode) }.getOrNull() ?: continue
            val fMinus = runCatching { original.evaluateNumeric(mapOf(variable to (x - h)), angleMode) }.getOrNull() ?: continue
            val numDeriv = (fPlus - fMinus) / (2.0 * h)
            val symDeriv = runCatching { derivative.evaluateNumeric(mapOf(variable to x), angleMode) }.getOrNull() ?: continue
            if (!numDeriv.isFinite() || !symDeriv.isFinite()) continue
            val scale = maxOf(1.0, abs(numDeriv), abs(symDeriv))
            val relErr = abs(numDeriv - symDeriv) / scale
            maxRelErr = maxOf(maxRelErr, relErr)
            compared++
            if (relErr > 1e-3) {
                return VerificationResult(
                    status = VerificationStatus.MISMATCH,
                    method = "central-difference",
                    detail = "Derivative mismatch at $variable=$x (numeric=$numDeriv, symbolic=$symDeriv).",
                )
            }
        }
        return if (compared > 0) {
            VerificationResult(
                status = VerificationStatus.VERIFIED,
                method = "central-difference",
                detail = "Verified at $compared points against finite difference (max rel error ${formatSci(maxRelErr)}).",
            )
        } else {
            VerificationResult(
                status = VerificationStatus.SKIPPED,
                method = "central-difference",
                detail = "Skipped — no finite real sample points.",
            )
        }
    }

    override fun verifyAntiderivative(
        integrand: Expr,
        antiderivative: Expr,
        variable: String,
        angleMode: AngleMode,
    ): VerificationResult {
        // Differentiate F(x) numerically and compare to f(x) at positive sample points (safe for ln|x| / sqrt).
        var compared = 0
        var maxRelErr = 0.0
        for (x in samplePoints) {
            val h = 1e-6 * maxOf(1.0, abs(x))
            val fPlus = runCatching { antiderivative.evaluateNumeric(mapOf(variable to (x + h)), angleMode) }.getOrNull() ?: continue
            val fMinus = runCatching { antiderivative.evaluateNumeric(mapOf(variable to (x - h)), angleMode) }.getOrNull() ?: continue
            val derivOfF = (fPlus - fMinus) / (2.0 * h)
            val expected = runCatching { integrand.evaluateNumeric(mapOf(variable to x), angleMode) }.getOrNull() ?: continue
            if (!derivOfF.isFinite() || !expected.isFinite()) continue
            val scale = maxOf(1.0, abs(expected), abs(derivOfF))
            val relErr = abs(derivOfF - expected) / scale
            maxRelErr = maxOf(maxRelErr, relErr)
            compared++
            if (relErr > 1e-3) {
                return VerificationResult(
                    status = VerificationStatus.MISMATCH,
                    method = "derivative-check",
                    detail = "d/d$variable[F] differed from integrand at $variable=$x (got $derivOfF, expected $expected).",
                )
            }
        }
        return if (compared > 0) {
            VerificationResult(
                status = VerificationStatus.VERIFIED,
                method = "derivative-check",
                detail = "Confirmed d/d$variable[F($variable)] = f($variable) at $compared points (max rel error ${formatSci(maxRelErr)}).",
            )
        } else {
            VerificationResult(
                status = VerificationStatus.SKIPPED,
                method = "derivative-check",
                detail = "No finite sample points available to verify antiderivative.",
            )
        }
    }

    override fun verifyDefiniteIntegral(
        integrand: Expr,
        lower: Expr,
        upper: Expr,
        symbolicValue: Double,
        variable: String,
        angleMode: AngleMode,
    ): VerificationResult {
        val a = runCatching { lower.evaluateNumeric(emptyMap(), angleMode) }.getOrNull()
            ?: return VerificationResult(VerificationStatus.SKIPPED, "simpson-check", "Non-numeric lower bound.")
        val b = runCatching { upper.evaluateNumeric(emptyMap(), angleMode) }.getOrNull()
            ?: return VerificationResult(VerificationStatus.SKIPPED, "simpson-check", "Non-numeric upper bound.")
        val approx = runCatching {
            numericIntegrateSimpson(integrand, variable, a, b, emptyMap(), angleMode, intervals = 400)
        }.getOrNull() ?: return VerificationResult(
            VerificationStatus.SKIPPED,
            "simpson-check",
            "Integrand could not be sampled cleanly over [$a, $b].",
        )
        if (!approx.isFinite()) {
            return VerificationResult(VerificationStatus.SKIPPED, "simpson-check", "Singularity in numeric sampling.")
        }
        val scale = maxOf(1.0, abs(approx), abs(symbolicValue))
        val relErr = abs(approx - symbolicValue) / scale
        return if (relErr <= 1e-3) {
            VerificationResult(
                status = VerificationStatus.VERIFIED,
                method = "simpson-check",
                detail = "Matches composite Simpson quadrature (~${Rational.formatDoubleFixed(approx, 6)}, rel err ${formatSci(relErr)}).",
            )
        } else {
            VerificationResult(
                status = VerificationStatus.MISMATCH,
                method = "simpson-check",
                detail = "Symbolic ($symbolicValue) vs Simpson quadrature ($approx).",
            )
        }
    }

    private fun formatSci(value: Double): String {
        if (value == 0.0 || !value.isFinite()) return value.toString()
        val sign = if (value < 0.0) "-" else ""
        val absVal = abs(value)
        val exp = floor(log10(absVal)).toInt()
        val mantissa = absVal / 10.0.pow(exp)
        val expSign = if (exp >= 0) "+" else "-"
        val expAbs = abs(exp).toString().padStart(2, '0')
        return "$sign${Rational.formatDoubleFixed(mantissa, 2)}e$expSign$expAbs"
    }
}
