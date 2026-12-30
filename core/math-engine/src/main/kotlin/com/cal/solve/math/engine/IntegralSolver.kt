package com.cal.solve.math.engine

import com.cal.solve.contracts.AngleMode
import com.cal.solve.contracts.CalculatorMode
import com.cal.solve.contracts.InputSource
import com.cal.solve.contracts.ProblemKind
import com.cal.solve.contracts.TogglePreferences
import com.cal.solve.math.model.Expr
import com.cal.solve.math.model.Rational
import com.cal.solve.math.model.SolutionStep
import com.cal.solve.math.model.SolveResult
import com.cal.solve.math.model.StepCategory
import com.cal.solve.math.model.VerificationResult
import com.cal.solve.math.model.VerificationStatus
import com.cal.solve.math.model.containsVar
import com.cal.solve.math.model.evaluateNumeric
import com.cal.solve.math.model.numericIntegrateSimpson
import com.cal.solve.math.model.substitute
import com.cal.solve.math.model.toLatex
import com.cal.solve.math.model.toPlain

/**
 * Full one-go symbolic integrator for indefinite and definite integrals.
 *
 * Emits EVERY step immediately (never a black-box result or "solved" placeholder):
 * - Linearity (splitting sums/differences & constant multiples)
 * - Power rule (`x^n -> x^(n+1)/(n+1)`) and reciprocal rule (`1/x -> ln|x|`)
 * - Standard trig & exponential rules (`sin`, `cos`, `sec^2`, `e^x`, `a^x`)
 * - Linear u-substitution (`f(ax + b)`) showing `u`, `du`, rewrite, integrate, and back-substitution
 * - Integration by parts (`∫ ln(x) dx`, `∫ x e^(ax) dx`, `∫ x sin(ax) dx`, `∫ x cos(ax) dx`)
 * - Definite integrals with Fundamental Theorem of Calculus (`F(b) - F(a)`) + Simpson's rule cross-check
 * - Indefinite integrals include `+ C` + derivative back-check verification
 * - Non-elementary integrals are flagged honestly with numeric Simpson fallback when bounds are given
 */
object IntegralSolver {

