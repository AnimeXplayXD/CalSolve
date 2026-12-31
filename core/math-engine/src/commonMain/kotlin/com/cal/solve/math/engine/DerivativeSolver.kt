package com.cal.solve.math.engine

import com.cal.solve.contracts.AngleMode
import com.cal.solve.contracts.CalculatorMode
import com.cal.solve.contracts.InputSource
import com.cal.solve.contracts.ProblemKind
import com.cal.solve.math.model.Expr
import com.cal.solve.math.model.Rational
import com.cal.solve.math.model.SolutionStep
import com.cal.solve.math.model.SolveResult
import com.cal.solve.math.model.StepCategory
import com.cal.solve.math.model.containsVar
import com.cal.solve.math.model.toLatex
import com.cal.solve.math.model.toPlain

/**
 * Rule-based symbolic differentiator emitting full textbook steps in one go:
 * constant, power, constant multiple, sum/difference, product, quotient, chain, trig, exp, ln, sqrt.
 */
object DerivativeSolver {

    fun solve(
        inputText: String,
        expr: Expr.DerivativeExpr,
        mode: CalculatorMode,
        inputSource: InputSource,
        verifier: CasVerifier = NumericCasVerifier,
    ): SolveResult {
        val steps = mutableListOf<SolutionStep>()
        var idx = 1

        steps += SolutionStep(
            index = idx++,
            title = "Set up the derivative",
            expressionLatex = expr.toLatex(),
            expressionPlain = expr.toPlain(),
            explanation = "Differentiate with respect to ${expr.variable} (angles assumed in radians for calculus).",
            category = StepCategory.SETUP,
        )

        val rawDeriv = differentiate(expr.body, expr.variable, steps) { idx++ }
        val simplified = ExpressionSimplifier.simplify(rawDeriv)

        if (simplified != rawDeriv) {
            steps += SolutionStep(
                index = idx++,
                title = "Simplify the derivative",
                expressionLatex = simplified.toLatex(),
                expressionPlain = simplified.toPlain(),
                explanation = "Combine like terms and simplify algebraic factors.",
                category = StepCategory.SIMPLIFY,
            )
        }

        // Calculus derivatives strictly use radians.
        val verification = verifier.verifyDerivative(expr.body, simplified, expr.variable, AngleMode.RAD)
        steps += SolutionStep(
            index = idx,
            title = "Verify derivative",
            expressionLatex = "\\frac{d}{d${expr.variable}}\\left(${expr.body.toLatex()}\\right) = ${simplified.toLatex()}",
            expressionPlain = verification.detail,
            explanation = verification.detail,
            category = StepCategory.VERIFY,
        )

        return SolveResult(
            inputText = inputText,
            canonicalLatex = expr.toLatex(),
            problemKind = ProblemKind.DERIVATIVE,
            modeUsed = mode,
            inputSource = inputSource,
            finalAnswerPlain = simplified.toPlain(),
            finalAnswerLatex = simplified.toLatex(),
            steps = steps,
            verification = verification,
            requiresScientificToggle = true,
        )
    }

