package com.cal.solve.math.model

import com.cal.solve.contracts.AngleMode
import kotlin.math.E
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * Immutable mathematical AST used by the parser, simplifier, solvers, LaTeX printer, and verifier.
 */
sealed interface Expr {

    data class Num(val value: Rational) : Expr {
        constructor(longVal: Long) : this(Rational.of(longVal))
    }

    data class Const(val name: String) : Expr // "pi", "e"

    data class Var(val name: String) : Expr

    data class Neg(val operand: Expr) : Expr

    data class Add(val left: Expr, val right: Expr) : Expr

    data class Sub(val left: Expr, val right: Expr) : Expr

    data class Mul(val left: Expr, val right: Expr) : Expr

    data class Div(val left: Expr, val right: Expr) : Expr

    data class Pow(val base: Expr, val exponent: Expr) : Expr

    data class Func(val name: String, val arg: Expr) : Expr

    data class Factorial(val arg: Expr) : Expr

    data class Percent(val arg: Expr) : Expr

    data class PercentOf(val percent: Expr, val base: Expr) : Expr

    data class Equation(val left: Expr, val right: Expr) : Expr

    data class DerivativeExpr(val body: Expr, val variable: String) : Expr

    data class IntegralExpr(
        val body: Expr,
        val variable: String,
        val lower: Expr? = null,
        val upper: Expr? = null,
    ) : Expr

    companion object {
        val ZERO: Expr = Num(Rational.ZERO)
        val ONE: Expr = Num(Rational.ONE)
        val TWO: Expr = Num(Rational.TWO)
        val NEG_ONE: Expr = Num(Rational.NEG_ONE)

        val SCIENTIFIC_FUNCTIONS = setOf(
            "sin", "cos", "tan", "sec", "csc", "cot",
            "asin", "acos", "atan",
            "ln", "log", "log10",
            "sqrt", "cbrt", "abs", "exp",
        )
    }
}

fun Expr.containsVar(target: String): Boolean = when (this) {
    is Expr.Num, is Expr.Const -> false
    is Expr.Var -> name == target
    is Expr.Neg -> operand.containsVar(target)
    is Expr.Add -> left.containsVar(target) || right.containsVar(target)
    is Expr.Sub -> left.containsVar(target) || right.containsVar(target)
    is Expr.Mul -> left.containsVar(target) || right.containsVar(target)
    is Expr.Div -> left.containsVar(target) || right.containsVar(target)
    is Expr.Pow -> base.containsVar(target) || exponent.containsVar(target)
    is Expr.Func -> arg.containsVar(target)
    is Expr.Factorial -> arg.containsVar(target)
    is Expr.Percent -> arg.containsVar(target)
    is Expr.PercentOf -> percent.containsVar(target) || base.containsVar(target)
    is Expr.Equation -> left.containsVar(target) || right.containsVar(target)
    is Expr.DerivativeExpr -> body.containsVar(target)
    is Expr.IntegralExpr -> body.containsVar(target) ||
        (lower?.containsVar(target) == true) ||
        (upper?.containsVar(target) == true)
}

fun Expr.freeVariables(): Set<String> = when (this) {
    is Expr.Num, is Expr.Const -> emptySet()
    is Expr.Var -> setOf(name)
    is Expr.Neg -> operand.freeVariables()
    is Expr.Add -> left.freeVariables() + right.freeVariables()
    is Expr.Sub -> left.freeVariables() + right.freeVariables()
    is Expr.Mul -> left.freeVariables() + right.freeVariables()
    is Expr.Div -> left.freeVariables() + right.freeVariables()
    is Expr.Pow -> base.freeVariables() + exponent.freeVariables()
    is Expr.Func -> arg.freeVariables()
    is Expr.Factorial -> arg.freeVariables()
    is Expr.Percent -> arg.freeVariables()
    is Expr.PercentOf -> percent.freeVariables() + base.freeVariables()
    is Expr.Equation -> left.freeVariables() + right.freeVariables()
    is Expr.DerivativeExpr -> body.freeVariables() - variable
    is Expr.IntegralExpr -> (body.freeVariables() - variable) +
        (lower?.freeVariables().orEmpty()) +
        (upper?.freeVariables().orEmpty())
}

