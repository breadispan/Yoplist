package com.yoplist.app.data.local.db.mapper

import com.yoplist.app.data.local.db.entity.PaymentPromotionEntity
import com.yoplist.app.data.local.db.entity.ShoppingItemEntity
import com.yoplist.app.data.local.db.entity.ShoppingListEntity
import com.yoplist.app.data.local.db.entity.TagEntity
import com.yoplist.domain.model.InputSource
import com.yoplist.domain.model.ItemDiscount
import com.yoplist.domain.model.ListStatus
import com.yoplist.domain.model.Money
import com.yoplist.domain.model.PaymentPromotion
import com.yoplist.domain.model.PromotionType
import com.yoplist.domain.model.ShoppingItem
import com.yoplist.domain.model.ShoppingList
import com.yoplist.domain.model.Tag
import java.math.BigDecimal

private const val DISCOUNT_PERCENTAGE = "PERCENTAGE"
private const val DISCOUNT_FIXED = "FIXED"
private const val DISCOUNT_SECOND_UNIT = "SECOND_UNIT_PERCENTAGE"
private const val DISCOUNT_THIRD_UNIT = "THIRD_UNIT_PERCENTAGE"
private const val DISCOUNT_BUY_N_PAY_M = "BUY_N_PAY_M"
private const val DISCOUNT_TWO_FOR_ONE = "TWO_FOR_ONE"

fun ShoppingListEntity.toDomain(): ShoppingList = ShoppingList(
    id = id,
    name = name,
    status = ListStatus.valueOf(status),
    currencyCode = currencyCode,
    createdAt = createdAt,
    updatedAt = updatedAt,
    finalizedAt = finalizedAt,
    activePromotionId = activePromotionId,
    realTicketTotal = realTicketTotalCents?.let(::Money),
    frozenSummary = FrozenSnapshotCodec.decodeSummary(frozenSummaryJson)
)

fun TagEntity.toDomain(): Tag = Tag(
    id = id,
    name = name,
    colorHex = colorHex,
    usageCount = usageCount
)

fun PaymentPromotionEntity.toDomain(): PaymentPromotion = PaymentPromotion(
    id = id,
    name = name,
    percent = BigDecimal(percentDecimal),
    maxCap = maxCapCents?.let(::Money),
    type = PromotionType.valueOf(promotionType),
    conditions = conditions
)

fun PaymentPromotion.toEntity(isArchived: Boolean = false): PaymentPromotionEntity =
    PaymentPromotionEntity(
        id = id,
        name = name,
        percentDecimal = percent.stripTrailingZeros().toPlainString(),
        maxCapCents = maxCap?.cents,
        promotionType = type.name,
        conditions = conditions,
        isArchived = isArchived
    )

fun ShoppingItemEntity.toDomain(): ShoppingItem = ShoppingItem(
    id = id,
    unitPrice = unitPriceCents?.let(::Money),
    quantity = BigDecimal(quantityDecimal),
    description = description,
    tagId = tagId,
    tagName = tagNameSnapshot,
    discount = decodeDiscount(discountType, discountValue, discountPerUnit),
    isDiscountActive = isDiscountActive,
    individualPromotionId = individualPromotionId,
    inputSource = InputSource.valueOf(inputSource),
    needsReview = needsReview
)

fun ShoppingItem.toEntity(
    listId: String,
    createdAt: Long,
    sortOrder: Long
): ShoppingItemEntity {
    val (type, value, perUnit) = encodeDiscount(discount)
    return ShoppingItemEntity(
        id = id,
        listId = listId,
        unitPriceCents = unitPrice?.cents,
        quantityDecimal = quantity.stripTrailingZeros().toPlainString(),
        description = description,
        tagId = tagId,
        tagNameSnapshot = tagName,
        discountType = type,
        discountValue = value,
        discountPerUnit = perUnit,
        isDiscountActive = isDiscountActive,
        individualPromotionId = individualPromotionId,
        inputSource = inputSource.name,
        needsReview = needsReview,
        createdAt = createdAt,
        sortOrder = sortOrder
    )
}

private fun decodeDiscount(
    type: String?,
    value: String?,
    perUnit: Boolean
): ItemDiscount? = when (type) {
    DISCOUNT_PERCENTAGE -> value?.let { ItemDiscount.Percentage(BigDecimal(it)) }
    DISCOUNT_FIXED -> value?.toLongOrNull()?.let { ItemDiscount.FixedAmount(Money(it), perUnit) }
    DISCOUNT_SECOND_UNIT -> value?.let { ItemDiscount.SecondUnitPercentage(BigDecimal(it)) }
    DISCOUNT_THIRD_UNIT -> value?.let { ItemDiscount.ThirdUnitPercentage(BigDecimal(it)) }
    DISCOUNT_BUY_N_PAY_M -> value?.let { raw ->
        val parts = raw.split("x")
        if (parts.size == 2) {
            ItemDiscount.BuyNPayM(buy = parts[0].toInt(), pay = parts[1].toInt())
        } else {
            null
        }
    }
    // Compatibilidad con filas persistidas antes de la v2.
    DISCOUNT_TWO_FOR_ONE -> ItemDiscount.BuyNPayM.TWO_FOR_ONE
    else -> null
}

private fun encodeDiscount(discount: ItemDiscount?): Triple<String?, String?, Boolean> =
    when (discount) {
        null -> Triple(null, null, false)
        is ItemDiscount.Percentage ->
            Triple(DISCOUNT_PERCENTAGE, discount.percent.stripTrailingZeros().toPlainString(), false)

        is ItemDiscount.FixedAmount ->
            Triple(DISCOUNT_FIXED, discount.amount.cents.toString(), discount.perUnit)

        is ItemDiscount.SecondUnitPercentage ->
            Triple(DISCOUNT_SECOND_UNIT, discount.percent.stripTrailingZeros().toPlainString(), false)

        is ItemDiscount.ThirdUnitPercentage ->
            Triple(DISCOUNT_THIRD_UNIT, discount.percent.stripTrailingZeros().toPlainString(), false)

        is ItemDiscount.BuyNPayM ->
            Triple(DISCOUNT_BUY_N_PAY_M, "${discount.buy}x${discount.pay}", false)
    }