    internal fun differentiate(
        expr: Expr,
        v: String,
        steps: MutableList<SolutionStep>,
        nextIdx: () -> Int,
    ): Expr {
        if (!expr.containsVar(v)) {
            steps += SolutionStep(
                index = nextIdx(),
                title = "Constant rule",
                expressionLatex = "\\frac{d}{d$v}\\left(${expr.toLatex()}\\right) = 0",
                expressionPlain = "d/d$v(${expr.toPlain()}) = 0",
                explanation = "The derivative of a constant with respect to $v$ is 0.",
                category = StepCategory.RULE,
            )
            return Expr.ZERO
        }

        return when (expr) {
            is Expr.Var -> {
                steps += SolutionStep(
                    index = nextIdx(),
                    title = "Identity / variable rule",
                    expressionLatex = "\\frac{d}{d$v}($v) = 1",
                    expressionPlain = "d/d$v($v) = 1",
                    explanation = "The derivative of $v$ with respect to itself is 1.",
                    category = StepCategory.RULE,
                )
                Expr.ONE
            }
            is Expr.Neg -> {
                val inner = differentiate(expr.operand, v, steps, nextIdx)
                Expr.Neg(inner)
            }
            is Expr.Add -> {
                steps += SolutionStep(
                    index = nextIdx(),
                    title = "Sum rule",
                    expressionLatex = "\\frac{d}{d$v}\\left(${expr.left.toLatex()}\\right) + \\frac{d}{d$v}\\left(${expr.right.toLatex()}\\right)",
                    expressionPlain = "d/d$v(${expr.left.toPlain()}) + d/d$v(${expr.right.toPlain()})",
                    explanation = "Differentiate each term separately.",
                    category = StepCategory.RULE,
                )
                Expr.Add(differentiate(expr.left, v, steps, nextIdx), differentiate(expr.right, v, steps, nextIdx))
            }
            is Expr.Sub -> {
                steps += SolutionStep(
                    index = nextIdx(),
                    title = "Difference rule",
                    expressionLatex = "\\frac{d}{d$v}\\left(${expr.left.toLatex()}\\right) - \\frac{d}{d$v}\\left(${expr.right.toLatex()}\\right)",
                    expressionPlain = "d/d$v(${expr.left.toPlain()}) - d/d$v(${expr.right.toPlain()})",
                    explanation = "Differentiate each term and subtract.",
                    category = StepCategory.RULE,
                )
                Expr.Sub(differentiate(expr.left, v, steps, nextIdx), differentiate(expr.right, v, steps, nextIdx))
            }
            is Expr.Mul -> {
                val leftConst = !expr.left.containsVar(v)
                val rightConst = !expr.right.containsVar(v)
                when {
                    leftConst -> {
                        steps += SolutionStep(
                            index = nextIdx(),
                            title = "Constant multiple rule",
                            expressionLatex = "${expr.left.toLatex()} \\cdot \\frac{d}{d$v}\\left(${expr.right.toLatex()}\\right)",
                            expressionPlain = "${expr.left.toPlain()} * d/d$v(${expr.right.toPlain()})",
                            explanation = "Pull the constant factor outside the derivative.",
                            category = StepCategory.RULE,
                        )
                        Expr.Mul(expr.left, differentiate(expr.right, v, steps, nextIdx))
                    }
                    rightConst -> {
                        steps += SolutionStep(
                            index = nextIdx(),
                            title = "Constant multiple rule",
                            expressionLatex = "${expr.right.toLatex()} \\cdot \\frac{d}{d$v}\\left(${expr.left.toLatex()}\\right)",
                            expressionPlain = "${expr.right.toPlain()} * d/d$v(${expr.left.toPlain()})",
                            explanation = "Pull the constant factor outside the derivative.",
                            category = StepCategory.RULE,
                        )
                        Expr.Mul(expr.right, differentiate(expr.left, v, steps, nextIdx))
                    }
                    else -> {
                        steps += SolutionStep(
                            index = nextIdx(),
                            title = "Product rule (u·v)' = u'·v + u·v'",
                            expressionLatex = "\\frac{d}{d$v}(${expr.left.toLatex()}) \\cdot (${expr.right.toLatex()}) + (${expr.left.toLatex()}) \\cdot \\frac{d}{d$v}(${expr.right.toLatex()})",
                            expressionPlain = "d(${expr.left.toPlain()})*(${expr.right.toPlain()}) + (${expr.left.toPlain()})*d(${expr.right.toPlain()})",
                            explanation = "Both factors depend on $v$, so apply the product rule.",
                            category = StepCategory.RULE,
                        )
                        val du = differentiate(expr.left, v, steps, nextIdx)
                        val dv = differentiate(expr.right, v, steps, nextIdx)
                        Expr.Add(Expr.Mul(du, expr.right), Expr.Mul(expr.left, dv))
                    }
                }
            }
            is Expr.Div -> {
                if (!expr.right.containsVar(v)) {
                    val du = differentiate(expr.left, v, steps, nextIdx)
                    Expr.Div(du, expr.right)
                } else {
                    steps += SolutionStep(
                        index = nextIdx(),
                        title = "Quotient rule (u/v)' = (u'v − uv') / v²",
                        expressionLatex = "\\frac{(${expr.left.toLatex()})'(${expr.right.toLatex()}) - (${expr.left.toLatex()})(${expr.right.toLatex()})'}{(${expr.right.toLatex()})^2}",
                        expressionPlain = "((u')v - u(v')) / v^2",
                        explanation = "Denominator depends on $v$, so apply the quotient rule.",
                        category = StepCategory.RULE,
                    )
                    val du = differentiate(expr.left, v, steps, nextIdx)
                    val dv = differentiate(expr.right, v, steps, nextIdx)
                    Expr.Div(
                        Expr.Sub(Expr.Mul(du, expr.right), Expr.Mul(expr.left, dv)),
                        Expr.Pow(expr.right, Expr.TWO),
                    )
                }
            }
            is Expr.Pow -> differentiatePower(expr, v, steps, nextIdx)
            is Expr.Func -> differentiateFunc(expr, v, steps, nextIdx)
            else -> throw IllegalArgumentException("Unsupported expression in derivative: ${expr.toPlain()}")
        }
    }

