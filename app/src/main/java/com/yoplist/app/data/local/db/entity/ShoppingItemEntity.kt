package com.yoplist.app.data.local.db.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "shopping_items",
    foreignKeys = [
        ForeignKey(
            entity = ShoppingListEntity::class,
            parentColumns = ["id"],
            childColumns = ["listId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = TagEntity::class,
            parentColumns = ["id"],
            childColumns = ["tagId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["listId", "sortOrder"]),
        Index(value = ["tagId"])
    ]
)
data class ShoppingItemEntity(
    @PrimaryKey
    val id: String,
    val listId: String,
    val unitPriceCents: Long?,
    val quantityDecimal: String,
    val description: String?,
    val tagId: String?,
    val tagNameSnapshot: String?,
    val discountType: String?,
    val discountValue: String?,
    val discountPerUnit: Boolean,
    val isDiscountActive: Boolean,
    val individualPromotionId: String?,
    val inputSource: String,
    val needsReview: Boolean,
    val createdAt: Long,
    val sortOrder: Long
)
