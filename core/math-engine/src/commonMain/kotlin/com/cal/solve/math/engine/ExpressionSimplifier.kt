package com.cal.solve.math.engine

import com.cal.solve.math.model.Expr
import com.cal.solve.math.model.Rational
import com.cal.solve.math.model.containsVar
import com.cal.solve.math.model.freeVariables
import com.ionspin.kotlin.bignum.integer.BigInteger

/**
 * Deterministic algebraic simplifier and polynomial coefficient extractor.
 */
object ExpressionSimplifier {

    fun simplify(expr: Expr): Expr {
        var current = expr
        repeat(12) {
            val next = simplifyOnce(current)
            if (next == current) return current
            current = next
        }
        return current
    }

    private fun simplifyOnce(expr: Expr): Expr = when (expr) {
        is Expr.Num, is Expr.Const, is Expr.Var -> expr
        is Expr.Neg -> {
            val inner = simplifyOnce(expr.operand)
            when (inner) {
                is Expr.Num -> Expr.Num(-inner.value)
                is Expr.Neg -> inner.operand
                else -> Expr.Neg(inner)
            }
        }
        is Expr.Add -> {
            val l = simplifyOnce(expr.left)
            val r = simplifyOnce(expr.right)
            when {
                l is Expr.Num && l.value.isZero -> r
                r is Expr.Num && r.value.isZero -> l
                l is Expr.Num && r is Expr.Num -> Expr.Num(l.value + r.value)
                r is Expr.Neg -> simplifyOnce(Expr.Sub(l, r.operand))
                l == r -> simplifyOnce(Expr.Mul(Expr.TWO, l))
                else -> combineLikeTermsAdd(l, r) ?: Expr.Add(l, r)
            }
        }
        is Expr.Sub -> {
            val l = simplifyOnce(expr.left)
            val r = simplifyOnce(expr.right)
            when {
                r is Expr.Num && r.value.isZero -> l
                l is Expr.Num && l.value.isZero -> simplifyOnce(Expr.Neg(r))
                l is Expr.Num && r is Expr.Num -> Expr.Num(l.value - r.value)
                r is Expr.Neg -> simplifyOnce(Expr.Add(l, r.operand))
                l == r -> Expr.ZERO
                else -> combineLikeTermsAdd(l, Expr.Neg(r)) ?: Expr.Sub(l, r)
            }
        }
        is Expr.Mul -> {
            val l = simplifyOnce(expr.left)
            val r = simplifyOnce(expr.right)
            when {
                (l is Expr.Num && l.value.isZero) || (r is Expr.Num && r.value.isZero) -> Expr.ZERO
                l is Expr.Num && l.value.isOne -> r
                r is Expr.Num && r.value.isOne -> l
                l is Expr.Num && l.value.isNegativeOne -> simplifyOnce(Expr.Neg(r))
                r is Expr.Num && r.value.isNegativeOne -> simplifyOnce(Expr.Neg(l))
                l is Expr.Num && r is Expr.Num -> Expr.Num(l.value * r.value)
                l is Expr.Num && r is Expr.Mul && r.left is Expr.Num ->
                    simplifyOnce(Expr.Mul(Expr.Num(l.value * r.left.value), r.right))
                r is Expr.Num && l is Expr.Mul && l.left is Expr.Num ->
                    simplifyOnce(Expr.Mul(Expr.Num(r.value * l.left.value), l.right))
                l !is Expr.Num && r is Expr.Num -> Expr.Mul(r, l)
                l is Expr.Neg && r is Expr.Neg -> simplifyOnce(Expr.Mul(l.operand, r.operand))
                l is Expr.Neg -> simplifyOnce(Expr.Neg(Expr.Mul(l.operand, r)))
                r is Expr.Neg -> simplifyOnce(Expr.Neg(Expr.Mul(l, r.operand)))
                l is Expr.Num && r is Expr.Div && r.left is Expr.Num ->
                    simplifyOnce(Expr.Mul(Expr.Num(l.value * r.left.value), Expr.Div(Expr.ONE, r.right)))
                l is Expr.Num && r is Expr.Div && r.right is Expr.Num ->
                    simplifyOnce(Expr.Mul(Expr.Num(l.value / r.right.value), r.left))
                l == r -> Expr.Pow(l, Expr.TWO)
                l is Expr.Pow && r is Expr.Pow && l.base == r.base ->
                    Expr.Pow(l.base, simplifyOnce(Expr.Add(l.exponent, r.exponent)))
                l is Expr.Pow && l.base == r ->
                    Expr.Pow(l.base, simplifyOnce(Expr.Add(l.exponent, Expr.ONE)))
                r is Expr.Pow && r.base == l ->
                    Expr.Pow(r.base, simplifyOnce(Expr.Add(Expr.ONE, r.exponent)))
                else -> Expr.Mul(l, r)
            }
        }
        is Expr.Div -> {
            val l = simplifyOnce(expr.left)
            val r = simplifyOnce(expr.right)
            when {
                r is Expr.Num && r.value.isZero -> throw ArithmeticException("Division by zero")
                l is Expr.Num && l.value.isZero -> Expr.ZERO
                r is Expr.Num && r.value.isOne -> l
                r is Expr.Num && r.value.isNegativeOne -> simplifyOnce(Expr.Neg(l))
                l is Expr.Num && r is Expr.Num -> Expr.Num(l.value / r.value)
                l == r -> Expr.ONE
                l is Expr.Mul && l.left is Expr.Num && r is Expr.Num ->
                    simplifyOnce(Expr.Mul(Expr.Num(l.left.value / r.value), l.right))
                r is Expr.Num -> simplifyOnce(Expr.Mul(Expr.Num(Rational.ONE / r.value), l))
                else -> Expr.Div(l, r)
            }
        }
        is Expr.Pow -> {
            val b = simplifyOnce(expr.base)
            val e = simplifyOnce(expr.exponent)
            when {
                e is Expr.Num && e.value.isZero -> {
                    if (b is Expr.Num && b.value.isZero) throw ArithmeticException("0^0 is indeterminate")
                    Expr.ONE
                }
                e is Expr.Num && e.value.isOne -> b
                b is Expr.Num && b.value.isOne -> Expr.ONE
                b is Expr.Num && b.value.isZero && e is Expr.Num && e.value.isPositive -> Expr.ZERO
                b is Expr.Num && e is Expr.Num && e.value.isInteger &&
                    e.value.numerator.abs() <= BigInteger.fromLong(30L) -> {
                    Expr.Num(b.value.pow(e.value.numerator.intValue(exactRequired = false)))
                }
                b is Expr.Pow && e is Expr.Num && b.exponent is Expr.Num ->
                    Expr.Pow(b.base, Expr.Num(b.exponent.value * e.value))
                else -> Expr.Pow(b, e)
            }
        }
        is Expr.Func -> {
            val a = simplifyOnce(expr.arg)
            when {
                expr.name == "ln" && a is Expr.Const && a.name == "e" -> Expr.ONE
                expr.name == "ln" && a is Expr.Num && a.value.isOne -> Expr.ZERO
                expr.name == "ln" && a is Expr.Func && a.name == "exp" -> a.arg
                expr.name == "exp" && a is Expr.Num && a.value.isZero -> Expr.ONE
                expr.name == "exp" && a is Expr.Func && a.name == "ln" -> a.arg
                expr.name == "sqrt" && a is Expr.Num && a.value.isZero -> Expr.ZERO
                expr.name == "sqrt" && a is Expr.Num && a.value.isOne -> Expr.ONE
                expr.name == "abs" && a is Expr.Num -> Expr.Num(a.value.abs())
                else -> Expr.Func(expr.name, a)
            }
        }
        is Expr.Factorial -> {
            val a = simplifyOnce(expr.arg)
            if (a is Expr.Num && a.value.isInteger && a.value.numerator >= BigInteger.ZERO &&
                a.value.numerator <= BigInteger.fromLong(30L)
            ) {
                var acc = BigInteger.ONE
                var k = 2
                val n = a.value.numerator.intValue(exactRequired = false)
                while (k <= n) {
                    acc *= BigInteger.fromLong(k.toLong())
                    k++
                }
                Expr.Num(Rational.of(acc))
            } else {
                Expr.Factorial(a)
            }
        }
        is Expr.Percent -> {
            val a = simplifyOnce(expr.arg)
            if (a is Expr.Num) Expr.Num(a.value / Rational.of(100)) else Expr.Percent(a)
        }
        is Expr.PercentOf -> {
            val p = simplifyOnce(expr.percent)
            val b = simplifyOnce(expr.base)
            if (p is Expr.Num && b is Expr.Num) {
                Expr.Num((p.value / Rational.of(100)) * b.value)
            } else {
                Expr.PercentOf(p, b)
            }
        }
        is Expr.Equation -> Expr.Equation(simplifyOnce(expr.left), simplifyOnce(expr.right))
        is Expr.DerivativeExpr -> Expr.DerivativeExpr(simplifyOnce(expr.body), expr.variable)
        is Expr.IntegralExpr -> Expr.IntegralExpr(
            simplifyOnce(expr.body),
            expr.variable,
            expr.lower?.let(::simplifyOnce),
            expr.upper?.let(::simplifyOnce),
        )
    }

