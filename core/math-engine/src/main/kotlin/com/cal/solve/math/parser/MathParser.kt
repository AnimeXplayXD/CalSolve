package com.cal.solve.math.parser

import com.cal.solve.math.model.Expr
import com.cal.solve.math.model.MathParseException
import com.cal.solve.math.model.Rational

/**
 * Safe recursive-descent tokenizer and parser for CalSolve.
 * Never uses `eval()`, JavaScript engines, or reflection.
 */
object MathParser {

    private sealed interface Token {
        data class NumberTok(val raw: String) : Token
        data class IdentTok(val value: String) : Token
        data class OpTok(val op: Char) : Token // + - * / ^ = ! %
        data object LParen : Token
        data object RParen : Token
        data object Comma : Token
        data object Underscore : Token
        data object EOF : Token
    }

    fun parse(input: String): Expr {
        val normalized = normalizeInput(input)
        if (normalized.isBlank()) {
            throw MathParseException("Expression is empty.")
        }

        // Check shorthand calculus prefix forms before generic tokenization.
        parseCalculusShorthand(normalized)?.let { return it }

        val tokens = tokenize(normalized)
        val cursor = Cursor(tokens)
        val expr = cursor.parseEquation()
        if (cursor.peek() != Token.EOF) {
            throw MathParseException("Unexpected token near '${formatToken(cursor.peek())}' in '$input'.")
        }
        return expr
    }

    private fun normalizeInput(raw: String): String = raw.trim()
        .replace('×', '*')
        .replace('·', '*')
        .replace('÷', '/')
        .replace('−', '-')
        .replace('–', '-')
        .replace("π", "pi")
        .replace("√", "sqrt")
        .replace("²", "^2")
        .replace("³", "^3")
        .replace('∫', '∫') // preserve integral glyph for shorthand handler
        .replace("\\left", "")
        .replace("\\right", "")
        .replace("\\cdot", "*")
        .replace("\\times", "*")
        .replace("\\div", "/")
        .replace("\\pi", "pi")
        .replace("\\,", " ")

    private fun parseCalculusShorthand(s: String): Expr? {
        // e.g. d/dx(x^3 + 2x) or d/dt (sin(t))
        val derivRegex = Regex("""^d\s*/\s*d([a-zA-Z])\s*\((.+)\)$""")
        derivRegex.matchEntire(s)?.let { m ->
            val v = m.groupValues[1]
            val body = parse(m.groupValues[2])
            return Expr.DerivativeExpr(body, v)
        }

        // e.g. ∫_0^2 x^2 dx  or  ∫ x^2 dx
        val defIntGlyph = Regex("""^∫\s*_\s*\{?([^}\s^]+)\}?\s*\^\s*\{?([^}\s]+)\}?\s+(.+?)\s*d([a-zA-Z])$""")
        defIntGlyph.matchEntire(s)?.let { m ->
            val lower = parse(m.groupValues[1])
            val upper = parse(m.groupValues[2])
            val body = parse(m.groupValues[3])
            return Expr.IntegralExpr(body, m.groupValues[4], lower, upper)
        }
        val indefIntGlyph = Regex("""^∫\s*(.+?)\s*d([a-zA-Z])$""")
        indefIntGlyph.matchEntire(s)?.let { m ->
            val body = parse(m.groupValues[1])
            return Expr.IntegralExpr(body, m.groupValues[2])
        }
        return null
    }