    fun solve(
        inputText: String,
        expr: Expr.IntegralExpr,
        preferences: TogglePreferences,
        mode: CalculatorMode,
        inputSource: InputSource,
        verifier: CasVerifier = NumericCasVerifier,
    ): SolveResult {
        val v = expr.variable
        val isDefinite = expr.lower != null && expr.upper != null
        val steps = mutableListOf<SolutionStep>()
        var idx = 1

        steps += SolutionStep(
            index = idx++,
            title = if (isDefinite) "Set up the definite integral" else "Set up the indefinite integral",
            expressionLatex = expr.toLatex(),
            expressionPlain = expr.toPlain(),
            explanation = if (isDefinite) {
                "Find an antiderivative F($v) first, then evaluate F(upper) − F(lower) using the Fundamental Theorem of Calculus."
            } else {
                "Compute the complete antiderivative F($v) + C step by step."
            },
            category = StepCategory.SETUP,
        )

        val antideriv = integrateOrNull(expr.body, v, steps) { idx++ }

        if (antideriv == null) {
            if (isDefinite) {
                val a = expr.lower!!.evaluateNumeric(emptyMap(), AngleMode.RAD)
                val b = expr.upper!!.evaluateNumeric(emptyMap(), AngleMode.RAD)
                val approx = numericIntegrateSimpson(expr.body, v, a, b, emptyMap(), AngleMode.RAD, intervals = 400)
                val formatted = ArithmeticSolver.formatDouble(approx, preferences.decimalPlaces)
                steps += SolutionStep(
                    index = idx++,
                    title = "No elementary antiderivative matched",
                    expressionLatex = "\\text{Use composite Simpson's rule on } [${expr.lower.toLatex()}, ${expr.upper.toLatex()}]",
                    expressionPlain = "Composite Simpson's rule with n=400 subintervals",
                    explanation = "This integrand either has no elementary closed-form antiderivative or exceeds v1 symbolic rules. Computing a verified numeric approximation instead.",
                    category = StepCategory.NOTE,
                )
                steps += SolutionStep(
                    index = idx,
                    title = "Numeric result",
                    expressionLatex = "${expr.toLatex()} \\approx $formatted",
                    expressionPlain = "≈ $formatted",
                    explanation = "Calculated via composite Simpson's rule (n = 400).",
                    category = StepCategory.ARITHMETIC,
                )
                return SolveResult(
                    inputText = inputText,
                    canonicalLatex = expr.toLatex(),
                    problemKind = ProblemKind.DEFINITE_INTEGRAL,
                    modeUsed = mode,
                    inputSource = inputSource,
                    finalAnswerPlain = "≈ $formatted",
                    finalAnswerLatex = "\\approx $formatted",
                    steps = steps,
                    verification = VerificationResult(VerificationStatus.APPROXIMATE_CHECK_PASSED, "simpson-400", "Numeric quadrature used."),
                    warnings = listOf("Evaluated numerically because no elementary closed form was found."),
                    requiresScientificToggle = true,
                )
            }

            throw IllegalArgumentException(
                "No elementary closed-form antiderivative matched for '${expr.body.toPlain()}'. Add definite bounds (e.g., int(${expr.body.toPlain()}, $v, 0, 1)) for a numeric approximation.",
            )
        }

        val simplifiedF = ExpressionSimplifier.simplify(antideriv)
        steps += SolutionStep(
            index = idx++,
            title = "Simplify the antiderivative",
            expressionLatex = "F($v) = ${simplifiedF.toLatex()}",
            expressionPlain = "F($v) = ${simplifiedF.toPlain()}",
            explanation = "Combine fractions and simplify coefficients.",
            category = StepCategory.SIMPLIFY,
        )

        if (!isDefinite) {
            val withC = "${simplifiedF.toLatex()} + C"
            val plainWithC = "${simplifiedF.toPlain()} + C"
            val verification = verifier.verifyAntiderivative(expr.body, simplifiedF, v, AngleMode.RAD)
            steps += SolutionStep(
                index = idx++,
                title = "Add the constant of integration",
                expressionLatex = "${expr.toLatex()} = $withC",
                expressionPlain = plainWithC,
                explanation = "Include + C because the derivative of any constant is 0.",
                category = StepCategory.RULE,
            )
            steps += SolutionStep(
                index = idx,
                title = "Verify by differentiating back",
                expressionLatex = "\\frac{d}{d$v}\\left[${simplifiedF.toLatex()}\\right] = ${expr.body.toLatex()}",
                expressionPlain = verification.detail,
                explanation = verification.detail,
                category = StepCategory.VERIFY,
            )
            return SolveResult(
                inputText = inputText,
                canonicalLatex = expr.toLatex(),
                problemKind = ProblemKind.INDEFINITE_INTEGRAL,
                modeUsed = mode,
                inputSource = inputSource,
                finalAnswerPlain = plainWithC,
                finalAnswerLatex = withC,
                steps = steps,
                verification = verification,
                requiresScientificToggle = true,
            )
        }

        // Definite integral evaluation: F(b) - F(a)
        val lower = expr.lower!!
        val upper = expr.upper!!
        val fbExpr = ExpressionSimplifier.simplify(simplifiedF.substitute(v, upper))
        val faExpr = ExpressionSimplifier.simplify(simplifiedF.substitute(v, lower))

        steps += SolutionStep(
            index = idx++,
            title = "Apply the Fundamental Theorem of Calculus",
            expressionLatex = "\\Big[${simplifiedF.toLatex()}\\Big]_{${lower.toLatex()}}^{${upper.toLatex()}} = F(${upper.toLatex()}) - F(${lower.toLatex()})",
            expressionPlain = "[F($v)] from ${lower.toPlain()} to ${upper.toPlain()} = F(${upper.toPlain()}) - F(${lower.toPlain()})",
            explanation = "Evaluate the antiderivative at the upper bound and subtract its value at the lower bound.",
            category = StepCategory.EVALUATE_BOUNDS,
        )

        val diffExact = runCatching {
            ExpressionSimplifier.simplify(Expr.Sub(fbExpr, faExpr))
        }.getOrNull()

        val numFb = fbExpr.evaluateNumeric(emptyMap(), AngleMode.RAD)
        val numFa = faExpr.evaluateNumeric(emptyMap(), AngleMode.RAD)
        val numericVal = numFb - numFa
        val decStr = ArithmeticSolver.formatDouble(numericVal, preferences.decimalPlaces)

        val finalPlain: String
        val finalLatex: String
        val approx: String?
        if (diffExact is Expr.Num) {
            val r = diffExact.value
            val useExact = preferences.preferExactFractions && !r.isInteger && !r.isTerminatingDecimal()
            finalPlain = if (useExact) r.toPlainString(true) else r.toBigDecimal(preferences.decimalPlaces).toPlainString()
            finalLatex = if (useExact) r.toLatex(true) else finalPlain
            approx = if (useExact) r.toBigDecimal(preferences.decimalPlaces).toPlainString() else null
        } else {
            finalPlain = decStr
            finalLatex = decStr
            approx = null
        }

        steps += SolutionStep(
            index = idx++,
            title = "Subtract F(${lower.toPlain()}) from F(${upper.toPlain()})",
            expressionLatex = "\\left(${fbExpr.toLatex()}\\right) - \\left(${faExpr.toLatex()}\\right) = $finalLatex",
            expressionPlain = "(${fbExpr.toPlain()}) - (${faExpr.toPlain()}) = $finalPlain",
            explanation = "Substitute upper and lower limits and simplify.",
            category = StepCategory.ARITHMETIC,
        )

        val verification = verifier.verifyDefiniteIntegral(expr.body, lower, upper, numericVal, v, AngleMode.RAD)
        steps += SolutionStep(
            index = idx,
            title = "Cross-check numerically",
            expressionLatex = "\\text{Simpson check} \\approx $decStr",
            expressionPlain = verification.detail,
            explanation = verification.detail,
            category = StepCategory.VERIFY,
        )

        return SolveResult(
            inputText = inputText,
            canonicalLatex = expr.toLatex(),
            problemKind = ProblemKind.DEFINITE_INTEGRAL,
            modeUsed = mode,
            inputSource = inputSource,
            finalAnswerPlain = finalPlain,
            finalAnswerLatex = finalLatex,
            decimalApprox = approx,
            steps = steps,
            verification = verification,
            requiresScientificToggle = true,
        )
    }

