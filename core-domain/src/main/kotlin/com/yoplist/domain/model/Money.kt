package com.yoplist.domain.model

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Representación monetaria exacta en centavos para evitar errores de punto flotante.
 */
@JvmInline
value class Money(val cents: Long) : Comparable<Money> {

    operator fun plus(other: Money): Money =
        Money(Math.addExact(cents, other.cents))

    operator fun minus(other: Money): Money =
        Money(Math.subtractExact(cents, other.cents))

    operator fun times(factor: Int): Money =
        Money(Math.multiplyExact(cents, factor.toLong()))

    operator fun times(factor: BigDecimal): Money {
        val scaled = BigDecimal.valueOf(cents)
            .multiply(factor)
            .setScale(0, RoundingMode.HALF_UP)
        return Money(scaled.longValueExact())
    }

    /**
     * Calcula el [percent] % sobre este importe con redondeo financiero HALF_UP.
     */
    fun percentage(percent: BigDecimal): Money {
        require(percent >= BigDecimal.ZERO) { "El porcentaje no puede ser negativo: $percent" }
        val raw = BigDecimal.valueOf(cents)
            .multiply(percent)
            .divide(ONE_HUNDRED, 0, RoundingMode.HALF_UP)
        return Money(raw.longValueExact())
    }

    fun coerceAtMost(maximum: Money): Money =
        if (cents > maximum.cents) maximum else this

    fun coerceAtLeastZero(): Money =
        if (cents < 0L) ZERO else this

    fun toBigDecimal(): BigDecimal = BigDecimal.valueOf(cents, 2)

    override fun compareTo(other: Money): Int = cents.compareTo(other.cents)

    companion object {
        val ZERO = Money(0L)
        private val ONE_HUNDRED = BigDecimal(100)

        fun fromPesos(pesos: Long): Money =
            Money(Math.multiplyExact(pesos, 100L))

        fun fromBigDecimal(amount: BigDecimal): Money {
            val scaledCents = amount
                .setScale(2, RoundingMode.HALF_UP)
                .movePointRight(2)
                .longValueExact()
            return Money(scaledCents)
        }
    }
}
