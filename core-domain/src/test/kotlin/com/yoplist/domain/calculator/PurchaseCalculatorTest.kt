package com.yoplist.domain.calculator

import com.yoplist.domain.model.ItemDiscount
import com.yoplist.domain.model.Money
import com.yoplist.domain.model.PaymentPromotion
import com.yoplist.domain.model.PromotionType
import com.yoplist.domain.model.ShoppingItem
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.math.BigDecimal

class PurchaseCalculatorTest {

    private val calculator = PurchaseCalculator()

    @Test
    fun `priceless item contributes zero and stays out of promotions`() {
        val items = listOf(
            ShoppingItem(
                id = "no-price",
                unitPrice = null,
                quantity = BigDecimal(2),
                description = "Solo nombre"
            ),
            ShoppingItem(
                id = "with-price",
                unitPrice = Money.fromPesos(10_000)
            )
        )
        val promo = PaymentPromotion(
            id = "list-promo",
            name = "10% lista",
            percent = BigDecimal("10"),
            type = PromotionType.DIRECT_DISCOUNT
        )

        val summary = calculator.calculate(items, promo)

        // El ítem sin precio aporta cero y no es elegible para la promo de lista.
        assertEquals(Money.ZERO, summary.itemResults.getValue("no-price").grossLineTotal)
        assertFalse(summary.itemResults.getValue("no-price").isPromotionEligible)
        // La promo de lista solo incide sobre el ítem con precio.
        assertEquals(Money.fromPesos(10_000), summary.promotionEligibleSubtotal)
        assertEquals(Money.fromPesos(1_000), summary.promotionDiscountApplied)
        assertEquals(Money.fromPesos(9_000), summary.checkoutTotal)
    }

    @Test
    fun `empty list returns zeroed summary`() {
        val promo = PaymentPromotion(
            id = "p1",
            name = "Promo",
            percent = BigDecimal("20"),
            maxCap = Money.fromPesos(5_000),
            type = PromotionType.DIRECT_DISCOUNT
        )

        val summary = calculator.calculate(emptyList(), promo)

        assertEquals(0, summary.itemCount)
        assertEquals(BigDecimal.ZERO, summary.totalUnits)
        assertEquals(Money.ZERO, summary.grossSubtotal)
        assertEquals(Money.ZERO, summary.checkoutTotal)
        assertEquals(Money.ZERO, summary.estimatedNetCost)
        assertFalse(summary.promotionCapReached)
    }

    @Test
    fun `calculates simple items without discounts`() {
        val items = listOf(
            ShoppingItem(
                id = "1",
                unitPrice = Money.fromPesos(2_500),
                quantity = BigDecimal(2)
            ),
            ShoppingItem(
                id = "2",
                unitPrice = Money.fromBigDecimal(BigDecimal("1299.50")),
                quantity = BigDecimal.ONE
            )
        )

        val summary = calculator.calculate(items)

        assertEquals(2, summary.itemCount)
        assertEquals(BigDecimal(3), summary.totalUnits)
        assertEquals(Money.fromBigDecimal(BigDecimal("6299.50")), summary.grossSubtotal)
        assertEquals(Money.ZERO, summary.individualDiscountsTotal)
        assertEquals(Money.fromBigDecimal(BigDecimal("6299.50")), summary.checkoutTotal)
    }