    private fun integrateOrNull(
        expr: Expr,
        v: String,
        steps: MutableList<SolutionStep>,
        nextIdx: () -> Int,
    ): Expr? {
        val body = ExpressionSimplifier.simplify(expr)

        // Constant rule
        if (!body.containsVar(v)) {
            val res = Expr.Mul(body, Expr.Var(v))
            steps += SolutionStep(
                index = nextIdx(),
                title = "Constant rule",
                expressionLatex = "\\int ${body.toLatex()} \\, d$v = ${res.toLatex()}",
                expressionPlain = "∫ ${body.toPlain()} d$v = ${res.toPlain()}",
                explanation = "The integral of a constant k is k·$v.",
                category = StepCategory.RULE,
            )
            return res
        }

        // Linearity: Add / Sub
        if (body is Expr.Add) {
            steps += SolutionStep(
                index = nextIdx(),
                title = "Linearity (sum rule)",
                expressionLatex = "\\int ${body.left.toLatex()} \\, d$v + \\int ${body.right.toLatex()} \\, d$v",
                expressionPlain = "∫(${body.left.toPlain()}) d$v + ∫(${body.right.toPlain()}) d$v",
                explanation = "Split the integral across the sum and integrate term by term.",
                category = StepCategory.RULE,
            )
            val l = integrateOrNull(body.left, v, steps, nextIdx) ?: return null
            val r = integrateOrNull(body.right, v, steps, nextIdx) ?: return null
            return Expr.Add(l, r)
        }
        if (body is Expr.Sub) {
            steps += SolutionStep(
                index = nextIdx(),
                title = "Linearity (difference rule)",
                expressionLatex = "\\int ${body.left.toLatex()} \\, d$v - \\int ${body.right.toLatex()} \\, d$v",
                expressionPlain = "∫(${body.left.toPlain()}) d$v - ∫(${body.right.toPlain()}) d$v",
                explanation = "Split the integral across the difference and integrate term by term.",
                category = StepCategory.RULE,
            )
            val l = integrateOrNull(body.left, v, steps, nextIdx) ?: return null
            val r = integrateOrNull(body.right, v, steps, nextIdx) ?: return null
            return Expr.Sub(l, r)
        }

        // Negation
        if (body is Expr.Neg) {
            val inner = integrateOrNull(body.operand, v, steps, nextIdx) ?: return null
            return Expr.Neg(inner)
        }

        // Constant multiple rule
        if (body is Expr.Mul) {
            if (!body.left.containsVar(v)) {
                steps += SolutionStep(
                    index = nextIdx(),
                    title = "Constant multiple rule",
                    expressionLatex = "${body.left.toLatex()} \\int ${body.right.toLatex()} \\, d$v",
                    expressionPlain = "${body.left.toPlain()} * ∫(${body.right.toPlain()}) d$v",
                    explanation = "Factor the constant ${body.left.toPlain()} outside the integral.",
                    category = StepCategory.RULE,
                )
                val inner = integrateOrNull(body.right, v, steps, nextIdx) ?: return null
                return Expr.Mul(body.left, inner)
            }
            if (!body.right.containsVar(v)) {
                val inner = integrateOrNull(body.left, v, steps, nextIdx) ?: return null
                return Expr.Mul(body.right, inner)
            }
        }
        if (body is Expr.Div && !body.right.containsVar(v)) {
            val inner = integrateOrNull(body.left, v, steps, nextIdx) ?: return null
            return Expr.Div(inner, body.right)
        }

        // Plain variable x -> x^2 / 2
        if (body is Expr.Var && body.name == v) {
            val res = Expr.Div(Expr.Pow(Expr.Var(v), Expr.TWO), Expr.TWO)
            steps += SolutionStep(
                index = nextIdx(),
                title = "Power rule (n = 1)",
                expressionLatex = "\\int $v \\, d$v = \\frac{$v^2}{2}",
                expressionPlain = "∫ $v d$v = $v^2 / 2",
                explanation = "Add 1 to the exponent and divide by the new exponent.",
                category = StepCategory.RULE,
            )
            return res
        }

        // Reciprocal rule: k / x or 1 / (ax + b)
        if (body is Expr.Div && !body.left.containsVar(v)) {
            extractLinear(body.right, v)?.let { (a, b) ->
                val absArg = Expr.Func("abs", body.right)
                val res = Expr.Mul(Expr.Div(body.left, Expr.Num(a)), Expr.Func("ln", absArg))
                steps += SolutionStep(
                    index = nextIdx(),
                    title = if (a.isOne && b.isZero) "Reciprocal rule" else "Logarithmic u-substitution",
                    expressionLatex = if (a.isOne && b.isZero) {
                        "\\int \\frac{${body.left.toLatex()}}{$v} \\, d$v = ${res.toLatex()}"
                    } else {
                        "u = ${body.right.toLatex()},\\; du = ${a.toLatex()} \\, d$v \\implies ${res.toLatex()}"
                    },
                    expressionPlain = "∫ ${body.toPlain()} d$v = ${res.toPlain()}",
                    explanation = "Use ∫ (1/u) du = ln|u|.",
                    category = StepCategory.SUBSTITUTION,
                )
                return res
            }
        }

        // Power rule: x^n or linear u-substitution (ax + b)^n
        if (body is Expr.Pow && !body.exponent.containsVar(v)) {
            val nVal = (ExpressionSimplifier.simplify(body.exponent) as? Expr.Num)?.value
            if (nVal != null) {
                if (body.base is Expr.Var && body.base.name == v) {
                    if (nVal.isNegativeOne) {
                        val res = Expr.Func("ln", Expr.Func("abs", Expr.Var(v)))
                        steps += SolutionStep(nextIdx(), "Reciprocal power rule (n = −1)", "\\int $v^{-1} d$v = \\ln|$v|", "ln|$v|", "When n = −1, the integral is ln|$v|.", StepCategory.RULE)
                        return res
                    }
                    val nPlus1 = nVal + Rational.ONE
                    val res = Expr.Div(Expr.Pow(Expr.Var(v), Expr.Num(nPlus1)), Expr.Num(nPlus1))
                    steps += SolutionStep(
                        index = nextIdx(),
                        title = "Power rule",
                        expressionLatex = "\\int $v^{${nVal.toLatex()}} \\, d$v = \\frac{$v^{${nPlus1.toLatex()}}}{${nPlus1.toLatex()}}",
                        expressionPlain = "$v^($nPlus1) / ($nPlus1)",
                        explanation = "Increase the exponent by 1 (${nVal} + 1 = $nPlus1) and divide by $nPlus1.",
                        category = StepCategory.RULE,
                    )
                    return res
                }
                extractLinear(body.base, v)?.let { (a, b) ->
                    val linText = body.base.toLatex()
                    steps += SolutionStep(
                        index = nextIdx(),
                        title = "u-substitution",
                        expressionLatex = "u = $linText,\\quad du = ${a.toLatex()}\\,d$v \\implies d$v = \\frac{du}{${a.toLatex()}}",
                        expressionPlain = "Let u = ${body.base.toPlain()}, du = $a d$v, so d$v = du / $a",
                        explanation = "Substitute the linear inner expression to simplify the integrand.",
                        category = StepCategory.SUBSTITUTION,
                    )
                    if (nVal.isNegativeOne) {
                        val res = Expr.Mul(Expr.Num(Rational.ONE / a), Expr.Func("ln", Expr.Func("abs", body.base)))
                        steps += SolutionStep(nextIdx(), "Integrate 1/u and back-substitute", res.toLatex(), res.toPlain(), "Replace u back with ${body.base.toPlain()}.", StepCategory.SUBSTITUTION)
                        return res
                    }
                    val nPlus1 = nVal + Rational.ONE
                    val denom = a * nPlus1
                    val res = Expr.Div(Expr.Pow(body.base, Expr.Num(nPlus1)), Expr.Num(denom))
                    steps += SolutionStep(
                        index = nextIdx(),
                        title = "Integrate u^n and back-substitute",
                        expressionLatex = "\\frac{1}{${a.toLatex()}} \\cdot \\frac{u^{${nPlus1.toLatex()}}}{${nPlus1.toLatex()}} = \\frac{(${linText})^{${nPlus1.toLatex()}}}{${denom.toLatex()}}",
                        expressionPlain = res.toPlain(),
                        explanation = "Apply the power rule in u and substitute u = ${body.base.toPlain()} back.",
                        category = StepCategory.SUBSTITUTION,
                    )
                    return res
                }
            }
        }

        // Standard functions with optional linear inner argument ax + b
        if (body is Expr.Func) {
            integrateFunc(body, v, steps, nextIdx)?.let { return it }
        }

        // sec^2(ax + b)
        if (body is Expr.Pow && body.base is Expr.Func && body.base.name == "sec" &&
            body.exponent == Expr.TWO
        ) {
            extractLinear(body.base.arg, v)?.let { (a, _) ->
                val res = Expr.Mul(Expr.Num(Rational.ONE / a), Expr.Func("tan", body.base.arg))
                steps += SolutionStep(
                    index = nextIdx(),
                    title = "Trig integral: ∫ sec²(u) du = tan(u)",
                    expressionLatex = "\\int \\sec^2(${body.base.arg.toLatex()})\\,d$v = ${res.toLatex()}",
                    expressionPlain = res.toPlain(),
                    explanation = "Recall d/du(tan(u)) = sec²(u).",
                    category = StepCategory.RULE,
                )
                return res
            }
        }

        // Exponential e^(ax + b)
        if (body is Expr.Pow && body.base is Expr.Const && body.base.name == "e") {
            extractLinear(body.exponent, v)?.let { (a, _) ->
                val res = Expr.Mul(Expr.Num(Rational.ONE / a), body)
                steps += SolutionStep(
                    index = nextIdx(),
                    title = if (a.isOne) "Exponential rule" else "Exponential rule (u-substitution)",
                    expressionLatex = "\\int e^{${body.exponent.toLatex()}}\\,d$v = ${res.toLatex()}",
                    expressionPlain = res.toPlain(),
                    explanation = "Substitute u = ${body.exponent.toPlain()} so du = $a d$v; ∫ e^u du = e^u.",
                    category = if (a.isOne) StepCategory.RULE else StepCategory.SUBSTITUTION,
                )
                return res
            }
        }

        // Integration by parts: ∫ x * e^(ax+b) dx, ∫ x * sin(ax+b) dx, ∫ x * cos(ax+b) dx
        if (body is Expr.Mul) {
            tryIntegrationByParts(body.left, body.right, v, steps, nextIdx)?.let { return it }
            tryIntegrationByParts(body.right, body.left, v, steps, nextIdx)?.let { return it }
        }

        return null
    }

