package com.yoplist.app.data.local.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "shopping_lists")
data class ShoppingListEntity(
    @PrimaryKey
    val id: String,
    val name: String?,
    val status: String,
    val currencyCode: String,
    val createdAt: Long,
    val updatedAt: Long,
    val finalizedAt: Long?,
    val activePromotionId: String?,
    val frozenPromotionJson: String?,
    val frozenSummaryJson: String?,
    val realTicketTotalCents: Long?
)