fun Expr.substitute(variable: String, replacement: Expr): Expr = when (this) {
    is Expr.Num, is Expr.Const -> this
    is Expr.Var -> if (name == variable) replacement else this
    is Expr.Neg -> Expr.Neg(operand.substitute(variable, replacement))
    is Expr.Add -> Expr.Add(left.substitute(variable, replacement), right.substitute(variable, replacement))
    is Expr.Sub -> Expr.Sub(left.substitute(variable, replacement), right.substitute(variable, replacement))
    is Expr.Mul -> Expr.Mul(left.substitute(variable, replacement), right.substitute(variable, replacement))
    is Expr.Div -> Expr.Div(left.substitute(variable, replacement), right.substitute(variable, replacement))
    is Expr.Pow -> Expr.Pow(base.substitute(variable, replacement), exponent.substitute(variable, replacement))
    is Expr.Func -> Expr.Func(name, arg.substitute(variable, replacement))
    is Expr.Factorial -> Expr.Factorial(arg.substitute(variable, replacement))
    is Expr.Percent -> Expr.Percent(arg.substitute(variable, replacement))
    is Expr.PercentOf -> Expr.PercentOf(
        percent.substitute(variable, replacement),
        base.substitute(variable, replacement),
    )
    is Expr.Equation -> Expr.Equation(
        left.substitute(variable, replacement),
        right.substitute(variable, replacement),
    )
    is Expr.DerivativeExpr -> Expr.DerivativeExpr(body.substitute(variable, replacement), variable)
    is Expr.IntegralExpr -> Expr.IntegralExpr(
        body.substitute(variable, replacement),
        this.variable,
        lower?.substitute(variable, replacement),
        upper?.substitute(variable, replacement),
    )
}

fun Expr.usesScientificFeatures(): Boolean = when (this) {
    is Expr.Num, is Expr.Percent, is Expr.PercentOf -> false
    is Expr.Const -> true
    is Expr.Var -> true
    is Expr.Neg -> operand.usesScientificFeatures()
    is Expr.Add -> left.usesScientificFeatures() || right.usesScientificFeatures()
    is Expr.Sub -> left.usesScientificFeatures() || right.usesScientificFeatures()
    is Expr.Mul -> left.usesScientificFeatures() || right.usesScientificFeatures()
    is Expr.Div -> left.usesScientificFeatures() || right.usesScientificFeatures()
    is Expr.Pow -> true
    is Expr.Func -> true
    is Expr.Factorial -> true
    is Expr.Equation -> true
    is Expr.DerivativeExpr -> true
    is Expr.IntegralExpr -> true
}

fun Expr.evaluateNumeric(
    vars: Map<String, Double> = emptyMap(),
    angleMode: AngleMode = AngleMode.RAD,
): Double {
    fun toRad(v: Double): Double = if (angleMode == AngleMode.DEG) v * PI / 180.0 else v
    fun fromRad(v: Double): Double = if (angleMode == AngleMode.DEG) v * 180.0 / PI else v

    return when (this) {
        is Expr.Num -> value.toDouble()
        is Expr.Const -> when (name) {
            "pi" -> PI
            "e" -> E
            else -> error("Unknown constant: $name")
        }
        is Expr.Var -> vars[name] ?: error("Unbound variable: $name")
        is Expr.Neg -> -operand.evaluateNumeric(vars, angleMode)
        is Expr.Add -> left.evaluateNumeric(vars, angleMode) + right.evaluateNumeric(vars, angleMode)
        is Expr.Sub -> left.evaluateNumeric(vars, angleMode) - right.evaluateNumeric(vars, angleMode)
        is Expr.Mul -> left.evaluateNumeric(vars, angleMode) * right.evaluateNumeric(vars, angleMode)
        is Expr.Div -> {
            val d = right.evaluateNumeric(vars, angleMode)
            if (d == 0.0) throw ArithmeticException("Division by zero")
            left.evaluateNumeric(vars, angleMode) / d
        }
        is Expr.Pow -> base.evaluateNumeric(vars, angleMode).pow(exponent.evaluateNumeric(vars, angleMode))
        is Expr.Percent -> arg.evaluateNumeric(vars, angleMode) / 100.0
        is Expr.PercentOf -> (percent.evaluateNumeric(vars, angleMode) / 100.0) * base.evaluateNumeric(vars, angleMode)
        is Expr.Factorial -> {
            val v = arg.evaluateNumeric(vars, angleMode)
            val n = v.toLong()
            if (v != n.toDouble() || n < 0 || n > 20) {
                throw ArithmeticException("Factorial supports integers 0..20 in numeric mode")
            }
            var acc = 1.0
            for (i in 2L..n) acc *= i.toDouble()
            acc
        }
        is Expr.Func -> {
            val x = arg.evaluateNumeric(vars, angleMode)
            when (name) {
                "sin" -> sin(toRad(x))
                "cos" -> cos(toRad(x))
                "tan" -> tan(toRad(x))
                "sec" -> 1.0 / cos(toRad(x))
                "csc" -> 1.0 / sin(toRad(x))
                "cot" -> 1.0 / tan(toRad(x))
                "asin" -> fromRad(asin(x))
                "acos" -> fromRad(acos(x))
                "atan" -> fromRad(atan(x))
                "ln" -> {
                    if (x <= 0.0) throw ArithmeticException("Domain error: ln($x) is undefined in reals")
                    ln(x)
                }
                "log", "log10" -> {
                    if (x <= 0.0) throw ArithmeticException("Domain error: log($x) is undefined in reals")
                    log10(x)
                }
                "sqrt" -> {
                    if (x < 0.0) throw ArithmeticException("Domain error: sqrt($x) is not real")
                    sqrt(x)
                }
                "cbrt" -> cbrt(x)
                "abs" -> abs(x)
                "exp" -> exp(x)
                else -> error("Unknown function: $name")
            }
        }
        is Expr.Equation -> left.evaluateNumeric(vars, angleMode) - right.evaluateNumeric(vars, angleMode)
        is Expr.DerivativeExpr -> {
            val x0 = vars[variable] ?: error("Unbound variable: $variable")
            val h = 1e-6 * maxOf(1.0, abs(x0))
            val fPlus = body.evaluateNumeric(vars + (variable to (x0 + h)), angleMode)
            val fMinus = body.evaluateNumeric(vars + (variable to (x0 - h)), angleMode)
            (fPlus - fMinus) / (2.0 * h)
        }
        is Expr.IntegralExpr -> {
            if (lower == null || upper == null) error("Indefinite integral cannot evaluate to a single number")
            val a = lower.evaluateNumeric(vars, angleMode)
            val b = upper.evaluateNumeric(vars, angleMode)
            numericIntegrateSimpson(body, variable, a, b, vars, angleMode)
        }
    }
}

