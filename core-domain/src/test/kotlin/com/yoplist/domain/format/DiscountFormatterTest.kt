package com.yoplist.domain.format

import com.yoplist.domain.model.ItemDiscount
import com.yoplist.domain.model.Money
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.math.BigDecimal

class DiscountFormatterTest {

    @Test
    fun `formats short labels for all discount types`() {
        assertEquals("-20%", DiscountFormatter.shortLabel(ItemDiscount.Percentage(BigDecimal("20"))))
        assertEquals(
            "-$ 500",
            DiscountFormatter.shortLabel(ItemDiscount.FixedAmount(Money.fromPesos(500), perUnit = false))
        )
        assertEquals(
            "-$ 250 c/u",
            DiscountFormatter.shortLabel(ItemDiscount.FixedAmount(Money.fromPesos(250), perUnit = true))
        )
        assertEquals(
            "-70% 2da u.",
            DiscountFormatter.shortLabel(ItemDiscount.SecondUnitPercentage(BigDecimal("70")))
        )
        assertEquals("2x1", DiscountFormatter.shortLabel(ItemDiscount.TwoForOne))
    }
}