    private fun differentiatePower(
        expr: Expr.Pow,
        v: String,
        steps: MutableList<SolutionStep>,
        nextIdx: () -> Int,
    ): Expr {
        val baseHasV = expr.base.containsVar(v)
        val expHasV = expr.exponent.containsVar(v)

        // Constant exponent -> Power rule + Chain rule
        if (baseHasV && !expHasV) {
            val nMinus1 = ExpressionSimplifier.simplify(Expr.Sub(expr.exponent, Expr.ONE))
            val outer = Expr.Mul(expr.exponent, Expr.Pow(expr.base, nMinus1))
            return if (expr.base is Expr.Var && expr.base.name == v) {
                steps += SolutionStep(
                    index = nextIdx(),
                    title = "Power rule d/d$v($v^n) = n·$v^(n−1)",
                    expressionLatex = "${expr.exponent.toLatex()}${expr.base.toLatex()}^{${nMinus1.toLatex()}}",
                    expressionPlain = "${expr.exponent.toPlain()} * ${expr.base.toPlain()}^(${nMinus1.toPlain()})",
                    explanation = "Bring the exponent down in front and subtract 1 from it.",
                    category = StepCategory.RULE,
                )
                outer
            } else {
                steps += SolutionStep(
                    index = nextIdx(),
                    title = "Generalized power rule (with chain rule)",
                    expressionLatex = "${outer.toLatex()} \\cdot \\frac{d}{d$v}\\left(${expr.base.toLatex()}\\right)",
                    expressionPlain = "${outer.toPlain()} * d/d$v(${expr.base.toPlain()})",
                    explanation = "Apply the power rule to the outer function, then multiply by the derivative of the inner expression.",
                    category = StepCategory.RULE,
                )
                val inner = differentiate(expr.base, v, steps, nextIdx)
                Expr.Mul(outer, inner)
            }
        }

        // Constant base -> Exponential rule (a^u)' = a^u ln(a) u'
        if (!baseHasV && expHasV) {
            val lnBase = if (expr.base is Expr.Const && expr.base.name == "e") Expr.ONE else Expr.Func("ln", expr.base)
            steps += SolutionStep(
                index = nextIdx(),
                title = "Exponential rule",
                expressionLatex = if (lnBase == Expr.ONE) {
                    "e^{${expr.exponent.toLatex()}} \\cdot \\frac{d}{d$v}\\left(${expr.exponent.toLatex()}\\right)"
                } else {
                    "${expr.toLatex()} \\cdot \\ln(${expr.base.toLatex()}) \\cdot \\frac{d}{d$v}\\left(${expr.exponent.toLatex()}\\right)"
                },
                expressionPlain = "d/d$v(${expr.toPlain()})",
                explanation = "Differentiate exponential term and multiply by inner derivative.",
                category = StepCategory.RULE,
            )
            val du = differentiate(expr.exponent, v, steps, nextIdx)
            return Expr.Mul(Expr.Mul(expr, lnBase), du)
        }

        // Logarithmic differentiation: f(x)^g(x) = f^g * (g' ln(f) + g * f'/f)
        steps += SolutionStep(
            index = nextIdx(),
            title = "Logarithmic differentiation",
            expressionLatex = "${expr.toLatex()} \\left(g'\\ln(f) + g\\frac{f'}{f}\\right)",
            expressionPlain = "(f^g) * (g' * ln(f) + g * f'/f)",
            explanation = "Both base and exponent depend on $v$.",
            category = StepCategory.RULE,
        )
        val df = differentiate(expr.base, v, steps, nextIdx)
        val dg = differentiate(expr.exponent, v, steps, nextIdx)
        return Expr.Mul(
            expr,
            Expr.Add(
                Expr.Mul(dg, Expr.Func("ln", expr.base)),
                Expr.Mul(expr.exponent, Expr.Div(df, expr.base)),
            ),
        )
    }

