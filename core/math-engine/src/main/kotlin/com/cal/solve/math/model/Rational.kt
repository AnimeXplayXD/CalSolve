package com.cal.solve.math.model

import kotlinx.serialization.Serializable
import java.math.BigDecimal
import java.math.BigInteger
import java.math.MathContext
import java.math.RoundingMode

/**
 * Exact arbitrary-precision rational number (`numerator / denominator`, always reduced, `denominator > 0`).
 *
 * Eliminates floating-point artifacts such as `0.1 + 0.2 = 0.30000000000000004`.
 */
@Serializable
@ConsistentCopyVisibility
data class Rational private constructor(
    private val numStr: String,
    private val denStr: String,
) : Comparable<Rational> {

    val numerator: BigInteger
        get() = BigInteger(numStr)

    val denominator: BigInteger
        get() = BigInteger(denStr)

    val isZero: Boolean
        get() = numerator == BigInteger.ZERO

    val isOne: Boolean
        get() = numerator == BigInteger.ONE && denominator == BigInteger.ONE

    val isNegativeOne: Boolean
        get() = numerator == BigInteger.ONE.negate() && denominator == BigInteger.ONE

    val isInteger: Boolean
        get() = denominator == BigInteger.ONE

    val isNegative: Boolean
        get() = numerator.signum() < 0

    val isPositive: Boolean
        get() = numerator.signum() > 0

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

    fun toBigDecimal(scale: Int = 12): BigDecimal {
        if (isInteger) return BigDecimal(numerator)
        val mc = MathContext(maxOf(scale + 8, 20), RoundingMode.HALF_UP)
        val raw = BigDecimal(numerator).divide(BigDecimal(denominator), mc)
        return raw.setScale(scale, RoundingMode.HALF_UP).stripTrailingZeros().let {
            if (it.compareTo(BigDecimal.ZERO) == 0) BigDecimal.ZERO else it
        }
    }

    fun toDouble(): Double =
        BigDecimal(numerator).divide(BigDecimal(denominator), MathContext.DECIMAL128).toDouble()

    fun isTerminatingDecimal(): Boolean {
        var d = denominator
        val two = BigInteger.valueOf(2)
        val five = BigInteger.valueOf(5)
        while (d.mod(two) == BigInteger.ZERO) d = d.divide(two)
        while (d.mod(five) == BigInteger.ZERO) d = d.divide(five)
        return d == BigInteger.ONE
    }

    fun toPlainString(preferExactFraction: Boolean = true, maxDecimalPlaces: Int = 6): String {
        if (isInteger) return numerator.toString()
        return if (preferExactFraction) {
            "$numerator/$denominator"
        } else {
            toBigDecimal(maxDecimalPlaces).toPlainString()
        }
    }

    fun toLatex(preferExactFraction: Boolean = true, maxDecimalPlaces: Int = 6): String {
        if (isInteger) return numerator.toString()
        if (!preferExactFraction) return toBigDecimal(maxDecimalPlaces).toPlainString()
        return if (isNegative) {
            "-\\frac{${numerator.abs()}}{$denominator}"
        } else {
            "\\frac{$numerator}{$denominator}"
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
            of(BigInteger.valueOf(num), BigInteger.valueOf(den))

        fun of(num: BigInteger, den: BigInteger = BigInteger.ONE): Rational {
            if (den == BigInteger.ZERO) throw ArithmeticException("Denominator cannot be zero")
            if (num == BigInteger.ZERO) return Rational("0", "1")
            val sign = if (den.signum() < 0) -1 else 1
            val n = if (sign < 0) num.negate() else num
            val d = if (sign < 0) den.negate() else den
            val g = n.abs().gcd(d)
            return Rational(n.divide(g).toString(), d.divide(g).toString())
        }

        fun fromDecimal(raw: String): Rational {
            val cleaned = raw.trim()
            val bd = BigDecimal(cleaned)
            return fromBigDecimal(bd)
        }

        fun fromBigDecimal(bd: BigDecimal): Rational {
            val normalized = bd.stripTrailingZeros()
            return if (normalized.scale() <= 0) {
                of(normalized.toBigIntegerExact(), BigInteger.ONE)
            } else {
                val scale = normalized.scale()
                of(normalized.unscaledValue(), BigInteger.TEN.pow(scale))
            }
        }
    }
}