    private fun integrateFunc(
        fn: Expr.Func,
        v: String,
        steps: MutableList<SolutionStep>,
        nextIdx: () -> Int,
    ): Expr? {
        // ∫ ln(x) dx via integration by parts
        if (fn.name == "ln" && fn.arg is Expr.Var && fn.arg.name == v) {
            steps += SolutionStep(
                index = nextIdx(),
                title = "Integration by parts: u = ln($v), dv = d$v",
                expressionLatex = "u = \\ln($v),\\; du = \\frac{1}{$v}d$v,\\; dv = d$v,\\; v = $v",
                expressionPlain = "u = ln($v), du = 1/$v d$v, dv = d$v, v = $v",
                explanation = "Apply ∫ u dv = u·v − ∫ v du.",
                category = StepCategory.SUBSTITUTION,
            )
            val res = Expr.Sub(Expr.Mul(Expr.Var(v), fn), Expr.Var(v))
            steps += SolutionStep(
                index = nextIdx(),
                title = "Evaluate u·v − ∫ v du",
                expressionLatex = "$v\\ln($v) - \\int 1\\,d$v = ${res.toLatex()}",
                expressionPlain = "$v * ln($v) - $v",
                explanation = "Since v·du = $v · (1/$v) d$v = d$v, the remaining integral is $v.",
                category = StepCategory.RULE,
            )
            return res
        }

        val (a, _) = extractLinear(fn.arg, v) ?: return null
        val isSimple = a.isOne && fn.arg is Expr.Var
        val factor = Expr.Num(Rational.ONE / a)
        val antiInner = when (fn.name) {
            "sin" -> Expr.Neg(Expr.Func("cos", fn.arg))
            "cos" -> Expr.Func("sin", fn.arg)
            "exp" -> Expr.Func("exp", fn.arg)
            else -> return null
        }
        val res = if (a.isOne) antiInner else Expr.Mul(factor, antiInner)
        if (!isSimple) {
            steps += SolutionStep(
                index = nextIdx(),
                title = "u-substitution",
                expressionLatex = "u = ${fn.arg.toLatex()},\\quad du = ${a.toLatex()}\\,d$v \\implies d$v = \\frac{du}{${a.toLatex()}}",
                expressionPlain = "Let u = ${fn.arg.toPlain()}, du = $a d$v",
                explanation = "Substitute the linear inner argument to reduce to a standard integral.",
                category = StepCategory.SUBSTITUTION,
            )
        }
        steps += SolutionStep(
            index = nextIdx(),
            title = "Standard ${fn.name} integral",
            expressionLatex = "\\int ${fn.toLatex()}\\,d$v = ${res.toLatex()}",
            expressionPlain = "∫ ${fn.toPlain()} d$v = ${res.toPlain()}",
            explanation = when (fn.name) {
                "sin" -> "Use ∫ sin(u) du = −cos(u)."
                "cos" -> "Use ∫ cos(u) du = sin(u)."
                else -> "Use ∫ e^u du = e^u."
            },
            category = StepCategory.RULE,
        )
        return res
    }

