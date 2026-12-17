package com.yoplist.domain.model

import java.math.BigDecimal

enum class InputSource {
    MANUAL,
    VOICE_GROQ,
    VOICE_OFFLINE,
    OCR
}

enum class ListStatus {
    ACTIVE,
    FINALIZED,
    ARCHIVED
}

data class ShoppingItem(
    val id: String,
    val unitPrice: Money,
    val quantity: BigDecimal = BigDecimal.ONE,
    val description: String? = null,
    val tagId: String? = null,
    val tagName: String? = null,
    val discount: ItemDiscount? = null,
    val isDiscountActive: Boolean = true,
    val inputSource: InputSource = InputSource.MANUAL,
    val needsReview: Boolean = false
) {
    init {
        require(unitPrice > Money.ZERO) { "El precio unitario debe ser mayor a cero" }
        require(quantity > BigDecimal.ZERO) { "La cantidad debe ser mayor a cero" }
    }
}

data class ItemCalculationResult(
    val itemId: String,
    val grossLineTotal: Money,
    val discountAmount: Money,
    val netLineTotal: Money,
    val isDiscountApplicable: Boolean
)

data class PurchaseSummary(
    val itemCount: Int,
    val totalUnits: BigDecimal,
    val grossSubtotal: Money,
    val individualDiscountsTotal: Money,
    val subtotalAfterIndividual: Money,
    val promotionDiscountApplied: Money,
    val estimatedCashback: Money,
    val promotionCapReached: Boolean,
    val checkoutTotal: Money,
    val estimatedNetCost: Money,
    val itemResults: Map<String, ItemCalculationResult>
)
