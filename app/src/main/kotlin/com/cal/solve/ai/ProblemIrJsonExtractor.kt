package com.cal.solve.ai

import com.cal.solve.contracts.InputSource
import com.cal.solve.contracts.ProblemIR
import com.cal.solve.contracts.ProblemKind
import com.cal.solve.contracts.QuantitySpec
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Pure-Kotlin prompt builder and lenient JSON extractor translating Gemma 4 E2B output
 * strictly into [ProblemIR]. Never trusts or asks the LLM to compute final math answers.
 */
object ProblemIrJsonExtractor {

    const val SYSTEM_INSTRUCTION: String = """
You are a strict math problem parser for CalSolve.
Your ONLY job is to read the user's image, handwriting, spoken audio, or text and convert it into a single JSON object matching this schema.
NEVER solve the problem or output the final numeric answer.

Schema:
{
  "problemType": one of ["ARITHMETIC","PERCENTAGE","FINANCE_INTEREST","FINANCE_EMI","LINEAR_EQUATION","QUADRATIC_EQUATION","DERIVATIVE","INDEFINITE_INTEGRAL","DEFINITE_INTEGRAL","UNIT_CONVERSION","CURRENCY_CONVERSION","WORD_PROBLEM","UNKNOWN"],
  "normalizedExpression": string using CalSolve syntax,
  "rawTranscriptOrText": exact transcribed text or problem wording,
  "targetVariable": string or null,
  "givenQuantities": [{"label": string, "value": string, "unit": string or null}],
  "assumptions": [string]
}

Normalized syntax rules:
- Arithmetic / percent: "0.1 + 0.2", "20% of 450", "150 + 18%", "500 - 20%"
- Equations: "2x + 5 = 15", "x^2 - 5x + 6 = 0"
- Derivatives: "d/dx(x^3 + 2x)"
- Indefinite integrals: "int(x^2 + 3x, x)"
- Definite integrals: "int(x^2, x, 0, 2)"
- EMI loans: problemType="FINANCE_EMI", normalizedExpression="EMI", givenQuantities with labels "principal", "rate" (annual %), "months"
- Compound interest: problemType="FINANCE_INTEREST", normalizedExpression="compound_interest", givenQuantities with labels "principal", "rate" (annual %), "years", optional "compounds" (default 12)

Output ONLY raw JSON. No markdown fences, no commentary.
"""

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    @Serializable
    private data class RawIrDto(
        val problemType: String = "UNKNOWN",
        val normalizedExpression: String = "",
        val rawTranscriptOrText: String? = null,
        val targetVariable: String? = null,
        val givenQuantities: List<QuantitySpec> = emptyList(),
        val assumptions: List<String> = emptyList(),
    )

    fun extract(rawModelOutput: String, source: InputSource): ProblemIR {
        val cleaned = stripChannelAndFences(rawModelOutput)
        val jsonSlice = extractJsonObject(cleaned)
        if (jsonSlice != null) {
            val parsed = runCatching { json.decodeFromString<RawIrDto>(jsonSlice) }.getOrNull()
            if (parsed != null && parsed.normalizedExpression.isNotBlank()) {
                val kind = runCatching { ProblemKind.valueOf(parsed.problemType.trim().uppercase()) }
                    .getOrDefault(ProblemKind.UNKNOWN)
                return ProblemIR(
                    source = source,
                    problemType = kind,
                    normalizedExpression = parsed.normalizedExpression.trim(),
                    rawTranscriptOrText = parsed.rawTranscriptOrText?.trim(),
                    targetVariable = parsed.targetVariable?.trim()?.takeIf { it.isNotEmpty() },
                    givenQuantities = parsed.givenQuantities,
                    assumptions = parsed.assumptions,
                )
            }
        }
        // Safe fallback: let user review/fix raw output in ProblemConfirmationSheet.
        val fallback = cleaned.lineSequence()
            .map { it.trim() }
            .firstOrNull { it.isNotEmpty() }
            .orEmpty()
        return ProblemIR(
            source = source,
            problemType = ProblemKind.UNKNOWN,
            normalizedExpression = fallback,
            rawTranscriptOrText = cleaned.ifBlank { null },
            assumptions = listOf("Model returned non-JSON text; please verify expression before solving."),
        )
    }

    internal fun stripChannelAndFences(raw: String): String {
        var text = raw.trim()
        // Strip Gemma 4 thinking channel markers if any leaked before final answer.
        val channelClose = text.lastIndexOf("<channel|>")
        if (channelClose >= 0) {
            text = text.substring(channelClose + "<channel|>".length).trim()
        }
        text = text.replace(Regex("""^```(?:json)?\s*""", RegexOption.IGNORE_CASE), "")
        text = text.replace(Regex("""\s*```$"""), "")
        return text.trim()
    }

    private fun extractJsonObject(text: String): String? {
        val start = text.indexOf('{')
        val end = text.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        return text.substring(start, end + 1)
    }
}
