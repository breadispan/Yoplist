package com.yoplist.app.data.repository

import com.yoplist.domain.model.InputSource
import com.yoplist.domain.model.ItemDiscount
import com.yoplist.domain.model.Money
import com.yoplist.domain.model.PaymentPromotion
import com.yoplist.domain.model.PurchaseSummary
import com.yoplist.domain.model.ShoppingItem
import com.yoplist.domain.model.ShoppingList
import com.yoplist.domain.model.Tag
import kotlinx.coroutines.flow.Flow
import java.math.BigDecimal

data class DeletedItemRecord(
    val listId: String,
    val item: ShoppingItem,
    val createdAt: Long,
    val sortOrder: Long
)

data class ActiveShoppingSession(
    val list: ShoppingList,
    val items: List<ShoppingItem>,
    val summary: PurchaseSummary,
    val activePromotion: PaymentPromotion?,
    val allTags: List<Tag>,
    val allPromotions: List<PaymentPromotion>,
    val activeLists: List<ShoppingList>,
    val allLists: List<ShoppingList>
)

interface ShoppingRepository {
    fun observeActiveSession(): Flow<ActiveShoppingSession>
    suspend fun ensureActiveList(): ShoppingList
    suspend fun selectList(listId: String)
    suspend fun createNewList(name: String? = null): ShoppingList
    suspend fun renameList(listId: String, name: String?)

    suspend fun addItem(
        listId: String,
        unitPrice: Money?,
        quantity: BigDecimal = BigDecimal.ONE,
        description: String? = null,
        tag: Tag? = null,
        inputSource: InputSource = InputSource.MANUAL
    ): OperationResult

    /**
     * Suma o resta [delta] a la cantidad actual leída dentro de la transacción,
     * para que los toques rápidos y repetidos no se pisen entre sí.
     */
    suspend fun adjustItemQuantity(itemId: String, delta: BigDecimal): OperationResult
    suspend fun setItemQuantity(itemId: String, newQuantity: BigDecimal): OperationResult
    suspend fun updateItemDetails(
        itemId: String,
        unitPrice: Money?,
        quantity: BigDecimal,
        description: String?,
        tag: Tag?,
        discount: ItemDiscount? = null,
        isDiscountActive: Boolean = true,
        individualPromotionId: String? = null
    ): OperationResult

    suspend fun toggleItemDiscount(itemId: String)
    suspend fun setIndividualPromotion(itemId: String, promotionId: String?): OperationResult
    suspend fun deleteItem(itemId: String): DeletedItemRecord?
    suspend fun restoreItem(record: DeletedItemRecord)

    suspend fun createOrGetTag(name: String, colorHex: Long = 0xFF006D5B): Tag
    suspend fun renameTag(tagId: String, newName: String)
    suspend fun deleteTag(tagId: String)

    suspend fun setListPromotion(listId: String, promotionId: String?): OperationResult
    suspend fun savePromotion(promotion: PaymentPromotion)
    suspend fun archivePromotion(promotionId: String)

    suspend fun finalizeList(listId: String, realTicketTotal: Money? = null): OperationResult
    suspend fun reopenList(listId: String)
    suspend fun archiveList(listId: String)
    suspend fun unarchiveList(listId: String)
    suspend fun updateRealTicketTotal(listId: String, realTicketTotal: Money?)
    suspend fun duplicateList(sourceListId: String, newName: String? = null): ShoppingList
    suspend fun deleteList(listId: String)
}