    private fun tokenize(s: String): List<Token> {
        val out = mutableListOf<Token>()
        var i = 0
        while (i < s.length) {
            val ch = s[i]
            when {
                ch.isWhitespace() -> i++
                ch.isDigit() || (ch == '.' && i + 1 < s.length && s[i + 1].isDigit()) -> {
                    val start = i
                    var seenDot = false
                    while (i < s.length && (s[i].isDigit() || (!seenDot && s[i] == '.'))) {
                        if (s[i] == '.') seenDot = true
                        i++
                    }
                    // Handle scientific notation like 1e-5 or 2.5E3 only when followed by digit or sign+digit
                    if (i < s.length && (s[i] == 'e' || s[i] == 'E')) {
                        val look = i + 1
                        val hasExp = (look < s.length && s[look].isDigit()) ||
                            (look + 1 < s.length && (s[look] == '+' || s[look] == '-') && s[look + 1].isDigit())
                        if (hasExp) {
                            i++
                            if (s[i] == '+' || s[i] == '-') i++
                            while (i < s.length && s[i].isDigit()) i++
                        }
                    }
                    out += Token.NumberTok(s.substring(start, i))
                }
                ch.isLetter() -> {
                    val start = i
                    while (i < s.length && s[i].isLetterOrDigit()) i++
                    val word = s.substring(start, i)
                    out += splitIdentifierIfNeeded(word)
                }
                ch == '+' || ch == '-' || ch == '*' || ch == '/' || ch == '^' || ch == '=' || ch == '!' || ch == '%' -> {
                    out += Token.OpTok(ch)
                    i++
                }
                ch == '(' || ch == '[' -> {
                    out += Token.LParen
                    i++
                }
                ch == ')' || ch == ']' -> {
                    out += Token.RParen
                    i++
                }
                ch == ',' -> {
                    out += Token.Comma
                    i++
                }
                ch == '_' -> {
                    out += Token.Underscore
                    i++
                }
                else -> throw MathParseException("Unsupported character '$ch' in expression.")
            }
        }
        out += Token.EOF
        return out
    }

    /**
     * Recognizes known keywords/functions cleanly, and splits glued implicit products like
     * `xsin` -> `x`, `sin` or `xe` -> `x`, `e` or `xy` -> `x`, `y`.
     */
    private fun splitIdentifierIfNeeded(word: String): List<Token> {
        val lower = word.lowercase()
        val knownKeywords = setOf(
            "pi", "of", "diff", "int", "integrate", "d",
            "sin", "cos", "tan", "sec", "csc", "cot",
            "asin", "acos", "atan", "arcsin", "arccos", "arctan",
            "ln", "log", "log10", "sqrt", "cbrt", "abs", "exp",
        )
        if (lower in knownKeywords || word.length == 1) {
            return listOf(Token.IdentTok(canonicalFuncAlias(lower)))
        }
        // Try splitting prefix single-letter variable + known keyword (e.g., `xsin` -> `x`, `sin`, `xe` -> `x`, `e`).
        for (splitAt in 1 until word.length) {
            val suffix = lower.substring(splitAt)
            if (suffix in knownKeywords || suffix == "e") {
                val head = word.substring(0, splitAt).map { Token.IdentTok(it.toString()) }
                return head + Token.IdentTok(canonicalFuncAlias(suffix))
            }
        }
        return word.map { Token.IdentTok(it.toString()) }
    }

    private fun canonicalFuncAlias(name: String): String = when (name) {
        "arcsin" -> "asin"
        "arccos" -> "acos"
        "arctan" -> "atan"
        else -> name
    }

    private fun formatToken(tok: Token): String = when (tok) {
        is Token.NumberTok -> tok.raw
        is Token.IdentTok -> tok.value
        is Token.OpTok -> tok.op.toString()
        Token.LParen -> "("
        Token.RParen -> ")"
        Token.Comma -> ","
        Token.Underscore -> "_"
        Token.EOF -> "end of input"
    }

    private class Cursor(private val tokens: List<Token>) {
        private var pos = 0

        fun peek(offset: Int = 0): Token = tokens.getOrElse(pos + offset) { Token.EOF }
        fun next(): Token = tokens.getOrElse(pos++) { Token.EOF }

        fun parseEquation(): Expr {
            val left = parseAddSub()
            if (peek() == Token.OpTok('=')) {
                next()
                val right = parseAddSub()
                return Expr.Equation(left, right)
            }
            return left
        }

        private fun parseAddSub(): Expr {
            var left = parseMulDiv()
            while (true) {
                val tok = peek()
                if (tok == Token.OpTok('+')) {
                    next()
                    val right = parseMulDiv()
                    // Support "150 + 18%" -> 150 + 18% of 150 in PercentageSolver when right is Expr.Percent
                    left = Expr.Add(left, right)
                } else if (tok == Token.OpTok('-')) {
                    next()
                    val right = parseMulDiv()
                    left = Expr.Sub(left, right)
                } else {
                    break
                }
            }
            return left
        }

        private fun parseMulDiv(): Expr {
            var left = parseUnary()
            while (true) {
                val tok = peek()
                when {
                    tok == Token.OpTok('*') -> {
                        next()
                        left = Expr.Mul(left, parseUnary())
                    }
                    tok == Token.OpTok('/') -> {
                        next()
                        left = Expr.Div(left, parseUnary())
                    }
                    isImplicitMulStart(tok) -> {
                        left = Expr.Mul(left, parsePower())
                    }
                    else -> return left
                }
            }
        }

