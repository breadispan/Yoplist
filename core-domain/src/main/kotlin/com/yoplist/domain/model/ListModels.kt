package com.yoplist.domain.model

import java.math.BigDecimal

data class Tag(
    val id: String,
    val name: String,
    val colorHex: Long = 0xFF006D5B,
    val usageCount: Int = 0
)

data class FrozenListSummary(
    val itemCount: Int,
    val totalUnits: BigDecimal,
    val grossSubtotal: Money,
    val individualDiscountsTotal: Money,
    val subtotalAfterIndividual: Money,
    val promotionEligibleSubtotal: Money = Money.ZERO,
    val individualPromotionDiscountsTotal: Money = Money.ZERO,
    val individualPromotionCashback: Money = Money.ZERO,
    val promotionDiscountApplied: Money,
    val estimatedCashback: Money,
    val promotionCapReached: Boolean,
    val checkoutTotal: Money,
    val estimatedNetCost: Money,
    val promotionName: String? = null,
    val promotionPercent: BigDecimal? = null,
    val promotionType: PromotionType? = null,
    val promotionMaxCap: Money? = null
)

data class ShoppingList(
    val id: String,
    val name: String? = null,
    val status: ListStatus = ListStatus.ACTIVE,
    val currencyCode: String = "ARS",
    val createdAt: Long,
    val updatedAt: Long,
    val finalizedAt: Long? = null,
    val activePromotionId: String? = null,
    val realTicketTotal: Money? = null,
    val frozenSummary: FrozenListSummary? = null
)