    private fun differentiateFunc(
        expr: Expr.Func,
        v: String,
        steps: MutableList<SolutionStep>,
        nextIdx: () -> Int,
    ): Expr {
        val u = expr.arg
        val outer = when (expr.name) {
            "sin" -> Expr.Func("cos", u)
            "cos" -> Expr.Neg(Expr.Func("sin", u))
            "tan" -> Expr.Pow(Expr.Func("sec", u), Expr.TWO)
            "sec" -> Expr.Mul(Expr.Func("sec", u), Expr.Func("tan", u))
            "csc" -> Expr.Neg(Expr.Mul(Expr.Func("csc", u), Expr.Func("cot", u)))
            "cot" -> Expr.Neg(Expr.Pow(Expr.Func("csc", u), Expr.TWO))
            "exp" -> Expr.Func("exp", u)
            "ln" -> Expr.Div(Expr.ONE, u)
            "log", "log10" -> Expr.Div(Expr.ONE, Expr.Mul(u, Expr.Func("ln", Expr.Num(10))))
            "sqrt" -> Expr.Div(Expr.ONE, Expr.Mul(Expr.TWO, Expr.Func("sqrt", u)))
            "asin" -> Expr.Div(Expr.ONE, Expr.Func("sqrt", Expr.Sub(Expr.ONE, Expr.Pow(u, Expr.TWO))))
            "acos" -> Expr.Neg(Expr.Div(Expr.ONE, Expr.Func("sqrt", Expr.Sub(Expr.ONE, Expr.Pow(u, Expr.TWO)))))
            "atan" -> Expr.Div(Expr.ONE, Expr.Add(Expr.ONE, Expr.Pow(u, Expr.TWO)))
            else -> throw IllegalArgumentException("Unsupported function '${expr.name}' for symbolic differentiation.")
        }

        val isSimpleVar = u is Expr.Var && u.name == v
        steps += SolutionStep(
            index = nextIdx(),
            title = "${expr.name} rule" + if (!isSimpleVar) " (with chain rule)" else "",
            expressionLatex = if (isSimpleVar) {
                "\\frac{d}{d$v}\\left(${expr.toLatex()}\\right) = ${outer.toLatex()}"
            } else {
                "\\frac{d}{d$v}\\left(${expr.toLatex()}\\right) = ${outer.toLatex()} \\cdot \\frac{d}{d$v}\\left(${u.toLatex()}\\right)"
            },
            expressionPlain = if (isSimpleVar) outer.toPlain() else "${outer.toPlain()} * d/d$v(${u.toPlain()})",
            explanation = if (isSimpleVar) {
                "Apply the standard derivative rule for ${expr.name}."
            } else {
                "Differentiate the outer ${expr.name} function, then multiply by the derivative of ${u.toPlain()}."
            },
            category = StepCategory.RULE,
        )

        return if (isSimpleVar) {
            outer
        } else {
            val du = differentiate(u, v, steps, nextIdx)
            Expr.Mul(outer, du)
        }
    }
}
