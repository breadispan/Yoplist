package com.yoplist.app.data.local.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "payment_promotions")
data class PaymentPromotionEntity(
    @PrimaryKey
    val id: String,
    val name: String,
    val percentDecimal: String,
    val maxCapCents: Long?,
    val promotionType: String,
    val conditions: String?,
    val isArchived: Boolean
)