/**
 * Composite Simpson's rule for definite numeric verification and non-elementary fallback.
 */
fun numericIntegrateSimpson(
    body: Expr,
    variable: String,
    a: Double,
    b: Double,
    vars: Map<String, Double> = emptyMap(),
    angleMode: AngleMode = AngleMode.RAD,
    intervals: Int = 200,
): Double {
    val n = if (intervals % 2 == 0) intervals else intervals + 1
    if (a == b) return 0.0
    val h = (b - a) / n
    var sum = body.evaluateNumeric(vars + (variable to a), angleMode) +
        body.evaluateNumeric(vars + (variable to b), angleMode)
    for (i in 1 until n) {
        val x = a + i * h
        val weight = if (i % 2 == 0) 2.0 else 4.0
        sum += weight * body.evaluateNumeric(vars + (variable to x), angleMode)
    }
    return sum * (h / 3.0)
}

private fun precedence(expr: Expr): Int = when (expr) {
    is Expr.Equation -> 0
    is Expr.Add, is Expr.Sub, is Expr.PercentOf -> 1
    is Expr.Mul, is Expr.Div -> 2
    is Expr.Neg -> 3
    is Expr.Pow -> 4
    is Expr.Factorial, is Expr.Percent -> 5
    else -> 6
}

fun Expr.toLatex(): String = when (this) {
    is Expr.Num -> value.toLatex()
    is Expr.Const -> if (name == "pi") "\\pi" else name
    is Expr.Var -> name
    is Expr.Neg -> {
        val inner = operand.toLatex()
        if (operand is Expr.Add || operand is Expr.Sub) "-($inner)" else "-$inner"
    }
    is Expr.Add -> when (right) {
        is Expr.Neg -> "${left.toLatex()} - ${right.operand.toLatex()}"
        else -> "${left.toLatex()} + ${right.toLatex()}"
    }
    is Expr.Sub -> {
        val r = if (right is Expr.Add || right is Expr.Sub || right is Expr.Neg) {
            "\\left(${right.toLatex()}\\right)"
        } else {
            right.toLatex()
        }
        "${left.toLatex()} - $r"
    }
    is Expr.Mul -> {
        val l = wrapIfLower(left, this)
        val r = wrapIfLower(right, this)
        when {
            left is Expr.Num && (right is Expr.Var || right is Expr.Const || right is Expr.Func) -> "$l$r"
            left is Expr.Num && right is Expr.Pow && right.base is Expr.Var -> "$l$r"
            left is Expr.Num && right is Expr.Pow && right.base is Expr.Const -> "$l$r"
            left is Expr.Var && right is Expr.Func -> "$l $r"
            freeVariables().isEmpty() -> "$l \\times $r"
            else -> "$l \\cdot $r"
        }
    }
    is Expr.Div -> "\\frac{${left.toLatex()}}{${right.toLatex()}}"
    is Expr.Pow -> {
        val b = when (base) {
            is Expr.Num -> if (base.value.isNegative || !base.value.isInteger) {
                "\\left(${base.toLatex()}\\right)"
            } else base.toLatex()
            is Expr.Var, is Expr.Const -> base.toLatex()
            else -> "\\left(${base.toLatex()}\\right)"
        }
        "$b^{${exponent.toLatex()}}"
    }
    is Expr.Func -> when (name) {
        "sqrt" -> "\\sqrt{${arg.toLatex()}}"
        "cbrt" -> "\\sqrt[3]{${arg.toLatex()}}"
        "abs" -> "\\left|${arg.toLatex()}\\right|"
        "exp" -> "e^{${arg.toLatex()}}"
        "asin" -> "\\arcsin\\left(${arg.toLatex()}\\right)"
        "acos" -> "\\arccos\\left(${arg.toLatex()}\\right)"
        "atan" -> "\\arctan\\left(${arg.toLatex()}\\right)"
        "log10" -> "\\log_{10}\\left(${arg.toLatex()}\\right)"
        else -> "\\$name\\left(${arg.toLatex()}\\right)"
    }
    is Expr.Factorial -> {
        val a = if (arg is Expr.Num || arg is Expr.Var) arg.toLatex() else "\\left(${arg.toLatex()}\\right)"
        "$a!"
    }
    is Expr.Percent -> "${arg.toLatex()}\\%"
    is Expr.PercentOf -> "${percent.toLatex()}\\% \\text{ of } ${base.toLatex()}"
    is Expr.Equation -> "${left.toLatex()} = ${right.toLatex()}"
    is Expr.DerivativeExpr -> "\\frac{d}{d$variable}\\left(${body.toLatex()}\\right)"
    is Expr.IntegralExpr -> if (lower != null && upper != null) {
        "\\int_{${lower.toLatex()}}^{${upper.toLatex()}} ${body.toLatex()} \\, d$variable"
    } else {
        "\\int ${body.toLatex()} \\, d$variable"
    }
}