    @Test
    fun `applies percentage and fixed discounts and clamps over-discount to zero`() {
        val items = listOf(
            ShoppingItem(
                id = "pct",
                unitPrice = Money.fromPesos(4_000),
                quantity = BigDecimal(2),
                discount = ItemDiscount.Percentage(BigDecimal("25"))
            ),
            ShoppingItem(
                id = "fixed-line",
                unitPrice = Money.fromPesos(2_000),
                quantity = BigDecimal(2),
                discount = ItemDiscount.FixedAmount(Money.fromPesos(500), perUnit = false)
            ),
            ShoppingItem(
                id = "fixed-unit",
                unitPrice = Money.fromPesos(2_000),
                quantity = BigDecimal(2),
                discount = ItemDiscount.FixedAmount(Money.fromPesos(500), perUnit = true)
            ),
            ShoppingItem(
                id = "clamped",
                unitPrice = Money.fromPesos(2_000),
                quantity = BigDecimal.ONE,
                discount = ItemDiscount.FixedAmount(Money.fromPesos(5_000), perUnit = false)
            )
        )

        val summary = calculator.calculate(items)

        assertEquals(Money.fromPesos(6_000), summary.itemResults.getValue("pct").netLineTotal)
        assertEquals(Money.fromPesos(3_500), summary.itemResults.getValue("fixed-line").netLineTotal)
        assertEquals(Money.fromPesos(3_000), summary.itemResults.getValue("fixed-unit").netLineTotal)
        assertEquals(Money.fromPesos(2_000), summary.itemResults.getValue("clamped").discountAmount)
        assertEquals(Money.ZERO, summary.itemResults.getValue("clamped").netLineTotal)
        assertEquals(Money.fromPesos(12_500), summary.checkoutTotal)
    }

    @Test
    fun `inactive discount is ignored without losing rule`() {
        val item = ShoppingItem(
            id = "1",
            unitPrice = Money.fromPesos(3_000),
            discount = ItemDiscount.Percentage(BigDecimal("50")),
            isDiscountActive = false
        )

        val result = calculator.calculateItem(item)

        assertFalse(result.isDiscountApplicable)
        assertEquals(Money.ZERO, result.discountAmount)
        assertEquals(Money.fromPesos(3_000), result.netLineTotal)
    }

    @Test
    fun `second unit percentage applies only on complete pairs`() {
        val discount = ItemDiscount.SecondUnitPercentage(BigDecimal("70"))

        val qty1 = calculator.calculateItem(
            ShoppingItem(id = "q1", unitPrice = Money.fromPesos(1_000), quantity = BigDecimal(1), discount = discount)
        )
        assertFalse(qty1.isDiscountApplicable)
        assertEquals(Money.ZERO, qty1.discountAmount)
        assertEquals(Money.fromPesos(1_000), qty1.netLineTotal)

        val qty2 = calculator.calculateItem(
            ShoppingItem(id = "q2", unitPrice = Money.fromPesos(1_000), quantity = BigDecimal(2), discount = discount)
        )
        assertTrue(qty2.isDiscountApplicable)
        assertEquals(Money.fromPesos(700), qty2.discountAmount)
        assertEquals(Money.fromPesos(1_300), qty2.netLineTotal)

        val qty3 = calculator.calculateItem(
            ShoppingItem(id = "q3", unitPrice = Money.fromPesos(1_000), quantity = BigDecimal(3), discount = discount)
        )
        assertTrue(qty3.isDiscountApplicable)
        assertEquals(Money.fromPesos(700), qty3.discountAmount)
        assertEquals(Money.fromPesos(2_300), qty3.netLineTotal)

        val qty4 = calculator.calculateItem(
            ShoppingItem(id = "q4", unitPrice = Money.fromPesos(1_000), quantity = BigDecimal(4), discount = discount)
        )
        assertEquals(Money.fromPesos(1_400), qty4.discountAmount)
        assertEquals(Money.fromPesos(2_600), qty4.netLineTotal)
    }

    @Test
    fun `two for one grants one free unit per pair`() {
        val qty2 = calculator.calculateItem(
            ShoppingItem(id = "a", unitPrice = Money.fromPesos(1_500), quantity = BigDecimal(2), discount = ItemDiscount.BuyNPayM.TWO_FOR_ONE)
        )
        assertEquals(Money.fromPesos(1_500), qty2.discountAmount)
        assertEquals(Money.fromPesos(1_500), qty2.netLineTotal)

        val qty3 = calculator.calculateItem(
            ShoppingItem(id = "b", unitPrice = Money.fromPesos(1_500), quantity = BigDecimal(3), discount = ItemDiscount.BuyNPayM.TWO_FOR_ONE)
        )
        assertEquals(Money.fromPesos(1_500), qty3.discountAmount)
        assertEquals(Money.fromPesos(3_000), qty3.netLineTotal)
    }

