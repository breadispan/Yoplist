package com.yoplist.app.data.local.db.mapper

import com.yoplist.domain.model.FrozenListSummary
import com.yoplist.domain.model.Money
import com.yoplist.domain.model.PaymentPromotion
import com.yoplist.domain.model.PromotionType
import com.yoplist.domain.model.PurchaseSummary
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.math.BigDecimal

@Serializable
data class FrozenPromotionPayload(
    val id: String,
    val name: String,
    val percentDecimal: String,
    val maxCapCents: Long? = null,
    val promotionType: String,
    val conditions: String? = null
)

@Serializable
data class FrozenSummaryPayload(
    val itemCount: Int,
    val totalUnitsDecimal: String,
    val grossSubtotalCents: Long,
    val individualDiscountsTotalCents: Long,
    val subtotalAfterIndividualCents: Long,
    val promotionEligibleSubtotalCents: Long = 0L,
    val individualPromotionDiscountsTotalCents: Long = 0L,
    val individualPromotionCashbackCents: Long = 0L,
    val promotionDiscountAppliedCents: Long,
    val estimatedCashbackCents: Long,
    val promotionCapReached: Boolean,
    val checkoutTotalCents: Long,
    val estimatedNetCostCents: Long,
    val promotionName: String? = null,
    val promotionPercentDecimal: String? = null,
    val promotionType: String? = null,
    val promotionMaxCapCents: Long? = null
)

object FrozenSnapshotCodec {
    private val json = Json { ignoreUnknownKeys = true }

    fun encodePromotion(promotion: PaymentPromotion): String =
        json.encodeToString(
            FrozenPromotionPayload(
                id = promotion.id,
                name = promotion.name,
                percentDecimal = promotion.percent.stripTrailingZeros().toPlainString(),
                maxCapCents = promotion.maxCap?.cents,
                promotionType = promotion.type.name,
                conditions = promotion.conditions
            )
        )

    fun decodePromotion(raw: String?): PaymentPromotion? {
        if (raw.isNullOrBlank()) return null
        return runCatching {
            val payload = json.decodeFromString<FrozenPromotionPayload>(raw)
            PaymentPromotion(
                id = payload.id,
                name = payload.name,
                percent = BigDecimal(payload.percentDecimal),
                maxCap = payload.maxCapCents?.let(::Money),
                type = PromotionType.valueOf(payload.promotionType),
                conditions = payload.conditions
            )
        }.getOrNull()
    }

    fun encodeSummary(summary: PurchaseSummary, promotion: PaymentPromotion?): String =
        json.encodeToString(
            FrozenSummaryPayload(
                itemCount = summary.itemCount,
                totalUnitsDecimal = summary.totalUnits.stripTrailingZeros().toPlainString(),
                grossSubtotalCents = summary.grossSubtotal.cents,
                individualDiscountsTotalCents = summary.individualDiscountsTotal.cents,
                subtotalAfterIndividualCents = summary.subtotalAfterIndividual.cents,
                promotionEligibleSubtotalCents = summary.promotionEligibleSubtotal.cents,
                individualPromotionDiscountsTotalCents = summary.individualPromotionDiscountsTotal.cents,
                individualPromotionCashbackCents = summary.individualPromotionCashback.cents,
                promotionDiscountAppliedCents = summary.promotionDiscountApplied.cents,
                estimatedCashbackCents = summary.estimatedCashback.cents,
                promotionCapReached = summary.promotionCapReached,
                checkoutTotalCents = summary.checkoutTotal.cents,
                estimatedNetCostCents = summary.estimatedNetCost.cents,
                promotionName = promotion?.name,
                promotionPercentDecimal = promotion?.percent?.stripTrailingZeros()?.toPlainString(),
                promotionType = promotion?.type?.name,
                promotionMaxCapCents = promotion?.maxCap?.cents
            )
        )

    fun decodeSummary(raw: String?): FrozenListSummary? {
        if (raw.isNullOrBlank()) return null
        return runCatching {
            val p = json.decodeFromString<FrozenSummaryPayload>(raw)
            FrozenListSummary(
                itemCount = p.itemCount,
                totalUnits = BigDecimal(p.totalUnitsDecimal),
                grossSubtotal = Money(p.grossSubtotalCents),
                individualDiscountsTotal = Money(p.individualDiscountsTotalCents),
                subtotalAfterIndividual = Money(p.subtotalAfterIndividualCents),
                promotionEligibleSubtotal = Money(p.promotionEligibleSubtotalCents),
                individualPromotionDiscountsTotal = Money(p.individualPromotionDiscountsTotalCents),
                individualPromotionCashback = Money(p.individualPromotionCashbackCents),
                promotionDiscountApplied = Money(p.promotionDiscountAppliedCents),
                estimatedCashback = Money(p.estimatedCashbackCents),
                promotionCapReached = p.promotionCapReached,
                checkoutTotal = Money(p.checkoutTotalCents),
                estimatedNetCost = Money(p.estimatedNetCostCents),
                promotionName = p.promotionName,
                promotionPercent = p.promotionPercentDecimal?.let(::BigDecimal),
                promotionType = p.promotionType?.let(PromotionType::valueOf),
                promotionMaxCap = p.promotionMaxCapCents?.let(::Money)
            )
        }.getOrNull()
    }
}
