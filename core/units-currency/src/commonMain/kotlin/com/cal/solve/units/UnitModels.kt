package com.cal.solve.units

import kotlinx.serialization.Serializable

@Serializable
enum class UnitCategory(val displayName: String) {
    LENGTH("Length / Space"),
    AREA("Area"),
    VOLUME("Volume"),
    TIME("Time"),
    MASS("Mass / Weight"),
    SPEED("Speed"),
    TEMPERATURE("Temperature"),
    DATA("Digital Storage"),
    CURRENCY("Currency"),
}

@Serializable
data class UnitDef(
    val code: String,
    val symbol: String,
    val displayName: String,
    val category: UnitCategory,
    /** Exact factor to convert 1 unit -> SI base unit (ignored for TEMPERATURE affine formulas). */
    val toBaseFactor: String,
)

@Serializable
data class ConversionStep(
    val index: Int,
    val title: String,
    val expressionPlain: String,
    val explanation: String,
)

@Serializable
data class ConversionResult(
    val category: UnitCategory,
    val inputValue: String,
    val fromCode: String,
    val toCode: String,
    val formattedOutput: String,
    val exactOutput: String,
    val steps: List<ConversionStep>,
    val rateAsOfDate: String? = null,
    val rateSource: String? = null,
)