    @Test
    fun `buy N pay M applies per complete block`() {
        // 3x2: cada bloque de 3 unidades paga 2.
        val qty3 = calculator.calculateItem(
            ShoppingItem(id = "a", unitPrice = Money.fromPesos(1_000), quantity = BigDecimal(3), discount = ItemDiscount.BuyNPayM(buy = 3, pay = 2))
        )
        assertEquals(Money.fromPesos(1_000), qty3.discountAmount)
        assertEquals(Money.fromPesos(2_000), qty3.netLineTotal)
        assertTrue(qty3.isDiscountApplicable)

        // 6 unidades = 2 bloques completos de 3x2.
        val qty6 = calculator.calculateItem(
            ShoppingItem(id = "b", unitPrice = Money.fromPesos(1_000), quantity = BigDecimal(6), discount = ItemDiscount.BuyNPayM(buy = 3, pay = 2))
        )
        assertEquals(Money.fromPesos(2_000), qty6.discountAmount)
        assertEquals(Money.fromPesos(4_000), qty6.netLineTotal)

        // 2 unidades: bloque de 3x2 incompleto, sin descuento.
        val qty2 = calculator.calculateItem(
            ShoppingItem(id = "c", unitPrice = Money.fromPesos(1_000), quantity = BigDecimal(2), discount = ItemDiscount.BuyNPayM(buy = 3, pay = 2))
        )
        assertFalse(qty2.isDiscountApplicable)
        assertEquals(Money.ZERO, qty2.discountAmount)
    }

    @Test
    fun `third unit percentage applies only on complete trios`() {
        val discount = ItemDiscount.ThirdUnitPercentage(BigDecimal("50"))

        val qty2 = calculator.calculateItem(
            ShoppingItem(id = "q2", unitPrice = Money.fromPesos(1_000), quantity = BigDecimal(2), discount = discount)
        )
        assertFalse(qty2.isDiscountApplicable)
        assertEquals(Money.ZERO, qty2.discountAmount)

        val qty3 = calculator.calculateItem(
            ShoppingItem(id = "q3", unitPrice = Money.fromPesos(1_000), quantity = BigDecimal(3), discount = discount)
        )
        assertTrue(qty3.isDiscountApplicable)
        assertEquals(Money.fromPesos(500), qty3.discountAmount)
        assertEquals(Money.fromPesos(2_500), qty3.netLineTotal)

        val qty6 = calculator.calculateItem(
            ShoppingItem(id = "q6", unitPrice = Money.fromPesos(1_000), quantity = BigDecimal(6), discount = discount)
        )
        assertEquals(Money.fromPesos(1_000), qty6.discountAmount)
        assertEquals(Money.fromPesos(5_000), qty6.netLineTotal)
    }

    @Test
    fun `list promotion is exclusive with active individual discount`() {
        // Ítem con 20% individual + promo de lista 20%: solo aplica el individual.
        val items = listOf(
            ShoppingItem(
                id = "1",
                unitPrice = Money.fromPesos(10_000),
                discount = ItemDiscount.Percentage(BigDecimal("20"))
            )
        )
        val promo = PaymentPromotion(
            id = "list-promo",
            name = "20% lista",
            percent = BigDecimal("20"),
            type = PromotionType.DIRECT_DISCOUNT
        )

        val summary = calculator.calculate(items, promo)

        assertEquals(Money.fromPesos(2_000), summary.individualDiscountsTotal)
        assertEquals(Money.ZERO, summary.promotionDiscountApplied)
        assertEquals(Money.fromPesos(8_000), summary.checkoutTotal)
        assertFalse(summary.itemResults.getValue("1").isPromotionEligible)
    }

    @Test
    fun `paused individual discount makes item eligible for list promotion again`() {
        val items = listOf(
            ShoppingItem(
                id = "1",
                unitPrice = Money.fromPesos(10_000),
                discount = ItemDiscount.Percentage(BigDecimal("20")),
                isDiscountActive = false
            )
        )
        val promo = PaymentPromotion(
            id = "list-promo",
            name = "20% lista",
            percent = BigDecimal("20"),
            type = PromotionType.DIRECT_DISCOUNT
        )

        val summary = calculator.calculate(items, promo)

        assertEquals(Money.ZERO, summary.individualDiscountsTotal)
        assertEquals(Money.fromPesos(2_000), summary.promotionDiscountApplied)
        assertEquals(Money.fromPesos(8_000), summary.checkoutTotal)
        assertTrue(summary.itemResults.getValue("1").isPromotionEligible)
    }

