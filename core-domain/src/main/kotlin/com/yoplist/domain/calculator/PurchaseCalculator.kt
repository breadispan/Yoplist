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
 * Reglas de prioridad y exclusividad:
 * 1. Cada ítem admite UNA sola promoción individual: un descuento de producto
 *    (NxM, %, % 2da/3ra unidad, fijo) o una promoción de catálogo asignada.
 *    Nunca ambas a la vez.
 * 2. La promoción de la lista (medio de pago) se aplica ÚNICAMENTE sobre los
 *    ítems sin promoción individual vigente. Nunca se acumula con la
 *    promoción individual de un mismo producto.
 * 3. Si un ítem no tiene promoción individual, hereda la promoción de lista
 *    (si existe una activa).
 */
class PurchaseCalculator {

    fun calculateItem(
        item: ShoppingItem,
        individualPromotion: PaymentPromotion? = null
    ): ItemCalculationResult {
        // Producto sin precio: aporta cero a los totales y no recibe
        // descuentos ni promociones hasta que se le asigne un precio.
        val unitPrice = item.unitPrice ?: return ItemCalculationResult(
            itemId = item.id,
            grossLineTotal = Money.ZERO,
            discountAmount = Money.ZERO,
            netLineTotal = Money.ZERO,
            isDiscountApplicable = false,
            isPromotionEligible = false
        )
        val grossLine = unitPrice * item.quantity
        val discount = item.discount

        // Promoción de catálogo individual: excluye al descuento de producto.
        if (individualPromotion != null && item.individualPromotionId != null) {
            val rawBenefit = grossLine.percentage(individualPromotion.percent)
            val maxCap = individualPromotion.maxCap
            val effectiveBenefit = (maxCap?.let { rawBenefit.coerceAtMost(it) } ?: rawBenefit)
                .coerceAtMost(grossLine)
            return when (individualPromotion.type) {
                PromotionType.DIRECT_DISCOUNT -> ItemCalculationResult(
                    itemId = item.id,
                    grossLineTotal = grossLine,
                    discountAmount = Money.ZERO,
                    netLineTotal = grossLine - effectiveBenefit,
                    isDiscountApplicable = false,
                    individualPromotionDiscount = effectiveBenefit,
                    individualPromotionCashback = Money.ZERO,
                    isPromotionEligible = false
                )

                PromotionType.CASHBACK_REBATE -> ItemCalculationResult(
                    itemId = item.id,
                    grossLineTotal = grossLine,
                    discountAmount = Money.ZERO,
                    netLineTotal = grossLine,
                    isDiscountApplicable = false,
                    individualPromotionDiscount = Money.ZERO,
                    individualPromotionCashback = effectiveBenefit,
                    isPromotionEligible = false
                )
            }
        }

        if (discount == null || !item.isDiscountActive) {
            return ItemCalculationResult(
                itemId = item.id,
                grossLineTotal = grossLine,
                discountAmount = Money.ZERO,
                netLineTotal = grossLine,
                isDiscountApplicable = false,
                isPromotionEligible = true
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
                calculatePairedUnitDiscount(unitPrice, item.quantity, discount.percent, 2)

            is ItemDiscount.ThirdUnitPercentage ->
                calculatePairedUnitDiscount(unitPrice, item.quantity, discount.percent, 3)

            is ItemDiscount.BuyNPayM ->
                calculateBuyNPayMDiscount(unitPrice, item.quantity, discount)
        }

        val clampedDiscount = rawDiscount.coerceAtMost(grossLine).coerceAtLeastZero()
        return ItemCalculationResult(
            itemId = item.id,
            grossLineTotal = grossLine,
            discountAmount = clampedDiscount,
            netLineTotal = grossLine - clampedDiscount,
            isDiscountApplicable = applicable,
            // Un descuento de producto activo también excluye de la promo de lista.
            isPromotionEligible = !applicable || clampedDiscount <= Money.ZERO
        )
    }

    fun calculate(
        items: List<ShoppingItem>,
        activePromotion: PaymentPromotion? = null,
        individualPromotions: Map<String, PaymentPromotion> = emptyMap()
    ): PurchaseSummary {
        // Validación defensiva en el propio motor: no depende de que quien invoque
        // haya construido los modelos a través de los validadores de los data classes.
        items.forEach { item ->
            val discount = item.discount ?: return@forEach
            when (discount) {
                is ItemDiscount.Percentage -> requirePercentInRange(discount.percent, "descuento del ítem")
                is ItemDiscount.SecondUnitPercentage ->
                    requirePercentInRange(discount.percent, "descuento en 2da unidad")
                is ItemDiscount.ThirdUnitPercentage ->
                    requirePercentInRange(discount.percent, "descuento en 3ra unidad")
                is ItemDiscount.FixedAmount, is ItemDiscount.BuyNPayM -> Unit
            }
        }
        if (activePromotion != null) {
            requirePercentInRange(activePromotion.percent, "promoción de medio de pago")
        }
        individualPromotions.values.forEach { promo ->
            requirePercentInRange(promo.percent, "promoción individual")
        }

        var totalUnits = BigDecimal.ZERO
        var grossSubtotal = Money.ZERO
        var individualDiscountsTotal = Money.ZERO
        var individualPromotionDiscountsTotal = Money.ZERO
        var individualPromotionCashback = Money.ZERO
        var promotionEligibleSubtotal = Money.ZERO
        val itemResults = LinkedHashMap<String, ItemCalculationResult>(items.size)

        for (item in items) {
            val individualPromotion = item.individualPromotionId
                ?.let { individualPromotions[it] }
            val result = calculateItem(item, individualPromotion)
            itemResults[item.id] = result
            totalUnits = totalUnits.add(item.quantity)
            grossSubtotal += result.grossLineTotal
            individualDiscountsTotal += result.discountAmount
            individualPromotionDiscountsTotal += result.individualPromotionDiscount
            individualPromotionCashback += result.individualPromotionCashback
            if (result.isPromotionEligible) {
                promotionEligibleSubtotal += result.netLineTotal
            }
        }

        val subtotalAfterIndividual =
            grossSubtotal - individualDiscountsTotal - individualPromotionDiscountsTotal

        // La promoción de lista solo se aplica sobre ítems sin promoción individual.
        if (activePromotion == null || promotionEligibleSubtotal <= Money.ZERO) {
            val checkoutTotal = subtotalAfterIndividual
            return PurchaseSummary(
                itemCount = items.size,
                totalUnits = totalUnits,
                grossSubtotal = grossSubtotal,
                individualDiscountsTotal = individualDiscountsTotal,
                subtotalAfterIndividual = subtotalAfterIndividual,
                promotionEligibleSubtotal = promotionEligibleSubtotal,
                individualPromotionDiscountsTotal = individualPromotionDiscountsTotal,
                individualPromotionCashback = individualPromotionCashback,
                promotionDiscountApplied = Money.ZERO,
                estimatedCashback = individualPromotionCashback,
                promotionCapReached = false,
                checkoutTotal = checkoutTotal,
                estimatedNetCost = checkoutTotal - individualPromotionCashback,
                itemResults = itemResults
            )
        }

        val rawBenefit = promotionEligibleSubtotal.percentage(activePromotion.percent)
        val maxCap = activePromotion.maxCap
        val capReached = maxCap != null && rawBenefit >= maxCap && rawBenefit > Money.ZERO
        val effectiveBenefit = (maxCap?.let { rawBenefit.coerceAtMost(it) } ?: rawBenefit)
            .coerceAtMost(promotionEligibleSubtotal)

        val (directDiscount, cashback) = when (activePromotion.type) {
            PromotionType.DIRECT_DISCOUNT -> effectiveBenefit to Money.ZERO
            PromotionType.CASHBACK_REBATE -> Money.ZERO to effectiveBenefit
        }

        val checkoutTotal = subtotalAfterIndividual - directDiscount
        val estimatedNetCost = checkoutTotal - cashback - individualPromotionCashback

        return PurchaseSummary(
            itemCount = items.size,
            totalUnits = totalUnits,
            grossSubtotal = grossSubtotal,
            individualDiscountsTotal = individualDiscountsTotal,
            subtotalAfterIndividual = subtotalAfterIndividual,
            promotionEligibleSubtotal = promotionEligibleSubtotal,
            individualPromotionDiscountsTotal = individualPromotionDiscountsTotal,
            individualPromotionCashback = individualPromotionCashback,
            promotionDiscountApplied = directDiscount,
            estimatedCashback = cashback + individualPromotionCashback,
            promotionCapReached = capReached,
            checkoutTotal = checkoutTotal,
            estimatedNetCost = estimatedNetCost,
            itemResults = itemResults
        )
    }

    private fun requirePercentInRange(percent: BigDecimal, context: String) {
        require(percent >= BigDecimal.ZERO && percent <= ONE_HUNDRED) {
            "El porcentaje de $context debe estar entre 0 y 100: $percent"
        }
    }

    /**
     * Descuento por unidad agrupada: aplica [percent] sobre cada unidad en
     * posición [unitPosition] dentro de bloques completos de esa cantidad
     * (2da unidad en pares de 2, 3ra unidad en tríos de 3, ...).
     */
    private fun calculatePairedUnitDiscount(
        unitPrice: Money,
        quantity: BigDecimal,
        percent: BigDecimal,
        unitPosition: Int
    ): Pair<Money, Boolean> {
        val completeBlocks = quantity.divideToIntegralValue(BigDecimal(unitPosition)).toInt()
        if (completeBlocks <= 0) {
            return Money.ZERO to false
        }
        val discountPerUnit = unitPrice.percentage(percent)
        return (discountPerUnit * completeBlocks) to true
    }

    private fun calculateBuyNPayMDiscount(
        unitPrice: Money,
        quantity: BigDecimal,
        discount: ItemDiscount.BuyNPayM
    ): Pair<Money, Boolean> {
        val completeBlocks = quantity.divideToIntegralValue(BigDecimal(discount.buy)).toInt()
        if (completeBlocks <= 0) {
            return Money.ZERO to false
        }
        val freeUnitsPerBlock = discount.buy - discount.pay
        val discountPerBlock = unitPrice * freeUnitsPerBlock
        return (discountPerBlock * completeBlocks) to true
    }

    private companion object {
        val ONE_HUNDRED = BigDecimal(100)
    }
}
