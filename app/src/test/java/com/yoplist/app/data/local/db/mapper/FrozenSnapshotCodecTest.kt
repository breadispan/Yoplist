package com.yoplist.app.data.local.db.mapper

import com.yoplist.domain.calculator.PurchaseCalculator
import com.yoplist.domain.model.ItemDiscount
import com.yoplist.domain.model.Money
import com.yoplist.domain.model.PaymentPromotion
import com.yoplist.domain.model.PromotionType
import com.yoplist.domain.model.ShoppingItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

class FrozenSnapshotCodecTest {

    @Test
    fun `encodes and decodes promotion and summary snapshot accurately`() {
        val promo = PaymentPromotion(
            id = "p1",
            name = "Billetera 30%",
            percent = BigDecimal("30"),
            maxCap = Money.fromPesos(5_000),
            type = PromotionType.CASHBACK_REBATE,
            conditions = "Solo viernes"
        )
        val items = listOf(
            ShoppingItem(
                id = "i1",
                unitPrice = Money.fromPesos(10_000),
                quantity = BigDecimal(2),
                discount = ItemDiscount.Percentage(BigDecimal("10"))
            )
        )
        val summary = PurchaseCalculator().calculate(items, promo)

        val encodedPromo = FrozenSnapshotCodec.encodePromotion(promo)
        val decodedPromo = FrozenSnapshotCodec.decodePromotion(encodedPromo)
        assertEquals(promo, decodedPromo)

        val encodedSummary = FrozenSnapshotCodec.encodeSummary(summary, promo)
        val decodedSummary = FrozenSnapshotCodec.decodeSummary(encodedSummary)

        assertNotNull(decodedSummary)
        assertEquals(Money.fromPesos(20_000), decodedSummary!!.grossSubtotal)
        assertEquals(Money.fromPesos(2_000), decodedSummary.individualDiscountsTotal)
        // El ítem tiene descuento individual activo: queda excluido de la promo
        // de lista, por lo que el reintegro ya no aplica sobre él.
        assertEquals(Money.ZERO, decodedSummary.promotionEligibleSubtotal)
        assertEquals(Money.fromPesos(18_000), decodedSummary.checkoutTotal)
        assertEquals(Money.ZERO, decodedSummary.estimatedCashback)
        assertFalse(decodedSummary.promotionCapReached)
        assertEquals(Money.fromPesos(18_000), decodedSummary.estimatedNetCost)
        assertEquals("Billetera 30%", decodedSummary.promotionName)
    }
}