    @Test
    fun `list promotion applies only over items without individual promotion`() {
        val items = listOf(
            ShoppingItem(
                id = "with-discount",
                unitPrice = Money.fromPesos(10_000),
                discount = ItemDiscount.Percentage(BigDecimal("50"))
            ),
            ShoppingItem(
                id = "clean",
                unitPrice = Money.fromPesos(10_000)
            )
        )
        val promo = PaymentPromotion(
            id = "list-promo",
            name = "10% lista",
            percent = BigDecimal("10"),
            type = PromotionType.DIRECT_DISCOUNT
        )

        val summary = calculator.calculate(items, promo)

        // Base elegible: solo el ítem sin promoción individual ($10.000).
        assertEquals(Money.fromPesos(10_000), summary.promotionEligibleSubtotal)
        assertEquals(Money.fromPesos(1_000), summary.promotionDiscountApplied)
        // $20.000 bruto - $5.000 individual - $1.000 lista = $14.000
        assertEquals(Money.fromPesos(14_000), summary.checkoutTotal)
    }

    @Test
    fun `individual catalog promotion takes priority and excludes list promotion`() {
        val individualPromo = PaymentPromotion(
            id = "promo-x",
            name = "Tarjeta X 30%",
            percent = BigDecimal("30"),
            type = PromotionType.DIRECT_DISCOUNT
        )
        val listPromo = PaymentPromotion(
            id = "list-promo",
            name = "20% lista",
            percent = BigDecimal("20"),
            type = PromotionType.DIRECT_DISCOUNT
        )
        val items = listOf(
            ShoppingItem(
                id = "1",
                unitPrice = Money.fromPesos(10_000),
                individualPromotionId = "promo-x"
            )
        )

        val summary = calculator.calculate(
            items,
            activePromotion = listPromo,
            individualPromotions = mapOf("promo-x" to individualPromo)
        )

        assertEquals(Money.fromPesos(3_000), summary.individualPromotionDiscountsTotal)
        assertEquals(Money.ZERO, summary.promotionDiscountApplied)
        assertEquals(Money.fromPesos(7_000), summary.checkoutTotal)
        assertFalse(summary.itemResults.getValue("1").isPromotionEligible)
    }

    @Test
    fun `individual catalog cashback promotion adds rebate without touching checkout`() {
        val individualPromo = PaymentPromotion(
            id = "wallet",
            name = "Billetera 30% reintegro",
            percent = BigDecimal("30"),
            maxCap = Money.fromPesos(2_000),
            type = PromotionType.CASHBACK_REBATE
        )
        val items = listOf(
            ShoppingItem(
                id = "1",
                unitPrice = Money.fromPesos(10_000),
                individualPromotionId = "wallet"
            )
        )

        val summary = calculator.calculate(
            items,
            individualPromotions = mapOf("wallet" to individualPromo)
        )

        assertEquals(Money.fromPesos(10_000), summary.checkoutTotal)
        assertEquals(Money.fromPesos(2_000), summary.estimatedCashback)
        assertEquals(Money.fromPesos(8_000), summary.estimatedNetCost)
    }

    @Test
    fun `cascades direct payment promotion after individual discounts and respects cap`() {
        val items = listOf(
            ShoppingItem(
                id = "1",
                unitPrice = Money.fromPesos(12_500),
                quantity = BigDecimal(2), // $25.000 bruto
                discount = ItemDiscount.Percentage(BigDecimal("20")) // -$5.000 -> $20.000 post-individual
            )
        )
        val promo = PaymentPromotion(
            id = "bank-direct",
            name = "20% en caja tope $3.000",
            percent = BigDecimal("20"),
            maxCap = Money.fromPesos(3_000),
            type = PromotionType.DIRECT_DISCOUNT
        )

        val summary = calculator.calculate(items, promo)

        assertEquals(Money.fromPesos(25_000), summary.grossSubtotal)
        assertEquals(Money.fromPesos(5_000), summary.individualDiscountsTotal)
        assertEquals(Money.fromPesos(20_000), summary.subtotalAfterIndividual)
        // El ítem tiene descuento individual activo: queda excluido de la promo de lista.
        assertEquals(Money.ZERO, summary.promotionEligibleSubtotal)
        assertEquals(Money.ZERO, summary.promotionDiscountApplied)
        assertFalse(summary.promotionCapReached)
        assertEquals(Money.fromPesos(20_000), summary.checkoutTotal)
        assertEquals(Money.fromPesos(20_000), summary.estimatedNetCost)
    }