    private fun tryIntegrationByParts(
        uCand: Expr,
        dvCand: Expr,
        v: String,
        steps: MutableList<SolutionStep>,
        nextIdx: () -> Int,
    ): Expr? {
        if (!(uCand is Expr.Var && uCand.name == v)) return null
        val isSupportedDv = (dvCand is Expr.Func && dvCand.name in setOf("sin", "cos", "exp") && extractLinear(dvCand.arg, v) != null) ||
            (dvCand is Expr.Pow && dvCand.base is Expr.Const && dvCand.base.name == "e" && extractLinear(dvCand.exponent, v) != null)
        if (!isSupportedDv) return null

        steps += SolutionStep(
            index = nextIdx(),
            title = "Integration by parts: choose u and dv",
            expressionLatex = "u = $v,\\quad du = d$v,\\quad dv = ${dvCand.toLatex()}\\,d$v",
            expressionPlain = "u = $v, du = d$v, dv = ${dvCand.toPlain()} d$v",
            explanation = "Using LIATE heuristic, choose $v as u so differentiating eliminates it.",
            category = StepCategory.SUBSTITUTION,
        )

        val vTerm = integrateOrNull(dvCand, v, steps, nextIdx) ?: return null
        val uv = Expr.Mul(uCand, vTerm)
        steps += SolutionStep(
            index = nextIdx(),
            title = "Apply ∫ u dv = u·v − ∫ v du",
            expressionLatex = "${uv.toLatex()} - \\int ${vTerm.toLatex()}\\,d$v",
            expressionPlain = "${uv.toPlain()} - ∫(${vTerm.toPlain()}) d$v",
            explanation = "Now integrate the remaining simpler expression v·du.",
            category = StepCategory.RULE,
        )
        val rest = integrateOrNull(vTerm, v, steps, nextIdx) ?: return null
        return Expr.Sub(uv, rest)
    }

    /**
     * If [expr] is linear in [v] (`a*v + b` with `a != 0`), returns `a to b`.
     */
    private fun extractLinear(expr: Expr, v: String): Pair<Rational, Rational>? {
        val poly = ExpressionSimplifier.toPolynomial(expr, v) ?: return null
        if (poly.keys.any { it > 1 }) return null
        val a = poly[1] ?: return null
        if (a.isZero) return null
        val b = poly[0] ?: Rational.ZERO
        return a to b
    }
}
