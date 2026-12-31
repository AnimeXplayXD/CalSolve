package com.cal.solve.ai

import com.cal.solve.contracts.InputSource
import com.cal.solve.contracts.ProblemKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProblemIrJsonExtractorTest {

    @Test
    fun extractsCleanJsonAndStripsChannelAndMarkdownFences() {
        val raw = """
            <|channel>thought
            thinking about integral...
            <channel|>
            ```json
            {
              "problemType": "INDEFINITE_INTEGRAL",
              "normalizedExpression": "int(x^2 + 3x, x)",
              "rawTranscriptOrText": "integrate x squared plus 3x",
              "targetVariable": "x",
              "givenQuantities": [],
              "assumptions": ["Indefinite integral wrt x"]
            }
            ```
        """.trimIndent()

        val ir = ProblemIrJsonExtractor.extract(raw, InputSource.VOICE_WORD_PROBLEM)
        assertEquals(ProblemKind.INDEFINITE_INTEGRAL, ir.problemType)
        assertEquals("int(x^2 + 3x, x)", ir.normalizedExpression)
        assertEquals("x", ir.targetVariable)
        assertEquals(InputSource.VOICE_WORD_PROBLEM, ir.source)
    }

    @Test
    fun extractsStructuredFinanceEmiQuantities() {
        val raw = """
            {
              "problemType": "FINANCE_EMI",
              "normalizedExpression": "EMI",
              "rawTranscriptOrText": "Loan of 100000 at 10 percent for 12 months",
              "givenQuantities": [
                {"label": "principal", "value": "100000", "unit": "INR"},
                {"label": "rate", "value": "10", "unit": "%"},
                {"label": "months", "value": "12", "unit": "months"}
              ]
            }
        """.trimIndent()

        val ir = ProblemIrJsonExtractor.extract(raw, InputSource.VOICE_WORD_PROBLEM)
        assertEquals(ProblemKind.FINANCE_EMI, ir.problemType)
        assertEquals(3, ir.givenQuantities.size)
        assertEquals("INR", ir.givenQuantities.first().unit)
    }

    @Test
    fun fallsBackGracefullyWhenModelOutputsPlainText() {
        val ir = ProblemIrJsonExtractor.extract("2x + 5 = 15", InputSource.CAMERA_IMAGE)
        assertEquals(ProblemKind.UNKNOWN, ir.problemType)
        assertEquals("2x + 5 = 15", ir.normalizedExpression)
        assertTrue(ir.assumptions.isNotEmpty())
    }

    @Test
    fun sanitizesTrailingEqualsQuestionMarksAndMultiplication() {
        val raw = """
            {
              "problemType": "ARITHMETIC",
              "normalizedExpression": "2 + 2 + 1 = ?",
              "rawTranscriptOrText": "2 + 2 + 1 ="
            }
        """.trimIndent()
        val ir = ProblemIrJsonExtractor.extract(raw, InputSource.HANDWRITING_INK)
        assertEquals("2 + 2 + 1", ir.normalizedExpression)
        assertEquals("2 + 2 + 1 =", ir.rawTranscriptOrText)

        val rawMul = """
            {
              "problemType": "ARITHMETIC",
              "normalizedExpression": "200 x 50 =",
              "rawTranscriptOrText": "two hundred times fifty"
            }
        """.trimIndent()
        val irMul = ProblemIrJsonExtractor.extract(rawMul, InputSource.VOICE_WORD_PROBLEM)
        assertEquals("200 * 50", irMul.normalizedExpression)
        assertEquals("two hundred times fifty", irMul.rawTranscriptOrText)
    }
}
