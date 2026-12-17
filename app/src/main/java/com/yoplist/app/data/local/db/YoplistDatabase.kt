package com.yoplist.app.data.local.db

import androidx.room.Database
import androidx.room.RoomDatabase
import com.yoplist.app.data.local.db.dao.PaymentPromotionDao
import com.yoplist.app.data.local.db.dao.ShoppingItemDao
import com.yoplist.app.data.local.db.dao.ShoppingListDao
import com.yoplist.app.data.local.db.dao.TagDao
import com.yoplist.app.data.local.db.entity.PaymentPromotionEntity
import com.yoplist.app.data.local.db.entity.ShoppingItemEntity
import com.yoplist.app.data.local.db.entity.ShoppingListEntity
import com.yoplist.app.data.local.db.entity.TagEntity

@Database(
    entities = [
        ShoppingListEntity::class,
        ShoppingItemEntity::class,
        TagEntity::class,
        PaymentPromotionEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class YoplistDatabase : RoomDatabase() {
    abstract fun shoppingListDao(): ShoppingListDao
    abstract fun shoppingItemDao(): ShoppingItemDao
    abstract fun tagDao(): TagDao
    abstract fun paymentPromotionDao(): PaymentPromotionDao
}
