package com.cal.solve.contracts

import kotlinx.serialization.Serializable

/**
 * Canonical Problem Intermediate Representation (IR).
 *
 * Every probabilistic input modality (stylus ink, camera photo, voice word problem)
 * MUST translate into this structured IR and pass through an editable user confirmation bar
 * before being handed to the deterministic `:core:math-engine` solver.
 *
 * The on-device LLM NEVER computes the final numeric/symbolic answer directly.
 */
@Serializable
data class ProblemIR(
    val source: InputSource,
    val problemType: ProblemKind,
    val normalizedExpression: String,
    val rawTranscriptOrText: String? = null,
    val targetVariable: String? = null,
    val givenQuantities: List<QuantitySpec> = emptyList(),
    val assumptions: List<String> = emptyList(),
    val confidence: Double? = null,
)

@Serializable
enum class ProblemKind {
    ARITHMETIC,
    PERCENTAGE,
    FINANCE_INTEREST,
    FINANCE_EMI,
    LINEAR_EQUATION,
    QUADRATIC_EQUATION,
    DERIVATIVE,
    INDEFINITE_INTEGRAL,
    DEFINITE_INTEGRAL,
    UNIT_CONVERSION,
    CURRENCY_CONVERSION,
    WORD_PROBLEM,
    UNKNOWN,
}

@Serializable
data class QuantitySpec(
    val label: String,
    val value: String,
    val unit: String? = null,
)
