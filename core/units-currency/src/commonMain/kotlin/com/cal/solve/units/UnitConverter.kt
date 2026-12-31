package com.cal.solve.units

import com.ionspin.kotlin.bignum.decimal.BigDecimal
import com.ionspin.kotlin.bignum.decimal.DecimalMode
import com.ionspin.kotlin.bignum.decimal.RoundingMode

/**
 * Deterministic multiplatform physical unit converter with dimensional cancellation steps.
 */
object UnitConverter {

    internal val DM = DecimalMode(decimalPrecision = 24L, roundingMode = RoundingMode.ROUND_HALF_AWAY_FROM_ZERO)
    private val ZERO_C_IN_K = BigDecimal.parseString("273.15")
    private val NINE_FIFTHS = BigDecimal.parseString("9").divide(BigDecimal.parseString("5"), DM)
    private val FIVE_NINTHS = BigDecimal.parseString("5").divide(BigDecimal.parseString("9"), DM)
    private val THIRTY_TWO = BigDecimal.parseString("32")

    fun convert(
        value: String,
        fromCode: String,
        toCode: String,
        displayScale: Int = 6,
    ): ConversionResult = convert(BigDecimal.parseString(value.trim()), fromCode, toCode, displayScale)

    fun convert(
        value: BigDecimal,
        fromCode: String,
        toCode: String,
        displayScale: Int = 6,
    ): ConversionResult {
        val from = UnitRegistry.find(fromCode)
            ?: throw IllegalArgumentException("Unknown source unit: $fromCode")
        val to = UnitRegistry.find(toCode)
            ?: throw IllegalArgumentException("Unknown target unit: $toCode")
        require(from.category == to.category) {
            "Cannot convert incompatible units: ${from.displayName} (${from.category.displayName}) to ${to.displayName} (${to.category.displayName})."
        }

        if (from.category == UnitCategory.TEMPERATURE) {
            return convertTemperature(value, from, to, displayScale)
        }

        val fromFactor = BigDecimal.parseString(from.toBaseFactor)
        val toFactor = BigDecimal.parseString(to.toBaseFactor)
        val inBase = value.multiply(fromFactor, DM)
        val result = inBase.divide(toFactor, DM)
        val rounded = format(result, displayScale)
        val inputStr = format(value, maxOf(displayScale, 8))

        val steps = if (from.code == to.code) {
            listOf(
                ConversionStep(1, "Same unit", "$inputStr ${from.symbol} = $rounded ${to.symbol}", "No conversion factor needed."),
            )
        } else {
            val combinedFactor = fromFactor.divide(toFactor, DM)
            listOf(
                ConversionStep(
                    index = 1,
                    title = "Convert ${from.displayName} to SI base unit",
                    expressionPlain = "$inputStr ${from.symbol} × ${format(fromFactor, 12)} = ${format(inBase, 10)}",
                    explanation = "Multiply by the exact base conversion factor for ${from.symbol}.",
                ),
                ConversionStep(
                    index = 2,
                    title = "Convert SI base unit to ${to.displayName}",
                    expressionPlain = "${format(inBase, 10)} ÷ ${format(toFactor, 12)} = $rounded ${to.symbol}",
                    explanation = "Effective factor: 1 ${from.symbol} = ${format(combinedFactor, 10)} ${to.symbol}.",
                ),
            )
        }

        return ConversionResult(
            category = from.category,
            inputValue = inputStr,
            fromCode = from.code,
            toCode = to.code,
            formattedOutput = rounded,
            exactOutput = stripTrailingZerosPlain(result.toStringExpanded()),
            steps = steps,
        )
    }

    private fun convertTemperature(
        value: BigDecimal,
        from: UnitDef,
        to: UnitDef,
        scale: Int,
    ): ConversionResult {
        val inC = when (from.code) {
            "C" -> value
            "F" -> value.subtract(THIRTY_TWO, DM).multiply(FIVE_NINTHS, DM)
            "K" -> value.subtract(ZERO_C_IN_K, DM)
            else -> error("Unsupported temperature unit ${from.code}")
        }
        val out = when (to.code) {
            "C" -> inC
            "F" -> inC.multiply(NINE_FIFTHS, DM).add(THIRTY_TWO, DM)
            "K" -> inC.add(ZERO_C_IN_K, DM)
            else -> error("Unsupported temperature unit ${to.code}")
        }
        val inputStr = format(value, maxOf(scale, 6))
        val cStr = format(inC, scale)
        val outStr = format(out, scale)
        val steps = mutableListOf<ConversionStep>()
        var idx = 1
        if (from.code != "C") {
            val formula = if (from.code == "F") "(°F − 32) × 5/9" else "K − 273.15"
            steps += ConversionStep(idx++, "Convert ${from.symbol} to °C", "$formula = $cStr °C", "Convert to Celsius intermediate scale.")
        }
        if (to.code != "C") {
            val formula = if (to.code == "F") "(°C × 9/5) + 32" else "°C + 273.15"
            steps += ConversionStep(idx, "Convert °C to ${to.symbol}", "$formula = $outStr ${to.symbol}", "Apply affine offset to obtain ${to.displayName}.")
        }
        if (steps.isEmpty()) {
            steps += ConversionStep(1, "Same unit", "$inputStr °C = $outStr °C", "No conversion needed.")
        }
        return ConversionResult(
            category = UnitCategory.TEMPERATURE,
            inputValue = inputStr,
            fromCode = from.code,
            toCode = to.code,
            formattedOutput = outStr,
            exactOutput = stripTrailingZerosPlain(out.toStringExpanded()),
            steps = steps,
        )
    }

    internal fun format(bd: BigDecimal, scale: Int): String {
        val rounded = bd.roundToDigitPositionAfterDecimalPoint(scale.toLong(), RoundingMode.ROUND_HALF_AWAY_FROM_ZERO)
        return stripTrailingZerosPlain(rounded.toStringExpanded())
    }

    internal fun stripTrailingZerosPlain(raw: String): String {
        val trimmed = if ('.' in raw) raw.trimEnd('0').trimEnd('.') else raw
        return if (trimmed.isEmpty() || trimmed == "-0" || trimmed == "-0.0") "0" else trimmed
    }
}