private fun wrapIfLower(child: Expr, parent: Expr): String {
    val cPrec = precedence(child)
    val pPrec = precedence(parent)
    val needsWrap = cPrec < pPrec || (parent is Expr.Mul && child is Expr.Neg)
    return if (needsWrap) "\\left(${child.toLatex()}\\right)" else child.toLatex()
}

fun Expr.toPlain(): String = when (this) {
    is Expr.Num -> value.toPlainString()
    is Expr.Const -> name
    is Expr.Var -> name
    is Expr.Neg -> if (operand is Expr.Add || operand is Expr.Sub) "-(${operand.toPlain()})" else "-${operand.toPlain()}"
    is Expr.Add -> when (right) {
        is Expr.Neg -> "${left.toPlain()} - ${right.operand.toPlain()}"
        else -> "${left.toPlain()} + ${right.toPlain()}"
    }
    is Expr.Sub -> {
        val r = if (right is Expr.Add || right is Expr.Sub || right is Expr.Neg) "(${right.toPlain()})" else right.toPlain()
        "${left.toPlain()} - $r"
    }
    is Expr.Mul -> {
        val l = if (precedence(left) < 2) "(${left.toPlain()})" else left.toPlain()
        val r = if (precedence(right) < 2) "(${right.toPlain()})" else right.toPlain()
        when {
            left is Expr.Num && (right is Expr.Var || right is Expr.Const) -> "$l$r"
            left is Expr.Num && right is Expr.Pow && right.base is Expr.Var -> "$l$r"
            else -> "$l * $r"
        }
    }
    is Expr.Div -> {
        val l = if (precedence(left) <= 2 && left !is Expr.Num && left !is Expr.Var) "(${left.toPlain()})" else left.toPlain()
        val r = if (precedence(right) <= 2 && right !is Expr.Num && right !is Expr.Var) "(${right.toPlain()})" else right.toPlain()
        "$l / $r"
    }
    is Expr.Pow -> {
        val b = if (base is Expr.Num && !base.value.isNegative && base.value.isInteger || base is Expr.Var || base is Expr.Const) {
            base.toPlain()
        } else {
            "(${base.toPlain()})"
        }
        val e = if (exponent is Expr.Num && !exponent.value.isNegative && exponent.value.isInteger || exponent is Expr.Var || exponent is Expr.Const) {
            exponent.toPlain()
        } else {
            "(${exponent.toPlain()})"
        }
        "$b^$e"
    }
    is Expr.Func -> "$name(${arg.toPlain()})"
    is Expr.Factorial -> "${arg.toPlain()}!"
    is Expr.Percent -> "${arg.toPlain()}%"
    is Expr.PercentOf -> "${percent.toPlain()}% of ${base.toPlain()}"
    is Expr.Equation -> "${left.toPlain()} = ${right.toPlain()}"
    is Expr.DerivativeExpr -> "d/d$variable(${body.toPlain()})"
    is Expr.IntegralExpr -> if (lower != null && upper != null) {
        "int(${body.toPlain()}, $variable, ${lower.toPlain()}, ${upper.toPlain()})"
    } else {
        "int(${body.toPlain()}, $variable)"
    }
}
