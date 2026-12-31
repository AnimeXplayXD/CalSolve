package com.cal.solve.math

import com.cal.solve.contracts.AngleMode
import com.cal.solve.contracts.CalculatorMode
import com.cal.solve.contracts.InputSource
import com.cal.solve.contracts.ProblemIR
import com.cal.solve.contracts.ProblemKind
import com.cal.solve.contracts.QuantitySpec
import com.cal.solve.contracts.TogglePreferences
import com.cal.solve.math.engine.CalSolveEngine
import com.cal.solve.math.engine.PercentageSolver
import com.cal.solve.math.model.FeatureDisabledException
import com.cal.solve.math.model.Rational
import com.cal.solve.math.model.VerificationStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CalSolveGoldenTest {

    private val engine = CalSolveEngine()
    private val scientificPrefs = TogglePreferences(scientificEnabled = true, angleMode = AngleMode.RAD)
    private val mathNotesPrefs = TogglePreferences(scientificEnabled = true, stepByStepEnabled = true, angleMode = AngleMode.RAD)

    @Test
    fun exactDecimalAndFractionArithmeticEliminatesFloatNoise() {
        val res = engine.solve("0.1 + 0.2", TogglePreferences())
        assertEquals("0.3", res.finalAnswerPlain)
        assertEquals(VerificationStatus.VERIFIED, res.verification.status)

        val frac = engine.solve("1/3 + 1/6", TogglePreferences())
        assertEquals("0.5", frac.finalAnswerPlain)

        val exactThird = engine.solve("1/3 + 2/3", TogglePreferences())
        assertEquals("1", exactThird.finalAnswerPlain)

        val pemdas = engine.solve("2 + 3 * (4 + 1)", TogglePreferences())
        assertEquals("17", pemdas.finalAnswerPlain)
        assertEquals(
            listOf("2 + 3 * (4 + 1)", "2 + 3 * 5", "2 + 15", "17"),
            pemdas.steps.map { it.expressionPlain },
        )

        val parenMul = engine.solve("5 * (5 + 5)", TogglePreferences())
        assertEquals("50", parenMul.finalAnswerPlain)
        assertEquals(
            listOf("5 * (5 + 5)", "5 * 10", "50"),
            parenMul.steps.map { it.expressionPlain },
        )

        val directAssign = engine.solve("x = 5 * (5 + 5)", scientificPrefs)
        assertEquals("x = 50", directAssign.finalAnswerPlain)
        assertEquals(
            listOf("x = 5 * (5 + 5)", "x = 5 * 10", "x = 50"),
            directAssign.steps.map { it.expressionPlain },
        )

        val revAssign = engine.solve("5 * (5 + 5) = y", scientificPrefs)
        assertEquals("y = 50", revAssign.finalAnswerPlain)
        assertEquals(
            listOf("y = 5 * (5 + 5)", "y = 5 * 10", "y = 50"),
            revAssign.steps.map { it.expressionPlain },
        )
    }

    @Test
    fun appleMathNotesStyleStepByStepToggleDefaultsOffAndRevealsImmediately() {
        val defaultPrefs = TogglePreferences() // stepByStepEnabled = false by default!
        assertFalse(defaultPrefs.stepByStepEnabled)

        val result = engine.solve("150 + 18%", defaultPrefs)
        assertEquals("177", result.finalAnswerPlain)

        // Default view: answer only (like Apple Math Notes).
        val hiddenView = result.projectForUi(defaultPrefs)
        assertFalse(hiddenView.showingSteps)
        assertTrue(hiddenView.visibleSteps.isEmpty())
        assertTrue(hiddenView.hasStepsAvailable)

        // User flips the dedicated Step-by-Step toggle ON -> current answer immediately expands!
        val expandedView = result.projectForUi(defaultPrefs.copy(stepByStepEnabled = true))
        assertTrue(expandedView.showingSteps)
        assertTrue(expandedView.visibleSteps.size >= 2)
    }

    @Test
    fun simpleModeBlocksCalculusWhenScientificToggleIsOff() {
        assertFailsWith<FeatureDisabledException> {
            engine.solve("int(x^2, x)", TogglePreferences(scientificEnabled = false), mode = CalculatorMode.SIMPLE)
        }
    }

    @Test
    fun mathNotesModeAllowsCalculusEvenWhenScientificToggleIsOff() {
        val res = engine.solve(
            "int(x^2, x)",
            TogglePreferences(scientificEnabled = false, stepByStepEnabled = true),
            mode = CalculatorMode.MATH_NOTES,
        )
        assertEquals(ProblemKind.INDEFINITE_INTEGRAL, res.problemKind)
        assertTrue(res.finalAnswerPlain.contains("+ C"))
        assertEquals(VerificationStatus.VERIFIED, res.verification.status)
    }

    @Test
    fun percentagesAndFinanceEmitFullSteps() {
        val pctOf = engine.solve("20% of 450", TogglePreferences())
        assertEquals("90", pctOf.finalAnswerPlain)

        val discount = engine.solve("500 - 20%", TogglePreferences())
        assertEquals("400", discount.finalAnswerPlain)

        val chg = PercentageSolver.solvePercentChange(Rational.of(200), Rational.of(250))
        assertEquals("25%", chg.finalAnswerPlain)

        val emiIr = ProblemIR(
            source = InputSource.VOICE_WORD_PROBLEM,
            problemType = ProblemKind.FINANCE_EMI,
            normalizedExpression = "EMI",
            rawTranscriptOrText = "Loan of 100000 at 10 percent for 12 months",
            givenQuantities = listOf(
                QuantitySpec("principal", "100000"),
                QuantitySpec("rate", "10"),
                QuantitySpec("months", "12"),
            ),
        )
        val emi = engine.solveFromIr(emiIr, mathNotesPrefs)
        assertEquals("8791.59/month", emi.finalAnswerPlain)
        assertTrue(emi.steps.size >= 3)

        val ci = PercentageSolver.solveCompoundInterest(
            principal = "1000",
            annualRatePercent = "10",
            years = "2",
            compoundsPerYear = 1,
        )
        assertTrue(ci.finalAnswerPlain.startsWith("1210.00"))
    }

    @Test
    fun linearAndQuadraticEquationsSolveAndVerifyRoots() {
        val lin = engine.solve("2x + 5 = 15", scientificPrefs)
        assertEquals("x = 5", lin.finalAnswerPlain)
        assertEquals(VerificationStatus.VERIFIED, lin.verification.status)

        val linParen = engine.solve("3(x - 2) = x + 4", scientificPrefs)
        assertEquals("x = 5", linParen.finalAnswerPlain)
        assertEquals(VerificationStatus.VERIFIED, linParen.verification.status)

        val quadExact = engine.solve("x^2 - 5x + 6 = 0", scientificPrefs)
        assertEquals("x = 2, 3", quadExact.finalAnswerPlain)
        assertEquals(VerificationStatus.VERIFIED, quadExact.verification.status)

        val quadComplex = engine.solve("x^2 + 1 = 0", scientificPrefs)
        assertTrue(quadComplex.finalAnswerPlain.contains("i"))
        assertTrue(quadComplex.warnings.isNotEmpty())
    }

    @Test
    fun derivativesUseRulesAndPassFiniteDifferenceVerification() {
        val poly = engine.solve("d/dx(3x^2 + 2x - 5)", mathNotesPrefs)
        assertEquals(ProblemKind.DERIVATIVE, poly.problemKind)
        assertEquals(VerificationStatus.VERIFIED, poly.verification.status)
        assertTrue(poly.steps.any { it.title.contains("Power rule") })

        val chain = engine.solve("d/dx(sin(2x + 1))", mathNotesPrefs)
        assertEquals(VerificationStatus.VERIFIED, chain.verification.status)
        assertTrue(chain.steps.any { it.title.contains("chain rule") })

        val product = engine.solve("d/dx(x * exp(x))", mathNotesPrefs)
        assertEquals(VerificationStatus.VERIFIED, product.verification.status)
        assertTrue(product.steps.any { it.title.contains("Product rule") })

        val quotient = engine.solve("d/dx((x + 1) / (x - 2))", mathNotesPrefs)
        assertEquals(VerificationStatus.VERIFIED, quotient.verification.status)
        assertTrue(quotient.steps.any { it.title.contains("Quotient rule") })
    }

    @Test
    fun indefiniteIntegralsEmitCompleteOneGoStepsAndVerifyBackByDifferentiation() {
        val poly = engine.solve("∫ 3x^2 + 2x - 5 dx", mathNotesPrefs)
        assertEquals(ProblemKind.INDEFINITE_INTEGRAL, poly.problemKind)
        assertTrue(poly.finalAnswerPlain.endsWith("+ C"))
        assertEquals(VerificationStatus.VERIFIED, poly.verification.status)
        assertTrue(poly.steps.size >= 6, "Expected full step trace, got ${poly.steps.size}")

        val usub = engine.solve("int((2x + 3)^4, x)", mathNotesPrefs)
        assertEquals(VerificationStatus.VERIFIED, usub.verification.status)
        assertTrue(usub.steps.any { it.title.contains("u-substitution") })

        val trig = engine.solve("int(sin(3x), x)", mathNotesPrefs)
        assertEquals(VerificationStatus.VERIFIED, trig.verification.status)
        assertTrue(trig.finalAnswerPlain.contains("cos"))

        val recip = engine.solve("int(1/x, x)", mathNotesPrefs)
        assertEquals(VerificationStatus.VERIFIED, recip.verification.status)
        assertTrue(recip.finalAnswerPlain.contains("ln"))

        val parts = engine.solve("int(x * e^x, x)", mathNotesPrefs)
        assertEquals(VerificationStatus.VERIFIED, parts.verification.status)
        assertTrue(parts.steps.any { it.title.contains("Integration by parts") })

        val lnInt = engine.solve("int(ln(x), x)", mathNotesPrefs)
        assertEquals(VerificationStatus.VERIFIED, lnInt.verification.status)
        assertTrue(lnInt.steps.any { it.title.contains("Integration by parts") })
    }

    @Test
    fun definiteIntegralsAndNonElementaryFallback() {
        val defPoly = engine.solve("int(x^2, x, 0, 2)", mathNotesPrefs)
        assertEquals(ProblemKind.DEFINITE_INTEGRAL, defPoly.problemKind)
        assertEquals("8/3", defPoly.finalAnswerPlain)
        assertEquals(VerificationStatus.VERIFIED, defPoly.verification.status)
        assertTrue(defPoly.steps.any { it.title.contains("Fundamental Theorem") })

        val defTrig = engine.solve("int(sin(x), x, 0, pi)", mathNotesPrefs)
        assertEquals("2", defTrig.finalAnswerPlain)
        assertEquals(VerificationStatus.VERIFIED, defTrig.verification.status)

        val nonElem = engine.solve("int(e^(x^2), x, 0, 1)", mathNotesPrefs)
        assertTrue(nonElem.warnings.isNotEmpty())
        assertTrue(nonElem.finalAnswerPlain.startsWith("≈ 1.4626"))
    }

    @Test
    fun trailingEqualsAndQuestionMarksSolveCleanly() {
        val eqTrailing = engine.solve("2 + 2 + 1 =", mathNotesPrefs)
        assertEquals("5", eqTrailing.finalAnswerPlain)
        assertEquals("2 + 2 + 1", eqTrailing.inputText)

        val eqQuestion = engine.solve("2 + 2 + 1 = ?", mathNotesPrefs)
        assertEquals("5", eqQuestion.finalAnswerPlain)

        val eqDoubleQ = engine.solve("2 + 2 = ??", mathNotesPrefs)
        assertEquals("4", eqDoubleQ.finalAnswerPlain)

        val eqBlank = engine.solve("150 + 18% = ___", mathNotesPrefs)
        assertEquals("177", eqBlank.finalAnswerPlain)

        val leadingQ = engine.solve("? = 200 × 50 + 145 × 50", mathNotesPrefs)
        assertEquals("17250", leadingQ.finalAnswerPlain)

        val derivTrailing = engine.solve("d/dx(x^2) = ?", mathNotesPrefs)
        assertEquals(ProblemKind.DERIVATIVE, derivTrailing.problemKind)
        assertEquals(VerificationStatus.VERIFIED, derivTrailing.verification.status)

        val xMultiply = engine.solve("200 x 50 + 145 x 50 =", mathNotesPrefs)
        assertEquals("17250", xMultiply.finalAnswerPlain)

        val commasAndCurrency = engine.solve("₹10,000 + $5,000", mathNotesPrefs)
        assertEquals("15000", commasAndCurrency.finalAnswerPlain)

        val indianCommas = engine.solve("1,00,000 + 25,000 = ?", mathNotesPrefs)
        assertEquals("125000", indianCommas.finalAnswerPlain)

        val latexFrac = engine.solve("\\frac{1}{2} + \\frac{1}{4} = ?", mathNotesPrefs)
        assertEquals("0.75", latexFrac.finalAnswerPlain)

        val missingRhs = assertFailsWith<com.cal.solve.math.model.MathParseException> {
            engine.solve("2x + 5 = ?", mathNotesPrefs)
        }
        assertTrue(missingRhs.message?.contains("right-hand side") == true)
    }

    @Test
    fun financeIrAcceptsFormattedCurrencyCommasAndYearTenures() {
        val emiFormatted = ProblemIR(
            source = InputSource.VOICE_WORD_PROBLEM,
            problemType = ProblemKind.FINANCE_EMI,
            normalizedExpression = "EMI",
            givenQuantities = listOf(
                QuantitySpec("principal", "₹1,00,000", "INR"),
                QuantitySpec("rate", "10%", "%"),
                QuantitySpec("months", "12 months", "months"),
            ),
        )
        assertEquals("8791.59/month", engine.solveFromIr(emiFormatted, mathNotesPrefs).finalAnswerPlain)

        val emiYears = ProblemIR(
            source = InputSource.VOICE_WORD_PROBLEM,
            problemType = ProblemKind.FINANCE_EMI,
            normalizedExpression = "EMI",
            givenQuantities = listOf(
                QuantitySpec("principal", "$100,000", "USD"),
                QuantitySpec("rate", "10", "%"),
                QuantitySpec("tenure", "1", "years"),
            ),
        )
        assertEquals("8791.59/month", engine.solveFromIr(emiYears, mathNotesPrefs).finalAnswerPlain)
    }
}