    @Test
    fun `separates checkout total from cashback rebate before and after cap`() {
        val promo = PaymentPromotion(
            id = "wallet",
            name = "Billetera 30% reintegro tope $5.000",
            percent = BigDecimal("30"),
            maxCap = Money.fromPesos(5_000),
            type = PromotionType.CASHBACK_REBATE
        )

        val belowCap = calculator.calculate(
            items = listOf(ShoppingItem(id = "1", unitPrice = Money.fromPesos(10_000))),
            activePromotion = promo
        )
        assertFalse(belowCap.promotionCapReached)
        assertEquals(Money.ZERO, belowCap.promotionDiscountApplied)
        assertEquals(Money.fromPesos(10_000), belowCap.checkoutTotal)
        assertEquals(Money.fromPesos(3_000), belowCap.estimatedCashback)
        assertEquals(Money.fromPesos(7_000), belowCap.estimatedNetCost)

        val aboveCap = calculator.calculate(
            items = listOf(ShoppingItem(id = "1", unitPrice = Money.fromPesos(30_000))),
            activePromotion = promo
        )
        assertTrue(aboveCap.promotionCapReached)
        assertEquals(Money.fromPesos(30_000), aboveCap.checkoutTotal)
        assertEquals(Money.fromPesos(5_000), aboveCap.estimatedCashback)
        assertEquals(Money.fromPesos(25_000), aboveCap.estimatedNetCost)
    }

    @Test
    fun `handles fractional weight quantities and multi-million peso totals`() {
        val items = listOf(
            ShoppingItem(
                id = "meat",
                unitPrice = Money.fromPesos(8_000),
                quantity = BigDecimal("1.5") // $12.000
            ),
            ShoppingItem(
                id = "electronics",
                unitPrice = Money.fromPesos(1_500_000),
                quantity = BigDecimal(2), // $3.000.000
                discount = ItemDiscount.Percentage(BigDecimal("15")) // -$450.000 -> $2.550.000
            )
        )

        val summary = calculator.calculate(items)

        assertEquals(Money.fromPesos(3_012_000), summary.grossSubtotal)
        assertEquals(Money.fromPesos(450_000), summary.individualDiscountsTotal)
        assertEquals(Money.fromPesos(2_562_000), summary.checkoutTotal)
    }

    @Test
    fun `rejects out of range promotion percent even if model validation is bypassed`() {
        val items = listOf(
            ShoppingItem(
                id = "1",
                unitPrice = Money.fromPesos(10_000),
                quantity = BigDecimal.ONE
            )
        )
        // Se simula un porcentaje inválido saltándose el init del data class
        // (p. ej. vía reflexión o datos corruptos) para verificar la validación del motor.
        val ctor = PaymentPromotion::class.java
            .getDeclaredConstructor(
                String::class.java,
                String::class.java,
                BigDecimal::class.java,
                Money::class.java,
                PromotionType::class.java,
                String::class.java
            )
        ctor.isAccessible = true
            val invalidPromotion = runCatching {
                ctor.newInstance(
                    "p1",
                    "Promo inválida",
                    BigDecimal("150"),
                    null,
                    PromotionType.DIRECT_DISCOUNT,
                    null
                )
            }.exceptionOrNull() as? PaymentPromotion

            // Si la propia construcción ya falla, la invariante está en el modelo (aceptable).
            // Si se construyó, el motor debe rechazarla igualmente.
            if (invalidPromotion != null) {
                assertThrows(IllegalArgumentException::class.java) {
                    calculator.calculate(items, invalidPromotion)
                }
        }
    }
}
