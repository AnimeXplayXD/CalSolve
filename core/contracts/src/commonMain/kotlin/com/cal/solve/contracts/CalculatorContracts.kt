package com.cal.solve.contracts

import kotlinx.serialization.Serializable

/**
 * Top-level modes exposed in CalSolve.
 *
 * General calculator modes ([SIMPLE], [SCIENTIFIC], [CONVERTER]) stay fast and uncluttered.
 * [MATH_NOTES] is the dedicated Apple Math Notes-style Q&A / free-form problem workspace
 * supporting stylus/finger ink, camera scans, and RAM-only voice word problems.
 */
@Serializable
enum class CalculatorMode {
    SIMPLE,
    SCIENTIFIC,
    CONVERTER,
    MATH_NOTES,
}

@Serializable
enum class AngleMode {
    DEG,
    RAD,
}

@Serializable
enum class InputSource {
    KEYPAD,
    HANDWRITING_INK,
    CAMERA_IMAGE,
    VOICE_WORD_PROBLEM,
    CONVERTER_FORM,
}

/**
 * User-controlled feature toggles persisted locally (DataStore in `:app`).
 *
 * Note the Apple Math Notes-inspired UX rule:
 * [stepByStepEnabled] defaults to `false` so only the answer is shown by default.
 * When toggled `true`, both the **currently displayed result** and **every subsequent result**
 * immediately display the full one-go step-by-step derivation (no extra taps required).
 */
@Serializable
data class TogglePreferences(
    val scientificEnabled: Boolean = false,
    val converterEnabled: Boolean = false,
    val mathNotesEnabled: Boolean = true,
    val stepByStepEnabled: Boolean = false,
    val angleMode: AngleMode = AngleMode.DEG,
    val preferExactFractions: Boolean = true,
    val decimalPlaces: Int = 6,
)
