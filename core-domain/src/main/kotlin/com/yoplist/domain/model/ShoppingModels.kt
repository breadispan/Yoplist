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
    /**
     * Precio unitario. `null` representa un producto dado de alta solo con
     * nombre (sin precio): no aporta importes a los totales hasta que se le
     * asigne uno.
     */
    val unitPrice: Money? = null,
    val quantity: BigDecimal = BigDecimal.ONE,
    val description: String? = null,
    val tagId: String? = null,
    val tagName: String? = null,
    val discount: ItemDiscount? = null,
    val isDiscountActive: Boolean = true,
    val individualPromotionId: String? = null,
    val inputSource: InputSource = InputSource.MANUAL,
    val needsReview: Boolean = false
) {
    init {
        require(unitPrice == null || unitPrice > Money.ZERO) {
            "El precio unitario debe ser mayor a cero"
        }
        require(quantity > BigDecimal.ZERO) { "La cantidad debe ser mayor a cero" }
    }

    /**
     * Indica si el ítem tiene una promoción individual vigente (descuento de
     * producto activo o promoción de catálogo asignada). Los ítems con
     * promoción individual quedan excluidos de la promoción de la lista.
     */
    val hasActiveIndividualPromotion: Boolean
        get() = (discount != null && isDiscountActive) || individualPromotionId != null
}

data class ItemCalculationResult(
    val itemId: String,
    val grossLineTotal: Money,
    val discountAmount: Money,
    val netLineTotal: Money,
    val isDiscountApplicable: Boolean,
    /** Descuento directo en caja de la promoción individual de catálogo. */
    val individualPromotionDiscount: Money = Money.ZERO,
    /** Reintegro estimado de la promoción individual de catálogo. */
    val individualPromotionCashback: Money = Money.ZERO,
    /** `false` cuando el ítem tiene promoción individual y no recibe la de lista. */
    val isPromotionEligible: Boolean = true
)

data class PurchaseSummary(
    val itemCount: Int,
    val totalUnits: BigDecimal,
    val grossSubtotal: Money,
    val individualDiscountsTotal: Money,
    val subtotalAfterIndividual: Money,
    /** Subtotal de ítems sin promoción individual: base de la promoción de lista. */
    val promotionEligibleSubtotal: Money = Money.ZERO,
    /** Descuentos directos de promociones de catálogo asignadas por producto. */
    val individualPromotionDiscountsTotal: Money = Money.ZERO,
    /** Reintegros estimados de promociones de catálogo asignadas por producto. */
    val individualPromotionCashback: Money = Money.ZERO,
    val promotionDiscountApplied: Money,
    val estimatedCashback: Money,
    val promotionCapReached: Boolean,
    val checkoutTotal: Money,
    val estimatedNetCost: Money,
    val itemResults: Map<String, ItemCalculationResult>
)