        private fun isImplicitMulStart(tok: Token): Boolean = when (tok) {
            Token.LParen, is Token.IdentTok -> !(tok is Token.IdentTok && tok.value == "of")
            is Token.NumberTok -> true
            else -> false
        }

        private fun parseUnary(): Expr {
            val tok = peek()
            if (tok == Token.OpTok('-')) {
                next()
                return Expr.Neg(parseUnary())
            }
            if (tok == Token.OpTok('+')) {
                next()
                return parseUnary()
            }
            return parsePower()
        }

        private fun parsePower(): Expr {
            var base = parsePostfix()
            if (peek() == Token.OpTok('^')) {
                next()
                val exponent = parseUnary() // right-associative, supports 2^-3 and x^2^3
                base = Expr.Pow(base, exponent)
            }
            return base
        }

        private fun parsePostfix(): Expr {
            var expr = parsePrimary()
            while (true) {
                when (peek()) {
                    Token.OpTok('!') -> {
                        next()
                        expr = Expr.Factorial(expr)
                    }
                    Token.OpTok('%') -> {
                        next()
                        val pctExpr = Expr.Percent(expr)
                        // Check for "20% of 450"
                        val nextTok = peek()
                        if (nextTok is Token.IdentTok && nextTok.value == "of") {
                            next()
                            val target = parseMulDiv()
                            expr = Expr.PercentOf(expr, target)
                        } else {
                            expr = pctExpr
                        }
                    }
                    else -> break
                }
            }
            return expr
        }

        private fun parsePrimary(): Expr {
            return when (val tok = next()) {
                is Token.NumberTok -> Expr.Num(Rational.fromDecimal(tok.raw))
                Token.LParen -> {
                    val inner = parseAddSub()
                    if (next() != Token.RParen) {
                        throw MathParseException("Missing closing parenthesis ')'.")
                    }
                    inner
                }
                is Token.IdentTok -> parseIdent(tok.value)
                else -> throw MathParseException("Expected a number, variable, or function near '${formatToken(tok)}'.")
            }
        }

        private fun parseIdent(name: String): Expr {
            when (name) {
                "pi", "e" -> return Expr.Const(name)
                "diff" -> {
                    expectLParen("diff")
                    val body = parseAddSub()
                    var variable = "x"
                    if (peek() == Token.Comma) {
                        next()
                        val vTok = next()
                        variable = (vTok as? Token.IdentTok)?.value
                            ?: throw MathParseException("Expected differentiation variable after comma.")
                    }
                    expectRParen("diff")
                    return Expr.DerivativeExpr(body, variable)
                }
                "int", "integrate" -> {
                    expectLParen(name)
                    val body = parseAddSub()
                    var variable = "x"
                    var lower: Expr? = null
                    var upper: Expr? = null
                    if (peek() == Token.Comma) {
                        next()
                        val vTok = next()
                        variable = (vTok as? Token.IdentTok)?.value
                            ?: throw MathParseException("Expected integration variable after comma.")
                    }
                    if (peek() == Token.Comma) {
                        next()
                        lower = parseAddSub()
                        if (next() != Token.Comma) {
                            throw MathParseException("Definite integral requires both lower and upper bounds.")
                        }
                        upper = parseAddSub()
                    }
                    expectRParen(name)
                    return Expr.IntegralExpr(body, variable, lower, upper)
                }
                in Expr.SCIENTIFIC_FUNCTIONS -> {
                    if (peek() == Token.LParen) {
                        next()
                        val arg = parseAddSub()
                        expectRParen(name)
                        return Expr.Func(name, arg)
                    }
                    // Allow concise call like `sin x` or `sqrt 9`
                    val arg = parsePower()
                    return Expr.Func(name, arg)
                }
                else -> return Expr.Var(name)
            }
        }

        private fun expectLParen(fn: String) {
            if (next() != Token.LParen) throw MathParseException("Expected '(' after '$fn'.")
        }

        private fun expectRParen(fn: String) {
            if (next() != Token.RParen) throw MathParseException("Expected ')' to close '$fn(...)'.")
        }
    }
}
