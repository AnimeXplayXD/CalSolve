package com.cal.solve.math.model

import com.cal.solve.contracts.CalculatorMode
import com.cal.solve.contracts.InputSource
import com.cal.solve.contracts.ProblemKind
import com.cal.solve.contracts.TogglePreferences
import kotlinx.serialization.Serializable

@Serializable
enum class StepCategory {
    SETUP,
    REWRITE,
    RULE,
    ARITHMETIC,
    ALGEBRA,
    SUBSTITUTION,
    EVALUATE_BOUNDS,
    SIMPLIFY,
    VERIFY,
    NOTE,
}

/**
 * Single step in a full one-go derivation sheet.
 *
 * Designed to map cleanly to either offline bundled KaTeX (Milestone 2 Step Sheet)
 * or plain text / screen-reader accessibility descriptions.
 */
@Serializable
data class SolutionStep(
    val index: Int,
    val title: String,
    val expressionLatex: String,
    val expressionPlain: String,
    val explanation: String,
    val category: StepCategory = StepCategory.RULE,
    val subSteps: List<SolutionStep> = emptyList(),
)

@Serializable
enum class VerificationStatus {
    VERIFIED,
    APPROXIMATE_CHECK_PASSED,
    SKIPPED,
    MISMATCH,
}

@Serializable
data class VerificationResult(
    val status: VerificationStatus,
    val method: String,
    val detail: String,
)

/**
 * Complete deterministic result produced in a single pass.
 *
 * Note: [steps] are ALWAYS computed and retained inside [SolveResult] so toggling
 * [TogglePreferences.stepByStepEnabled] ON immediately reveals the current answer's
 * full guide without re-solving.
 */
@Serializable
data class SolveResult(
    val inputText: String,
    val canonicalLatex: String,
    val problemKind: ProblemKind,
    val modeUsed: CalculatorMode,
    val inputSource: InputSource,
    val finalAnswerPlain: String,
    val finalAnswerLatex: String,
    val decimalApprox: String? = null,
    val steps: List<SolutionStep>,
    val verification: VerificationResult = VerificationResult(
        status = VerificationStatus.SKIPPED,
        method = "none",
        detail = "No verification required.",
    ),
    val warnings: List<String> = emptyList(),
    val requiresScientificToggle: Boolean = false,
) {
    /**
     * Projects this result according to the user's Apple Math Notes-style Step-by-Step toggle.
     * - Default (`stepByStepEnabled = false`): shows just the answer (`visibleSteps = emptyList()`).
     * - Enabled (`stepByStepEnabled = true`): immediately reveals the entire derivation in one go.
     */
    fun projectForUi(preferences: TogglePreferences): ProjectedSolveView =
        ProjectedSolveView(
            headlineLatex = finalAnswerLatex,
            headlinePlain = finalAnswerPlain,
            decimalApprox = decimalApprox,
            showingSteps = preferences.stepByStepEnabled,
            visibleSteps = if (preferences.stepByStepEnabled) steps else emptyList(),
            hasStepsAvailable = steps.isNotEmpty(),
            verification = if (preferences.stepByStepEnabled) verification else null,
            warnings = warnings,
        )
}

@Serializable
data class ProjectedSolveView(
    val headlineLatex: String,
    val headlinePlain: String,
    val decimalApprox: String?,
    val showingSteps: Boolean,
    val visibleSteps: List<SolutionStep>,
    val hasStepsAvailable: Boolean,
    val verification: VerificationResult?,
    val warnings: List<String>,
)

class MathParseException(message: String) : IllegalArgumentException(message)

class FeatureDisabledException(
    val requiredToggle: String,
    message: String,
) : IllegalStateException(message)
