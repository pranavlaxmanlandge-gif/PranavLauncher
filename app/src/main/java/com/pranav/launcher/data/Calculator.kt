package com.pranav.launcher.data

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.pow

/**
 * Pure Kotlin recursive-descent arithmetic evaluator for instant inline search calculations.
 * Completely offline with zero reflection or script engines.
 */
object Calculator {

    private val allowedChars = Regex("^[0-9+\\-*/×÷%^().\\s,]+$")
    private val hasOperatorOrParen = Regex("[+\\-*/×÷%^()]")

    fun evaluate(rawInput: String): String? {
        val trimmed = rawInput.trim()
        if (trimmed.length < 2) return null
        if (!allowedChars.matches(trimmed)) return null
        if (!hasOperatorOrParen.containsMatchIn(trimmed)) return null
        if (trimmed.none { it.isDigit() }) return null

        val normalized = trimmed
            .replace(",", "")
            .replace('×', '*')
            .replace('÷', '/')
            .replace(" ", "")

        // Avoid showing a redundant result for something like "-5" or "5."
        if (normalized.matches(Regex("^[+\\-]?[0-9]+\\.?$"))) return null

        val value = runCatching { Parser(normalized).parse() }.getOrNull() ?: return null
        if (value.isNaN() || value.isInfinite()) return null

        return formatNumber(value)
    }

    private fun formatNumber(value: Double): String {
        val clean = if (abs(value) < 1e-12) 0.0 else value
        val symbols = DecimalFormatSymbols(Locale.US)
        return if (clean == floor(clean) && abs(clean) < 1e15) {
            DecimalFormat("#,##0", symbols).format(clean.toLong())
        } else {
            DecimalFormat("#,##0.########", symbols).format(clean)
        }
    }

    private class Parser(private val expr: String) {
        private var pos = 0

        fun parse(): Double {
            val result = parseAddSub()
            if (pos != expr.length) {
                throw IllegalArgumentException("Unexpected char at $pos")
            }
            return result
        }

        private fun parseAddSub(): Double {
            var left = parseMulDiv()
            while (pos < expr.length) {
                when (expr[pos]) {
                    '+' -> {
                        pos++
                        left += parseMulDiv()
                    }
                    '-' -> {
                        pos++
                        left -= parseMulDiv()
                    }
                    else -> break
                }
            }
            return left
        }

        private fun parseMulDiv(): Double {
            var left = parsePower()
            while (pos < expr.length) {
                when (expr[pos]) {
                    '*' -> {
                        pos++
                        left *= parsePower()
                    }
                    '/' -> {
                        pos++
                        val divisor = parsePower()
                        if (divisor == 0.0) throw ArithmeticException("Division by zero")
                        left /= divisor
                    }
                    else -> break
                }
            }
            return left
        }

        private fun parsePower(): Double {
            val base = parseUnary()
            return if (pos < expr.length && expr[pos] == '^') {
                pos++
                base.pow(parsePower())
            } else {
                base
            }
        }

        private fun parseUnary(): Double {
            if (pos < expr.length) {
                when (expr[pos]) {
                    '+' -> {
                        pos++
                        return parseUnary()
                    }
                    '-' -> {
                        pos++
                        return -parseUnary()
                    }
                }
            }
            return parsePostfix()
        }

        private fun parsePostfix(): Double {
            var value = parsePrimary()
            while (pos < expr.length && expr[pos] == '%') {
                pos++
                value /= 100.0
            }
            return value
        }

        private fun parsePrimary(): Double {
            if (pos >= expr.length) throw IllegalArgumentException("Unexpected end")
            return when (expr[pos]) {
                '(' -> {
                    pos++
                    val value = parseAddSub()
                    if (pos >= expr.length || expr[pos] != ')') {
                        throw IllegalArgumentException("Missing closing parenthesis")
                    }
                    pos++
                    value
                }
                else -> parseNumber()
            }
        }

        private fun parseNumber(): Double {
            val start = pos
            var hasDot = false
            while (pos < expr.length) {
                val ch = expr[pos]
                if (ch.isDigit()) {
                    pos++
                } else if (ch == '.' && !hasDot) {
                    hasDot = true
                    pos++
                } else {
                    break
                }
            }
            if (pos == start) throw IllegalArgumentException("Expected number at $pos")
            return expr.substring(start, pos).toDouble()
        }
    }
}
