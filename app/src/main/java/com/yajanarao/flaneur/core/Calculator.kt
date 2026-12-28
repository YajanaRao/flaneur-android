package com.yajanarao.flaneur.core

import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs

data class CalcResult(
    val value: Double,
    val formatted: String,
    val expression: String,
)

/**
 * Pure recursive-descent arithmetic evaluator — zero reflection, zero eval.
 * Supports `+`, `-`, `*`, `×`, `/`, `÷`, unary signs, parentheses,
 * and percentage idioms like `18% of 2400`, `20% off 1500`, `2400 + 18%`.
 */
object Calculator {
    private val percentOfRegex = Regex(
        """^\s*([+-]?\d+(?:\.\d+)?)\s*%\s+of\s+(.+)$""",
        RegexOption.IGNORE_CASE,
    )

    private val percentOffRegex = Regex(
        """^\s*([+-]?\d+(?:\.\d+)?)\s*%\s+off\s+(.+)$""",
        RegexOption.IGNORE_CASE,
    )

    fun evaluate(query: String): CalcResult? {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return null

        percentOfRegex.matchEntire(trimmed)?.let { m ->
            val pct = m.groupValues[1].toDoubleOrNull() ?: return null
            val rhs = evaluateExpression(m.groupValues[2], requireOperator = false) ?: return null
            val result = (pct / 100.0) * rhs
            return toResult(result, trimmed)
        }

        percentOffRegex.matchEntire(trimmed)?.let { m ->
            val pct = m.groupValues[1].toDoubleOrNull() ?: return null
            val rhs = evaluateExpression(m.groupValues[2], requireOperator = false) ?: return null
            val result = rhs * (1.0 - pct / 100.0)
            return toResult(result, trimmed)
        }

        val value = evaluateExpression(trimmed, requireOperator = true) ?: return null
        return toResult(value, trimmed)
    }

    private fun evaluateExpression(input: String, requireOperator: Boolean): Double? {
        val normalized = input
            .replace('×', '*')
            .replace('÷', '/')
            .replace('−', '-')
            .trim()
        if (normalized.isEmpty()) return null
        val parser = Parser(normalized)
        val value = parser.parseExpression() ?: return null
        parser.skipWhitespace()
        if (!parser.isAtEnd) return null
        if (requireOperator && !parser.sawOperator) return null
        if (!value.isFinite()) return null
        return value
    }

    private fun toResult(value: Double, expression: String): CalcResult? {
        if (!value.isFinite()) return null
        val cleaned = if (abs(value) < 1e-12) 0.0 else value
        val formatted = formatNumber(cleaned)
        return CalcResult(value = cleaned, formatted = formatted, expression = expression)
    }

    private fun formatNumber(value: Double): String {
        val bd = BigDecimal.valueOf(value)
            .setScale(6, RoundingMode.HALF_UP)
            .stripTrailingZeros()
        return if (bd.compareTo(BigDecimal.ZERO) == 0) "0" else bd.toPlainString()
    }

    private class Parser(private val src: String) {
        private var pos = 0
        var sawOperator = false
            private set

        val isAtEnd: Boolean
            get() = pos >= src.length

        fun skipWhitespace() {
            while (pos < src.length && src[pos].isWhitespace()) {
                pos++
            }
        }

        fun parseExpression(): Double? {
            var left = parseTerm() ?: return null
            while (true) {
                skipWhitespace()
                if (isAtEnd) break
                val op = src[pos]
                if (op != '+' && op != '-') break
                pos++
                sawOperator = true
                val rhsTerm = parseTermWithPercentFlag() ?: return null
                val right = if (rhsTerm.isPercent) left * (rhsTerm.value / 100.0) else rhsTerm.value
                left = if (op == '+') left + right else left - right
                if (!left.isFinite()) return null
            }
            return left
        }

        private data class TermResult(val value: Double, val isPercent: Boolean)

        private fun parseTerm(): Double? {
            val first = parseTermWithPercentFlag() ?: return null
            return if (first.isPercent) first.value / 100.0 else first.value
        }

        private fun parseTermWithPercentFlag(): TermResult? {
            val first = parseUnary() ?: return null
            var left = first.value
            var pendingPercent = first.isPercent
            var combined = false

            while (true) {
                skipWhitespace()
                if (isAtEnd) break
                val op = src[pos]
                if (op != '*' && op != '/') break
                if (pendingPercent) {
                    left /= 100.0
                    pendingPercent = false
                }
                pos++
                sawOperator = true
                combined = true
                val rhs = parseUnary() ?: return null
                val right = if (rhs.isPercent) rhs.value / 100.0 else rhs.value
                left = if (op == '*') {
                    left * right
                } else {
                    if (right == 0.0) return null
                    left / right
                }
                if (!left.isFinite()) return null
            }
            return TermResult(left, pendingPercent && !combined)
        }

        private fun parseUnary(): TermResult? {
            skipWhitespace()
            if (isAtEnd) return null
            return when (src[pos]) {
                '+' -> {
                    pos++
                    parseUnary()
                }
                '-' -> {
                    pos++
                    val inner = parseUnary() ?: return null
                    TermResult(-inner.value, inner.isPercent)
                }
                else -> parsePrimary()
            }
        }

        private fun parsePrimary(): TermResult? {
            skipWhitespace()
            if (isAtEnd) return null
            if (src[pos] == '(') {
                pos++
                val inner = parseExpression() ?: return null
                skipWhitespace()
                if (isAtEnd || src[pos] != ')') return null
                pos++
                skipWhitespace()
                val isPct = if (!isAtEnd && src[pos] == '%') {
                    pos++
                    sawOperator = true
                    true
                } else {
                    false
                }
                return TermResult(inner, isPct)
            }
            return parseNumber()
        }

        private fun parseNumber(): TermResult? {
            skipWhitespace()
            val start = pos
            var hasDigit = false
            var hasDot = false
            while (pos < src.length) {
                val c = src[pos]
                when {
                    c.isDigit() -> {
                        hasDigit = true
                        pos++
                    }
                    c == '.' && !hasDot -> {
                        hasDot = true
                        pos++
                    }
                    else -> break
                }
            }
            if (!hasDigit) return null
            val number = src.substring(start, pos).toDoubleOrNull() ?: return null
            skipWhitespace()
            val isPct = if (!isAtEnd && src[pos] == '%') {
                pos++
                sawOperator = true
                true
            } else {
                false
            }
            return TermResult(number, isPct)
        }
    }
}