    private fun extractTerm(expr: Expr): Pair<Rational, Expr>? = when (expr) {
        is Expr.Num -> expr.value to Expr.ONE
        is Expr.Var, is Expr.Const, is Expr.Func, is Expr.Pow -> Rational.ONE to expr
        is Expr.Neg -> extractTerm(expr.operand)?.let { (-it.first) to it.second }
        is Expr.Mul -> if (expr.left is Expr.Num) expr.left.value to expr.right else null
        else -> null
    }

    private fun combineLikeTermsAdd(l: Expr, r: Expr): Expr? {
        val lt = extractTerm(l) ?: return null
        val rt = extractTerm(r) ?: return null
        if (lt.second != rt.second) return null
        val sum = lt.first + rt.first
        return when {
            sum.isZero -> Expr.ZERO
            lt.second == Expr.ONE -> Expr.Num(sum)
            sum.isOne -> lt.second
            sum.isNegativeOne -> Expr.Neg(lt.second)
            else -> Expr.Mul(Expr.Num(sum), lt.second)
        }
    }

    /**
     * Expands a single-variable polynomial expression into exact coefficient map:
     * `degree -> Rational coefficient`. Returns `null` if non-polynomial.
     */
    fun toPolynomial(expr: Expr, variable: String): Map<Int, Rational>? {
        val raw = when (expr) {
            is Expr.Num -> mapOf(0 to expr.value)
            is Expr.Var -> if (expr.name == variable) mapOf(1 to Rational.ONE) else return null
            is Expr.Neg -> toPolynomial(expr.operand, variable)?.mapValues { -it.value }
            is Expr.Add -> {
                val a = toPolynomial(expr.left, variable) ?: return null
                val b = toPolynomial(expr.right, variable) ?: return null
                addPoly(a, b)
            }
            is Expr.Sub -> {
                val a = toPolynomial(expr.left, variable) ?: return null
                val b = toPolynomial(expr.right, variable) ?: return null
                addPoly(a, b.mapValues { -it.value })
            }
            is Expr.Mul -> {
                val a = toPolynomial(expr.left, variable) ?: return null
                val b = toPolynomial(expr.right, variable) ?: return null
                mulPoly(a, b)
            }
            is Expr.Div -> {
                val a = toPolynomial(expr.left, variable) ?: return null
                val b = toPolynomial(expr.right, variable) ?: return null
                if (b.keys.any { it != 0 }) return null
                val denom = b[0] ?: throw ArithmeticException("Division by zero")
                if (denom.isZero) throw ArithmeticException("Division by zero")
                a.mapValues { it.value / denom }
            }
            is Expr.Pow -> {
                val base = toPolynomial(expr.base, variable) ?: return null
                val exp = (simplify(expr.exponent) as? Expr.Num)?.value ?: return null
                if (!exp.isInteger || exp.isNegative || exp.numerator > BigInteger.fromLong(12L)) return null
                var res = mapOf(0 to Rational.ONE)
                repeat(exp.numerator.intValue(exactRequired = false)) { res = mulPoly(res, base) }
                res
            }
            else -> if (!expr.containsVar(variable) && expr.freeVariables().isEmpty()) {
                return null
            } else null
        } ?: return null

        return raw.filterValues { !it.isZero }.ifEmpty { mapOf(0 to Rational.ZERO) }
    }

