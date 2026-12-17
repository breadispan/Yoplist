package com.yoplist.app.data.local.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.yoplist.app.data.local.db.entity.ShoppingListEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ShoppingListDao {

    @Query("SELECT * FROM shopping_lists ORDER BY updatedAt DESC")
    fun observeAllLists(): Flow<List<ShoppingListEntity>>

    @Query("SELECT * FROM shopping_lists WHERE status = 'ACTIVE' ORDER BY updatedAt DESC")
    fun observeActiveLists(): Flow<List<ShoppingListEntity>>

    @Query("SELECT * FROM shopping_lists WHERE status = 'ACTIVE' ORDER BY updatedAt DESC LIMIT 1")
    fun observeLatestActiveList(): Flow<ShoppingListEntity?>

    @Query("SELECT * FROM shopping_lists WHERE status = 'ACTIVE' ORDER BY updatedAt DESC LIMIT 1")
    suspend fun getLatestActiveList(): ShoppingListEntity?

    @Query("SELECT * FROM shopping_lists WHERE id = :listId")
    suspend fun getById(listId: String): ShoppingListEntity?

    @Query("SELECT * FROM shopping_lists WHERE id = :listId")
    fun observeById(listId: String): Flow<ShoppingListEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: ShoppingListEntity)

    @Query("UPDATE shopping_lists SET name = :name, updatedAt = :updatedAt WHERE id = :listId")
    suspend fun updateName(listId: String, name: String?, updatedAt: Long)

    @Query("UPDATE shopping_lists SET activePromotionId = :promotionId, updatedAt = :updatedAt WHERE id = :listId")
    suspend fun updateActivePromotion(listId: String, promotionId: String?, updatedAt: Long)

    @Query(
        """
        UPDATE shopping_lists
        SET status = :status,
            finalizedAt = :finalizedAt,
            updatedAt = :updatedAt,
            frozenPromotionJson = :frozenPromotionJson,
            frozenSummaryJson = :frozenSummaryJson,
            realTicketTotalCents = COALESCE(:realTicketTotalCents, realTicketTotalCents)
        WHERE id = :listId
        """
    )
    suspend fun finalizeList(
        listId: String,
        status: String,
        finalizedAt: Long,
        updatedAt: Long,
        frozenPromotionJson: String?,
        frozenSummaryJson: String?,
        realTicketTotalCents: Long?
    )

    @Query(
        """
        UPDATE shopping_lists
        SET status = 'ACTIVE',
            finalizedAt = NULL,
            frozenPromotionJson = NULL,
            frozenSummaryJson = NULL,
            updatedAt = :updatedAt
        WHERE id = :listId
        """
    )
    suspend fun reopenList(listId: String, updatedAt: Long)

    @Query("UPDATE shopping_lists SET status = :status, updatedAt = :updatedAt WHERE id = :listId")
    suspend fun updateStatus(listId: String, status: String, updatedAt: Long)

    @Query("UPDATE shopping_lists SET realTicketTotalCents = :realTicketTotalCents, updatedAt = :updatedAt WHERE id = :listId")
    suspend fun updateRealTicketTotal(listId: String, realTicketTotalCents: Long?, updatedAt: Long)

    @Query("UPDATE shopping_lists SET updatedAt = :updatedAt WHERE id = :listId")
    suspend fun touchUpdatedAt(listId: String, updatedAt: Long)

    @Query("DELETE FROM shopping_lists WHERE id = :listId")
    suspend fun deleteById(listId: String): Int
}
