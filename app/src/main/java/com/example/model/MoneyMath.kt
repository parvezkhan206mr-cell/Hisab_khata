package com.example.model

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Decimal-safe monetary arithmetic helpers using BigDecimal (scale = 2, HALF_UP)
 * so income, expense, wallet, statement, and ledger totals never suffer from
 * IEEE-754 floating-point drift (e.g., 0.1 + 0.2 == 0.30).
 */
object MoneyMath {
    private const val SCALE = 2
    private val ZERO: BigDecimal = BigDecimal.ZERO.setScale(SCALE, RoundingMode.HALF_UP)

    fun fromDouble(value: Double): BigDecimal {
        if (!value.isFinite()) return ZERO
        return BigDecimal.valueOf(value).setScale(SCALE, RoundingMode.HALF_UP)
    }

    fun toDouble(value: BigDecimal): Double =
        value.setScale(SCALE, RoundingMode.HALF_UP).toDouble()

    fun add(a: Double, b: Double): Double =
        toDouble(fromDouble(a).add(fromDouble(b)))

    fun subtract(a: Double, b: Double): Double =
        toDouble(fromDouble(a).subtract(fromDouble(b)))

    fun sum(values: Iterable<Double>): Double {
        var total = ZERO
        for (v in values) {
            total = total.add(fromDouble(v))
        }
        return toDouble(total)
    }

    fun absValue(value: Double): Double =
        toDouble(fromDouble(value).abs())

    fun isZero(value: Double): Boolean =
        fromDouble(value).compareTo(ZERO) == 0

    fun isPositive(value: Double): Boolean =
        fromDouble(value).compareTo(ZERO) > 0

    fun isNegative(value: Double): Boolean =
        fromDouble(value).compareTo(ZERO) < 0

    fun ratio(numerator: Double, denominator: Double): Float {
        val den = fromDouble(denominator)
        if (den.compareTo(ZERO) <= 0) return 0f
        return fromDouble(numerator)
            .divide(den, 6, RoundingMode.HALF_UP)
            .toFloat()
            .coerceIn(0f, 1f)
    }

    fun percentChange(current: Double, previous: Double): Double? {
        val prev = fromDouble(previous)
        if (prev.compareTo(ZERO) <= 0) return null
        val diff = fromDouble(current).subtract(prev)
        return diff
            .multiply(BigDecimal(100))
            .divide(prev, 2, RoundingMode.HALF_UP)
            .toDouble()
    }

    fun divideSafe(amount: Double, divisor: Int): Double {
        if (divisor <= 0) return 0.0
        return fromDouble(amount)
            .divide(BigDecimal(divisor), SCALE, RoundingMode.HALF_UP)
            .toDouble()
    }

    /** Exact mutable accumulator for single-pass aggregation pipelines. */
    class Accumulator {
        private var total: BigDecimal = ZERO

        fun add(amount: Double) {
            total = total.add(fromDouble(amount))
        }

        fun value(): Double = toDouble(total)
    }
}
