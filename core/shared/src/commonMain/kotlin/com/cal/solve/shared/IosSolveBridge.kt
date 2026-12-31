package com.cal.solve.shared

import com.cal.solve.contracts.CalculatorMode
import com.cal.solve.contracts.InputSource
import com.cal.solve.contracts.ProblemIR
import com.cal.solve.contracts.ProblemKind
import com.cal.solve.contracts.QuantitySpec
import com.cal.solve.contracts.TogglePreferences
import com.cal.solve.math.engine.CalSolveEngine
import com.cal.solve.math.model.FeatureDisabledException
import com.cal.solve.math.model.SolveResult
import com.cal.solve.units.ConversionResult
import com.cal.solve.units.CurrencyRateTable
import com.cal.solve.units.CurrencyRepository
import com.cal.solve.units.UnitCategory
import com.cal.solve.units.UnitConverter
import com.cal.solve.units.UnitDef
import com.cal.solve.units.UnitRegistry

data class BridgeSolveOutcome(
    val result: SolveResult?,
    val errorMessage: String?,
    val requiresScientific: Boolean,
)

data class BridgeConversionOutcome(
    val result: ConversionResult?,
    val errorMessage: String?,
)

/**
 * Exception-safe Swift/iOS facade over `:core:contracts`, `:core:math-engine`, and `:core:units-currency`.
 *
 * Prevents Kotlin runtime exceptions from terminating the iOS host process (Kotlin/Native only
 * bridges `@Throws` exceptions to Swift `throws`, so returning typed outcome objects is cleanest).
 */
class CalSolveBridge {
    private val engine = CalSolveEngine()
    private val currencyRepo = CurrencyRepository()

    fun solveExpression(
        input: String,
        preferences: TogglePreferences,
        mode: CalculatorMode,
        inputSource: InputSource,
    ): BridgeSolveOutcome = try {
        BridgeSolveOutcome(
            result = engine.solve(input, preferences, mode, inputSource),
            errorMessage = null,
            requiresScientific = false,
        )
    } catch (e: FeatureDisabledException) {
        BridgeSolveOutcome(result = null, errorMessage = e.message ?: "Enable Scientific mode.", requiresScientific = true)
    } catch (e: Throwable) {
        BridgeSolveOutcome(result = null, errorMessage = e.message ?: "Unable to evaluate expression.", requiresScientific = false)
    }

    fun solveFromIr(
        source: InputSource,
        problemType: ProblemKind,
        normalizedExpression: String,
        rawTranscriptOrText: String?,
        targetVariable: String?,
        givenQuantities: List<QuantitySpec>,
        assumptions: List<String>,
        confidence: Double?,
        preferences: TogglePreferences,
    ): BridgeSolveOutcome = try {
        val ir = ProblemIR(
            source = source,
            problemType = problemType,
            normalizedExpression = normalizedExpression,
            rawTranscriptOrText = rawTranscriptOrText,
            targetVariable = targetVariable,
            givenQuantities = givenQuantities,
            assumptions = assumptions,
            confidence = confidence,
        )
        BridgeSolveOutcome(
            result = engine.solveFromIr(ir, preferences),
            errorMessage = null,
            requiresScientific = false,
        )
    } catch (e: Throwable) {
        BridgeSolveOutcome(result = null, errorMessage = e.message ?: "Unable to solve problem.", requiresScientific = false)
    }

    fun unitsFor(category: UnitCategory): List<UnitDef> =
        if (category == UnitCategory.CURRENCY) {
            currencyRepo.currentRates().rates.keys.sorted().map { code ->
                UnitDef(code, code, code, UnitCategory.CURRENCY, "1")
            }
        } else {
            UnitRegistry.physicalUnits.filter { it.category == category }
        }

    fun convertUnit(
        value: String,
        fromCode: String,
        toCode: String,
        displayScale: Int,
    ): BridgeConversionOutcome = try {
        BridgeConversionOutcome(UnitConverter.convert(value, fromCode, toCode, displayScale), null)
    } catch (e: Throwable) {
        BridgeConversionOutcome(null, e.message ?: "Invalid conversion input.")
    }

    fun convertCurrency(
        amount: String,
        fromCurrency: String,
        toCurrency: String,
        displayScale: Int,
    ): BridgeConversionOutcome = try {
        BridgeConversionOutcome(currencyRepo.convert(amount, fromCurrency, toCurrency, displayScale), null)
    } catch (e: Throwable) {
        BridgeConversionOutcome(null, e.message ?: "Invalid currency conversion.")
    }

    fun currentCurrencyTable(): CurrencyRateTable = currencyRepo.currentRates()

    suspend fun refreshCurrencyRates(): CurrencyRateTable? = currencyRepo.refresh().getOrNull()

    companion object {
        const val GEMMA_4_E2B_REPO = "litert-community/gemma-4-E2B-it-litert-lm"
        const val GEMMA_4_E2B_REVISION = "c6a1202a829ddd234650c1adaebfa7215c935c8b"
        const val GEMMA_4_E2B_FILE = "gemma-4-E2B-it.litertlm"
        const val GEMMA_4_E2B_SIZE_BYTES = 2_481_831_936L
        const val GEMMA_4_E2B_SHA256 = "3bbd6af6e175fec302cf1a0ebbbf13a0dd15a446215e20abec980042d9f27415"
        const val GEMMA_4_E2B_URL =
            "https://huggingface.co/$GEMMA_4_E2B_REPO/resolve/$GEMMA_4_E2B_REVISION/$GEMMA_4_E2B_FILE"
    }
}
