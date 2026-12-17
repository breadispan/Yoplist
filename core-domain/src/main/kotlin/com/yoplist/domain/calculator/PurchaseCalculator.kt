package com.yoplist.domain.calculator

import com.yoplist.domain.model.ItemCalculationResult
import com.yoplist.domain.model.ItemDiscount
import com.yoplist.domain.model.Money
import com.yoplist.domain.model.PaymentPromotion
import com.yoplist.domain.model.PromotionType
import com.yoplist.domain.model.PurchaseSummary
import com.yoplist.domain.model.ShoppingItem
import java.math.BigDecimal

/**
 * Motor financiero puro de Yoplist.
 *
 * Aplica los descuentos en cascada:
 * 1. Subtotal bruto de cada ítem (precio unitario × cantidad).
 * 2. Descuento individual del ítem (si está activo y cumple condiciones).
 * 3. Promoción general del medio de pago sobre el subtotal posterior a descuentos individuales,
 *    diferenciando descuento directo en caja de reintegro posterior con tope.
 */
class PurchaseCalculator {

    fun calculateItem(item: ShoppingItem): ItemCalculationResult {
        val grossLine = item.unitPrice * item.quantity
        val discount = item.discount

        if (discount == null || !item.isDiscountActive) {
            return ItemCalculationResult(
                itemId = item.id,
                grossLineTotal = grossLine,
                discountAmount = Money.ZERO,
                netLineTotal = grossLine,
                isDiscountApplicable = false
            )
        }

        val (rawDiscount, applicable) = when (discount) {
            is ItemDiscount.Percentage ->
                grossLine.percentage(discount.percent) to true

            is ItemDiscount.FixedAmount -> {
                val fixed = if (discount.perUnit) discount.amount * item.quantity else discount.amount
                fixed to true
            }

            is ItemDiscount.SecondUnitPercentage ->
                calculatePairedSecondUnitDiscount(item.unitPrice, item.quantity, discount.percent)

            ItemDiscount.TwoForOne ->
                calculatePairedSecondUnitDiscount(item.unitPrice, item.quantity, ONE_HUNDRED)
        }

        val clampedDiscount = rawDiscount.coerceAtMost(grossLine).coerceAtLeastZero()
        return ItemCalculationResult(
            itemId = item.id,
            grossLineTotal = grossLine,
            discountAmount = clampedDiscount,
            netLineTotal = grossLine - clampedDiscount,
            isDiscountApplicable = applicable
        )
    }

    fun calculate(
        items: List<ShoppingItem>,
        activePromotion: PaymentPromotion? = null
    ): PurchaseSummary {
        var totalUnits = BigDecimal.ZERO
        var grossSubtotal = Money.ZERO
        var individualDiscountsTotal = Money.ZERO
        val itemResults = LinkedHashMap<String, ItemCalculationResult>(items.size)

        for (item in items) {
            val result = calculateItem(item)
            itemResults[item.id] = result
            totalUnits = totalUnits.add(item.quantity)
            grossSubtotal += result.grossLineTotal
            individualDiscountsTotal += result.discountAmount
        }

        val subtotalAfterIndividual = grossSubtotal - individualDiscountsTotal

        if (activePromotion == null || subtotalAfterIndividual <= Money.ZERO) {
            return PurchaseSummary(
                itemCount = items.size,
                totalUnits = totalUnits,
                grossSubtotal = grossSubtotal,
                individualDiscountsTotal = individualDiscountsTotal,
                subtotalAfterIndividual = subtotalAfterIndividual,
                promotionDiscountApplied = Money.ZERO,
                estimatedCashback = Money.ZERO,
                promotionCapReached = false,
                checkoutTotal = subtotalAfterIndividual,
                estimatedNetCost = subtotalAfterIndividual,
                itemResults = itemResults
            )
        }

        val rawBenefit = subtotalAfterIndividual.percentage(activePromotion.percent)
        val maxCap = activePromotion.maxCap
        val capReached = maxCap != null && rawBenefit >= maxCap && rawBenefit > Money.ZERO
        val effectiveBenefit = (maxCap?.let { rawBenefit.coerceAtMost(it) } ?: rawBenefit)
            .coerceAtMost(subtotalAfterIndividual)

        val (directDiscount, cashback) = when (activePromotion.type) {
            PromotionType.DIRECT_DISCOUNT -> effectiveBenefit to Money.ZERO
            PromotionType.CASHBACK_REBATE -> Money.ZERO to effectiveBenefit
        }

        val checkoutTotal = subtotalAfterIndividual - directDiscount
        val estimatedNetCost = checkoutTotal - cashback

        return PurchaseSummary(
            itemCount = items.size,
            totalUnits = totalUnits,
            grossSubtotal = grossSubtotal,
            individualDiscountsTotal = individualDiscountsTotal,
            subtotalAfterIndividual = subtotalAfterIndividual,
            promotionDiscountApplied = directDiscount,
            estimatedCashback = cashback,
            promotionCapReached = capReached,
            checkoutTotal = checkoutTotal,
            estimatedNetCost = estimatedNetCost,
            itemResults = itemResults
        )
    }

    private fun calculatePairedSecondUnitDiscount(
        unitPrice: Money,
        quantity: BigDecimal,
        secondUnitPercent: BigDecimal
    ): Pair<Money, Boolean> {
        val completePairs = quantity.divideToIntegralValue(TWO).toInt()
        if (completePairs <= 0) {
            return Money.ZERO to false
        }
        val discountPerSecondUnit = unitPrice.percentage(secondUnitPercent)
        return (discountPerSecondUnit * completePairs) to true
    }

    private companion object {
        val TWO = BigDecimal(2)
        val ONE_HUNDRED = BigDecimal(100)
    }
}