    private fun addPoly(a: Map<Int, Rational>, b: Map<Int, Rational>): Map<Int, Rational> {
        val out = a.toMutableMap()
        for ((deg, coeff) in b) {
            out[deg] = (out[deg] ?: Rational.ZERO) + coeff
        }
        return out.filterValues { !it.isZero }.ifEmpty { mapOf(0 to Rational.ZERO) }
    }

    private fun mulPoly(a: Map<Int, Rational>, b: Map<Int, Rational>): Map<Int, Rational> {
        val out = mutableMapOf<Int, Rational>()
        for ((d1, c1) in a) {
            for ((d2, c2) in b) {
                val d = d1 + d2
                out[d] = (out[d] ?: Rational.ZERO) + (c1 * c2)
            }
        }
        return out.filterValues { !it.isZero }.ifEmpty { mapOf(0 to Rational.ZERO) }
    }

    fun fromPolynomial(poly: Map<Int, Rational>, variable: String): Expr {
        val terms = poly.entries
            .filter { !it.value.isZero }
            .sortedByDescending { it.key }
        if (terms.isEmpty()) return Expr.ZERO

        fun makeTerm(deg: Int, coeff: Rational): Expr {
            val mag = coeff.abs()
            val body = when (deg) {
                0 -> Expr.Num(mag)
                1 -> if (mag.isOne) Expr.Var(variable) else Expr.Mul(Expr.Num(mag), Expr.Var(variable))
                else -> {
                    val power = Expr.Pow(Expr.Var(variable), Expr.Num(deg.toLong()))
                    if (mag.isOne) power else Expr.Mul(Expr.Num(mag), power)
                }
            }
            return if (coeff.isNegative) Expr.Neg(body) else body
        }

        var acc = makeTerm(terms.first().key, terms.first().value)
        for (entry in terms.drop(1)) {
            val c = entry.value
            val magTerm = makeTerm(entry.key, c.abs())
            acc = if (c.isNegative) Expr.Sub(acc, magTerm) else Expr.Add(acc, magTerm)
        }
        return acc
    }
}
