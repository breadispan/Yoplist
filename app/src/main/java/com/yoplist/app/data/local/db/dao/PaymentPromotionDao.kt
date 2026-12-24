package com.yoplist.app.data.local.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.yoplist.app.data.local.db.entity.PaymentPromotionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PaymentPromotionDao {

    @Query("SELECT * FROM payment_promotions WHERE isArchived = 0 ORDER BY name ASC")
    fun observeActive(): Flow<List<PaymentPromotionEntity>>

    @Query("SELECT * FROM payment_promotions WHERE isArchived = 0 ORDER BY name ASC")
    suspend fun getActive(): List<PaymentPromotionEntity>

    @Query("SELECT * FROM payment_promotions WHERE id = :promotionId")
    suspend fun getById(promotionId: String): PaymentPromotionEntity?

    @Query("SELECT * FROM payment_promotions WHERE id = :promotionId")
    fun observeById(promotionId: String): Flow<PaymentPromotionEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: PaymentPromotionEntity)

    @Query("UPDATE payment_promotions SET isArchived = 1 WHERE id = :promotionId")
    suspend fun archiveById(promotionId: String)
}
