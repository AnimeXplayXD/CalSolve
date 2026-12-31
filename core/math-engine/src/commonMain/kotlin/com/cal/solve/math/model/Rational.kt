package com.cal.solve.math.model

import com.ionspin.kotlin.bignum.decimal.BigDecimal
import com.ionspin.kotlin.bignum.decimal.DecimalMode
import com.ionspin.kotlin.bignum.decimal.RoundingMode
import com.ionspin.kotlin.bignum.integer.BigInteger
import kotlinx.serialization.Serializable

/**
 * Exact arbitrary-precision rational number (`numerator / denominator`, always reduced, `denominator > 0`).
 *
 * Eliminates floating-point artifacts such as `0.1 + 0.2 = 0.30000000000000004` identically across
 * JVM/Android and iOS via `com.ionspin.kotlin:bignum`.
 */
@Serializable
@ConsistentCopyVisibility
data class Rational private constructor(
    private val numStr: String,
    private val denStr: String,
) : Comparable<Rational> {

    val numerator: BigInteger
        get() = BigInteger.parseString(numStr)

    val denominator: BigInteger
        get() = BigInteger.parseString(denStr)

    val isZero: Boolean
        get() = numerator == BigInteger.ZERO

    val isOne: Boolean
        get() = numerator == BigInteger.ONE && denominator == BigInteger.ONE

    val isNegativeOne: Boolean
        get() = numerator == BigInteger.ONE.negate() && denominator == BigInteger.ONE

    val isInteger: Boolean
        get() = denominator == BigInteger.ONE

    val isNegative: Boolean
        get() = numerator < BigInteger.ZERO

    val isPositive: Boolean
        get() = numerator > BigInteger.ZERO

    operator fun plus(other: Rational): Rational =
        of(numerator * other.denominator + other.numerator * denominator, denominator * other.denominator)

    operator fun minus(other: Rational): Rational =
        of(numerator * other.denominator - other.numerator * denominator, denominator * other.denominator)

    operator fun times(other: Rational): Rational =
        of(numerator * other.numerator, denominator * other.denominator)

    operator fun div(other: Rational): Rational {
        if (other.isZero) throw ArithmeticException("Division by zero")
        return of(numerator * other.denominator, denominator * other.numerator)
    }

    operator fun unaryMinus(): Rational = of(numerator.negate(), denominator)

    fun abs(): Rational = if (isNegative) -this else this

    fun pow(exponent: Int): Rational {
        if (exponent == 0) return ONE
        if (exponent > 0) return of(numerator.pow(exponent), denominator.pow(exponent))
        if (isZero) throw ArithmeticException("Zero cannot be raised to a negative power")
        val posExp = -exponent
        return of(denominator.pow(posExp), numerator.pow(posExp))
    }

    fun toDecimalString(scale: Int = 12): String {
        if (isInteger) return numStr
        val dm = DecimalMode(
            decimalPrecision = maxOf(scale + 12, 24).toLong(),
            roundingMode = RoundingMode.ROUND_HALF_AWAY_FROM_ZERO,
        )
        val raw = BigDecimal.fromBigInteger(numerator).divide(BigDecimal.fromBigInteger(denominator), dm)
        val rounded = raw.roundToDigitPositionAfterDecimalPoint(scale.toLong(), RoundingMode.ROUND_HALF_AWAY_FROM_ZERO)
        return stripTrailingZerosPlain(rounded.toStringExpanded())
    }

    fun toDouble(): Double {
        val dm = DecimalMode(decimalPrecision = 34L, roundingMode = RoundingMode.ROUND_HALF_AWAY_FROM_ZERO)
        return BigDecimal.fromBigInteger(numerator)
            .divide(BigDecimal.fromBigInteger(denominator), dm)
            .doubleValue(exactRequired = false)
    }

    fun isTerminatingDecimal(): Boolean {
        var d = denominator
        val two = BigInteger.TWO
        val five = BigInteger.fromLong(5L)
        while (d.rem(two) == BigInteger.ZERO) d = d.div(two)
        while (d.rem(five) == BigInteger.ZERO) d = d.div(five)
        return d == BigInteger.ONE
    }

    fun toPlainString(preferExactFraction: Boolean = true, maxDecimalPlaces: Int = 6): String {
        if (isInteger) return numStr
        return if (preferExactFraction) {
            "$numStr/$denStr"
        } else {
            toDecimalString(maxDecimalPlaces)
        }
    }

    fun toLatex(preferExactFraction: Boolean = true, maxDecimalPlaces: Int = 6): String {
        if (isInteger) return numStr
        if (!preferExactFraction) return toDecimalString(maxDecimalPlaces)
        return if (isNegative) {
            "-\\frac{${numerator.abs()}}{$denStr}"
        } else {
            "\\frac{$numStr}{$denStr}"
        }
    }

    override fun compareTo(other: Rational): Int =
        (numerator * other.denominator).compareTo(other.numerator * denominator)

    override fun toString(): String = toPlainString(preferExactFraction = true)

    companion object {
        val ZERO: Rational = of(BigInteger.ZERO, BigInteger.ONE)
        val ONE: Rational = of(BigInteger.ONE, BigInteger.ONE)
        val NEG_ONE: Rational = of(BigInteger.ONE.negate(), BigInteger.ONE)
        val TWO: Rational = of(BigInteger.TWO, BigInteger.ONE)

        fun of(num: Long, den: Long = 1L): Rational =
            of(BigInteger.fromLong(num), BigInteger.fromLong(den))

        fun of(num: BigInteger, den: BigInteger = BigInteger.ONE): Rational {
            if (den == BigInteger.ZERO) throw ArithmeticException("Denominator cannot be zero")
            if (num == BigInteger.ZERO) return Rational("0", "1")
            val negDen = den < BigInteger.ZERO
            val n = if (negDen) num.negate() else num
            val d = if (negDen) den.negate() else den
            val g = n.abs().gcd(d)
            return Rational(n.div(g).toString(), d.div(g).toString())
        }

        fun fromDecimal(raw: String): Rational {
            val cleaned = raw.trim()
            require(cleaned.isNotEmpty()) { "Empty numeric literal" }
            val bd = BigDecimal.parseString(cleaned)
            return fromBigDecimal(bd)
        }

        fun fromBigDecimal(bd: BigDecimal): Rational {
            val expanded = stripTrailingZerosPlain(bd.toStringExpanded())
            val dotIdx = expanded.indexOf('.')
            if (dotIdx < 0) {
                return of(BigInteger.parseString(expanded), BigInteger.ONE)
            }
            val sign = if (expanded.startsWith("-")) "-" else ""
            val intPart = expanded.substring(0, dotIdx).removePrefix("-")
            val fracPart = expanded.substring(dotIdx + 1)
            val unscaled = BigInteger.parseString("$sign$intPart$fracPart")
            val den = BigInteger.TEN.pow(fracPart.length)
            return of(unscaled, den)
        }

        fun formatDoublePlain(value: Double, places: Int): String {
            if (!value.isFinite()) return value.toString()
            val bd = BigDecimal.fromDouble(value)
                .roundToDigitPositionAfterDecimalPoint(places.toLong(), RoundingMode.ROUND_HALF_AWAY_FROM_ZERO)
            return stripTrailingZerosPlain(bd.toStringExpanded())
        }

        fun formatDoubleFixed(value: Double, places: Int): String {
            if (!value.isFinite()) return value.toString()
            val bd = BigDecimal.fromDouble(value)
                .roundToDigitPositionAfterDecimalPoint(places.toLong(), RoundingMode.ROUND_HALF_AWAY_FROM_ZERO)
            val raw = bd.toStringExpanded()
            if (places <= 0) return raw.substringBefore('.')
            val dotIdx = raw.indexOf('.')
            return if (dotIdx < 0) {
                "$raw.${"0".repeat(places)}"
            } else {
                val frac = raw.substring(dotIdx + 1)
                when {
                    frac.length < places -> raw + "0".repeat(places - frac.length)
                    frac.length > places -> raw.substring(0, dotIdx + 1 + places)
                    else -> raw
                }
            }
        }

        internal fun stripTrailingZerosPlain(raw: String): String {
            val trimmed = if ('.' in raw) raw.trimEnd('0').trimEnd('.') else raw
            return if (trimmed.isEmpty() || trimmed == "-0" || trimmed == "-0.0") "0" else trimmed
        }
    }
}
