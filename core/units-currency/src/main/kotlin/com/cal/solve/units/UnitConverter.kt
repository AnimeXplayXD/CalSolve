package com.cal.solve.units

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

/**
 * Deterministic physical unit converter with dimensional cancellation steps.
 */
object UnitConverter {

    private val MC = MathContext(18, RoundingMode.HALF_UP)
    private val ZERO_C_IN_K = BigDecimal("273.15")
    private val NINE_FIFTHS = BigDecimal("9").divide(BigDecimal("5"), MC)
    private val FIVE_NINTHS = BigDecimal("5").divide(BigDecimal("9"), MC)
    private val THIRTY_TWO = BigDecimal("32")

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

        val fromFactor = BigDecimal(from.toBaseFactor)
        val toFactor = BigDecimal(to.toBaseFactor)
        val inBase = value.multiply(fromFactor, MC)
        val result = inBase.divide(toFactor, MC)
        val rounded = format(result, displayScale)
        val inputStr = format(value, maxOf(displayScale, 8))

        val steps = if (from.code == to.code) {
            listOf(
                ConversionStep(1, "Same unit", "$inputStr ${from.symbol} = $rounded ${to.symbol}", "No conversion factor needed."),
            )
        } else {
            val combinedFactor = fromFactor.divide(toFactor, MC)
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
            exactOutput = result.stripTrailingZeros().toPlainString(),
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
            "F" -> value.subtract(THIRTY_TWO, MC).multiply(FIVE_NINTHS, MC)
            "K" -> value.subtract(ZERO_C_IN_K, MC)
            else -> error("Unsupported temperature unit ${from.code}")
        }
        val out = when (to.code) {
            "C" -> inC
            "F" -> inC.multiply(NINE_FIFTHS, MC).add(THIRTY_TWO, MC)
            "K" -> inC.add(ZERO_C_IN_K, MC)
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
            exactOutput = out.stripTrailingZeros().toPlainString(),
            steps = steps,
        )
    }

    internal fun format(bd: BigDecimal, scale: Int): String {
        val normalized = bd.setScale(scale, RoundingMode.HALF_UP).stripTrailingZeros()
        return if (normalized.compareTo(BigDecimal.ZERO) == 0) "0" else normalized.toPlainString()
    }
}
