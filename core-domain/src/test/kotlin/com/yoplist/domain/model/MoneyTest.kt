package com.yoplist.domain.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import java.math.BigDecimal

class MoneyTest {

    @Test
    fun `creates money from pesos and big decimal with half up rounding`() {
        assertEquals(125_000L, Money.fromPesos(1_250).cents)
        assertEquals(129_990L, Money.fromBigDecimal(BigDecimal("1299.90")).cents)
        assertEquals(1_006L, Money.fromBigDecimal(BigDecimal("10.055")).cents)
    }

    @Test
    fun `calculates percentage with financial rounding`() {
        val price = Money.fromBigDecimal(BigDecimal("100.01"))
        // 100.01 * 15% = 15.0015 -> 15.00 (1500 cents)
        assertEquals(Money(1_500L), price.percentage(BigDecimal("15")))

        val halfCentCase = Money(105L) // $1.05
        // 1.05 * 50% = 0.525 -> 0.53 (53 cents)
        assertEquals(Money(53L), halfCentCase.percentage(BigDecimal("50")))
    }

    @Test
    fun `rejects negative percentage`() {
        assertThrows(IllegalArgumentException::class.java) {
            Money.fromPesos(100).percentage(BigDecimal("-5"))
        }
    }
}
