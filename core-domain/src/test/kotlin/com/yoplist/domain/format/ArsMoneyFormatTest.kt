package com.yoplist.domain.format

import com.yoplist.domain.model.Money
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.math.BigDecimal

class ArsMoneyFormatTest {

    @Test
    fun `parses argentine formats and valid dot decimal inputs`() {
        assertEquals(Money.fromPesos(1_250), ArsAmountParser.parsePositiveOrNull("1250"))
        assertEquals(Money.fromPesos(1_250), ArsAmountParser.parsePositiveOrNull("1.250"))
        assertEquals(Money.fromPesos(1_250_000), ArsAmountParser.parsePositiveOrNull("1.250.000"))
        assertEquals(
            Money.fromBigDecimal(BigDecimal("1250.50")),
            ArsAmountParser.parsePositiveOrNull("1250,50")
        )
        assertEquals(
            Money.fromBigDecimal(BigDecimal("1250.50")),
            ArsAmountParser.parsePositiveOrNull("$ 1.250,50")
        )
        assertEquals(
            Money.fromBigDecimal(BigDecimal("1299.90")),
            ArsAmountParser.parsePositiveOrNull("1299.90")
        )
        assertEquals(
            Money.fromBigDecimal(BigDecimal("0.50")),
            ArsAmountParser.parsePositiveOrNull(",50")
        )
    }

    @Test
    fun `rejects empty zero negative and malformed amounts`() {
        assertNull(ArsAmountParser.parsePositiveOrNull(""))
        assertNull(ArsAmountParser.parsePositiveOrNull("   "))
        assertNull(ArsAmountParser.parsePositiveOrNull("0"))
        assertNull(ArsAmountParser.parsePositiveOrNull("0,00"))
        assertNull(ArsAmountParser.parsePositiveOrNull("-150"))
        assertNull(ArsAmountParser.parsePositiveOrNull("abc"))
        assertNull(ArsAmountParser.parsePositiveOrNull("1.23.45"))
        assertNull(ArsAmountParser.parsePositiveOrNull("12,34,56"))
    }

    @Test
    fun `formats argentine pesos deterministically`() {
        assertEquals("$ 0", ArsMoneyFormatter.format(Money.ZERO))
        assertEquals("$ 1.250", ArsMoneyFormatter.format(Money.fromPesos(1_250)))
        assertEquals(
            "$ 1.250,00",
            ArsMoneyFormatter.format(Money.fromPesos(1_250), alwaysShowDecimals = true)
        )
        assertEquals(
            "$ 1.250,50",
            ArsMoneyFormatter.format(Money.fromBigDecimal(BigDecimal("1250.50")))
        )
        assertEquals("$ 2.500.000", ArsMoneyFormatter.format(Money.fromPesos(2_500_000)))
        assertEquals("-$ 500", ArsMoneyFormatter.format(Money(-50_000L)))
    }
}
