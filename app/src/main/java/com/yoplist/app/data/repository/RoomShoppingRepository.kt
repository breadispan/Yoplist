package com.yoplist.app.data.repository

import androidx.room.withTransaction
import com.yoplist.app.data.local.db.YoplistDatabase
import com.yoplist.app.data.local.db.dao.PaymentPromotionDao
import com.yoplist.app.data.local.db.dao.ShoppingItemDao
import com.yoplist.app.data.local.db.dao.ShoppingListDao
import com.yoplist.app.data.local.db.dao.TagDao
import com.yoplist.app.data.local.db.entity.ShoppingListEntity
import com.yoplist.app.data.local.db.entity.TagEntity
import com.yoplist.app.data.local.db.mapper.FrozenSnapshotCodec
import com.yoplist.app.data.local.db.mapper.toDomain
import com.yoplist.app.data.local.db.mapper.toEntity
import com.yoplist.domain.calculator.PurchaseCalculator
import com.yoplist.domain.model.InputSource
import com.yoplist.domain.model.ItemDiscount
import com.yoplist.domain.model.ListStatus
import com.yoplist.domain.model.Money
import com.yoplist.domain.model.PaymentPromotion
import com.yoplist.domain.model.ShoppingItem
import com.yoplist.domain.model.ShoppingList
import com.yoplist.domain.model.Tag
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onStart
import java.math.BigDecimal
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
@OptIn(ExperimentalCoroutinesApi::class)
class RoomShoppingRepository @Inject constructor(
    private val database: YoplistDatabase,
    private val listDao: ShoppingListDao,
    private val itemDao: ShoppingItemDao,
    private val tagDao: TagDao,
    private val promotionDao: PaymentPromotionDao,
    private val calculator: PurchaseCalculator
) : ShoppingRepository {

    private val selectedListId = MutableStateFlow<String?>(null)

    override fun observeActiveSession(): Flow<ActiveShoppingSession> {
        val currentListFlow = selectedListId.flatMapLatest { preferredId ->
            if (preferredId != null) {
                listDao.observeById(preferredId).flatMapLatest { found ->
                    if (found != null) flowOf(found) else listDao.observeLatestActiveList()
                }
            } else {
                listDao.observeLatestActiveList()
            }
        }
            .onStart { ensureActiveList() }
            .filterNotNull()

        return combine(
            currentListFlow,
            listDao.observeAllLists(),
            tagDao.observeAll(),
            promotionDao.observeActive()
        ) { currentListEntity, allListEntities, tagEntities, promoEntities ->
            SessionMeta(currentListEntity, allListEntities, tagEntities, promoEntities)
        }.flatMapLatest { meta ->
            val currentListEntity = meta.currentList
            val itemsFlow = itemDao.observeByListId(currentListEntity.id)
            val activePromoFlow = if (currentListEntity.status == ListStatus.ACTIVE.name) {
                currentListEntity.activePromotionId?.let { promoId ->
                    promotionDao.observeById(promoId).flatMapLatest { found ->
                        flowOf(found?.takeIf { !it.isArchived }?.toDomain())
                    }
                } ?: flowOf(null)
            } else {
                flowOf(FrozenSnapshotCodec.decodePromotion(currentListEntity.frozenPromotionJson))
            }

            combine(itemsFlow, activePromoFlow) { itemEntities, domainPromo ->
                val domainList = currentListEntity.toDomain()
                val domainItems = itemEntities.map { it.toDomain() }
                val summary = calculator.calculate(domainItems, domainPromo)
                val allDomainLists = meta.allLists.map { it.toDomain() }
                ActiveShoppingSession(
                    list = domainList,
                    items = domainItems,
                    summary = summary,
                    activePromotion = domainPromo,
                    allTags = meta.tags.map { it.toDomain() },
                    allPromotions = meta.promotions.map { it.toDomain() },
                    activeLists = allDomainLists.filter { it.status == ListStatus.ACTIVE },
                    allLists = allDomainLists
                )
            }
        }
    }

    override suspend fun ensureActiveList(): ShoppingList {
        val existing = listDao.getLatestActiveList()
        if (existing != null) return existing.toDomain()

        return database.withTransaction {
            val rechecked = listDao.getLatestActiveList()
            if (rechecked != null) return@withTransaction rechecked.toDomain()

            seedStarterTagsIfEmpty()
            val now = System.currentTimeMillis()
            val newList = ShoppingListEntity(
                id = UUID.randomUUID().toString(),
                name = "Compra actual",
                status = ListStatus.ACTIVE.name,
                currencyCode = "ARS",
                createdAt = now,
                updatedAt = now,
                finalizedAt = null,
                activePromotionId = null,
                frozenPromotionJson = null,
                frozenSummaryJson = null,
                realTicketTotalCents = null
            )
            listDao.insert(newList)
            newList.toDomain()
        }
    }

    override suspend fun selectList(listId: String) {
        selectedListId.value = listId
    }

    override suspend fun createNewList(name: String?): ShoppingList {
        val now = System.currentTimeMillis()
        val cleanName = name?.trim()?.takeIf { it.isNotEmpty() } ?: "Nueva compra"
        val entity = ShoppingListEntity(
            id = UUID.randomUUID().toString(),
            name = cleanName,
            status = ListStatus.ACTIVE.name,
            currencyCode = "ARS",
            createdAt = now,
            updatedAt = now,
            finalizedAt = null,
            activePromotionId = null,
            frozenPromotionJson = null,
            frozenSummaryJson = null,
            realTicketTotalCents = null
        )
        listDao.insert(entity)
        selectedListId.value = entity.id
        return entity.toDomain()
    }

    override suspend fun renameList(listId: String, name: String?) {
        val cleanName = name?.trim()?.takeIf { it.isNotEmpty() }
        listDao.updateName(listId, cleanName, System.currentTimeMillis())
    }

    override suspend fun addItem(
        listId: String,
        unitPrice: Money,
        quantity: BigDecimal,
        description: String?,
        tag: Tag?,
        inputSource: InputSource
    ) {
        require(unitPrice > Money.ZERO) { "El precio debe ser mayor a cero" }
        require(quantity > BigDecimal.ZERO) { "La cantidad debe ser mayor a cero" }

        database.withTransaction {
            val list = listDao.getById(listId) ?: return@withTransaction
            if (list.status != ListStatus.ACTIVE.name) return@withTransaction

            val now = System.currentTimeMillis()
            val nextSortOrder = (itemDao.getMaxSortOrder(listId) ?: 0L) + 1L
            val cleanDescription = description?.trim()?.takeIf { it.isNotEmpty() }

            val item = ShoppingItem(
                id = UUID.randomUUID().toString(),
                unitPrice = unitPrice,
                quantity = quantity,
                description = cleanDescription,
                tagId = tag?.id,
                tagName = tag?.name,
                discount = null,
                isDiscountActive = true,
                inputSource = inputSource,
                needsReview = false
            )

            itemDao.insert(item.toEntity(listId = listId, createdAt = now, sortOrder = nextSortOrder))
            if (tag != null) {
                tagDao.incrementUsage(tag.id)
            }
            listDao.touchUpdatedAt(listId, now)
        }
    }

    override suspend fun updateItemQuantity(itemId: String, newQuantity: BigDecimal) {
        if (newQuantity <= BigDecimal.ZERO) return
        database.withTransaction {
            val existing = itemDao.getById(itemId) ?: return@withTransaction
            val list = listDao.getById(existing.listId) ?: return@withTransaction
            if (list.status != ListStatus.ACTIVE.name) return@withTransaction

            itemDao.update(
                existing.copy(
                    quantityDecimal = newQuantity.stripTrailingZeros().toPlainString()
                )
            )
            listDao.touchUpdatedAt(existing.listId, System.currentTimeMillis())
        }
    }

    override suspend fun updateItemDetails(
        itemId: String,
        unitPrice: Money,
        quantity: BigDecimal,
        description: String?,
        tag: Tag?,
        discount: ItemDiscount?,
        isDiscountActive: Boolean
    ) {
        if (unitPrice <= Money.ZERO || quantity <= BigDecimal.ZERO) return
        database.withTransaction {
            val existing = itemDao.getById(itemId) ?: return@withTransaction
            val list = listDao.getById(existing.listId) ?: return@withTransaction
            if (list.status != ListStatus.ACTIVE.name) return@withTransaction

            val cleanDescription = description?.trim()?.takeIf { it.isNotEmpty() }
            val updatedDomain = existing.toDomain().copy(
                unitPrice = unitPrice,
                quantity = quantity,
                description = cleanDescription,
                tagId = tag?.id,
                tagName = tag?.name,
                discount = discount,
                isDiscountActive = isDiscountActive
            )

            itemDao.update(
                updatedDomain.toEntity(
                    listId = existing.listId,
                    createdAt = existing.createdAt,
                    sortOrder = existing.sortOrder
                )
            )
            if (tag != null && tag.id != existing.tagId) {
                tagDao.incrementUsage(tag.id)
            }
            listDao.touchUpdatedAt(existing.listId, System.currentTimeMillis())
        }
    }

    override suspend fun toggleItemDiscount(itemId: String) {
        database.withTransaction {
            val existing = itemDao.getById(itemId) ?: return@withTransaction
            if (existing.discountType == null) return@withTransaction
            val list = listDao.getById(existing.listId) ?: return@withTransaction
            if (list.status != ListStatus.ACTIVE.name) return@withTransaction

            itemDao.update(existing.copy(isDiscountActive = !existing.isDiscountActive))
            listDao.touchUpdatedAt(existing.listId, System.currentTimeMillis())
        }
    }

    override suspend fun deleteItem(itemId: String): DeletedItemRecord? =
        database.withTransaction {
            val existing = itemDao.getById(itemId) ?: return@withTransaction null
            val list = listDao.getById(existing.listId) ?: return@withTransaction null
            if (list.status != ListStatus.ACTIVE.name) return@withTransaction null

            itemDao.deleteById(itemId)
            listDao.touchUpdatedAt(existing.listId, System.currentTimeMillis())
            DeletedItemRecord(
                listId = existing.listId,
                item = existing.toDomain(),
                createdAt = existing.createdAt,
                sortOrder = existing.sortOrder
            )
        }

    override suspend fun restoreItem(record: DeletedItemRecord) {
        database.withTransaction {
            val list = listDao.getById(record.listId) ?: return@withTransaction
            if (list.status != ListStatus.ACTIVE.name) return@withTransaction

            itemDao.insert(
                record.item.toEntity(
                    listId = record.listId,
                    createdAt = record.createdAt,
                    sortOrder = record.sortOrder
                )
            )
            listDao.touchUpdatedAt(record.listId, System.currentTimeMillis())
        }
    }

    override suspend fun createOrGetTag(name: String, colorHex: Long): Tag {
        val cleanName = name.trim()
        require(cleanName.isNotEmpty()) { "El nombre de la etiqueta no puede estar vacío" }

        val existing = tagDao.findByNameIgnoreCase(cleanName)
        if (existing != null) return existing.toDomain()

        val created = TagEntity(
            id = UUID.randomUUID().toString(),
            name = cleanName,
            colorHex = colorHex,
            usageCount = 0
        )
        tagDao.insert(created)
        return created.toDomain()
    }

    override suspend fun renameTag(tagId: String, newName: String) {
        val cleanName = newName.trim()
        if (cleanName.isEmpty()) return
        tagDao.updateName(tagId, cleanName)
    }

    override suspend fun deleteTag(tagId: String) {
        tagDao.deleteById(tagId)
    }

    override suspend fun setListPromotion(listId: String, promotionId: String?) {
        database.withTransaction {
            val list = listDao.getById(listId) ?: return@withTransaction
            if (list.status != ListStatus.ACTIVE.name) return@withTransaction
            listDao.updateActivePromotion(listId, promotionId, System.currentTimeMillis())
        }
    }

    override suspend fun savePromotion(promotion: PaymentPromotion) {
        promotionDao.insert(promotion.toEntity(isArchived = false))
    }

    override suspend fun archivePromotion(promotionId: String) {
        promotionDao.archiveById(promotionId)
    }

    override suspend fun finalizeList(listId: String, realTicketTotal: Money?) {
        database.withTransaction {
            val list = listDao.getById(listId) ?: return@withTransaction
            if (list.status != ListStatus.ACTIVE.name) return@withTransaction

            val items = itemDao.getByListId(listId).map { it.toDomain() }
            val promo = list.activePromotionId
                ?.let { promotionDao.getById(it) }
                ?.takeIf { !it.isArchived }
                ?.toDomain()
            val summary = calculator.calculate(items, promo)
            val now = System.currentTimeMillis()

            listDao.finalizeList(
                listId = listId,
                status = ListStatus.FINALIZED.name,
                finalizedAt = now,
                updatedAt = now,
                frozenPromotionJson = promo?.let(FrozenSnapshotCodec::encodePromotion),
                frozenSummaryJson = FrozenSnapshotCodec.encodeSummary(summary, promo),
                realTicketTotalCents = realTicketTotal?.cents
            )
        }
    }

    override suspend fun reopenList(listId: String) {
        database.withTransaction {
            val list = listDao.getById(listId) ?: return@withTransaction
            if (list.status == ListStatus.ACTIVE.name) return@withTransaction
            listDao.reopenList(listId, System.currentTimeMillis())
            selectedListId.value = listId
        }
    }

    override suspend fun archiveList(listId: String) {
        database.withTransaction {
            val list = listDao.getById(listId) ?: return@withTransaction
            if (list.status == ListStatus.ACTIVE.name) {
                // Congelamos snapshot antes de archivar si todavía estaba activa.
                finalizeList(listId, null)
            }
            listDao.updateStatus(listId, ListStatus.ARCHIVED.name, System.currentTimeMillis())
            if (selectedListId.value == listId) {
                selectedListId.value = null
            }
            ensureActiveList()
        }
    }

    override suspend fun unarchiveList(listId: String) {
        database.withTransaction {
            val list = listDao.getById(listId) ?: return@withTransaction
            if (list.status != ListStatus.ARCHIVED.name) return@withTransaction
            val targetStatus = if (list.finalizedAt != null) {
                ListStatus.FINALIZED.name
            } else {
                ListStatus.ACTIVE.name
            }
            listDao.updateStatus(listId, targetStatus, System.currentTimeMillis())
        }
    }

    override suspend fun updateRealTicketTotal(listId: String, realTicketTotal: Money?) {
        listDao.updateRealTicketTotal(listId, realTicketTotal?.cents, System.currentTimeMillis())
    }

    override suspend fun duplicateList(sourceListId: String, newName: String?): ShoppingList {
        return database.withTransaction {
            val source = listDao.getById(sourceListId)
                ?: return@withTransaction createNewList(newName)
            val sourceItems = itemDao.getByListId(sourceListId)
            val now = System.currentTimeMillis()
            val newListId = UUID.randomUUID().toString()
            val resolvedName = newName?.trim()?.takeIf { it.isNotEmpty() }
                ?: "${source.name ?: "Compra"} (copia)"

            val newList = ShoppingListEntity(
                id = newListId,
                name = resolvedName,
                status = ListStatus.ACTIVE.name,
                currencyCode = source.currencyCode,
                createdAt = now,
                updatedAt = now,
                finalizedAt = null,
                activePromotionId = source.activePromotionId,
                frozenPromotionJson = null,
                frozenSummaryJson = null,
                realTicketTotalCents = null
            )
            listDao.insert(newList)

            val clonedItems = sourceItems.mapIndexed { index, item ->
                item.copy(
                    id = UUID.randomUUID().toString(),
                    listId = newListId,
                    createdAt = now,
                    sortOrder = (index + 1).toLong()
                )
            }
            if (clonedItems.isNotEmpty()) {
                itemDao.insertAll(clonedItems)
            }

            selectedListId.value = newListId
            newList.toDomain()
        }
    }

    override suspend fun deleteList(listId: String) {
        database.withTransaction {
            listDao.deleteById(listId)
            if (selectedListId.value == listId) {
                selectedListId.value = null
            }
            ensureActiveList()
        }
    }

    private suspend fun seedStarterTagsIfEmpty() {
        val starter = listOf(
            "Almacén" to 0xFF006D5B,
            "Lácteos" to 0xFF1565C0,
            "Limpieza" to 0xFF6A1B9A,
            "Carnicería" to 0xFFC62828,
            "Verdulería" to 0xFF2E7D32
        )
        starter.forEach { (name, color) ->
            if (tagDao.findByNameIgnoreCase(name) == null) {
                tagDao.insert(
                    TagEntity(
                        id = UUID.randomUUID().toString(),
                        name = name,
                        colorHex = color,
                        usageCount = 0
                    )
                )
            }
        }
    }

    private data class SessionMeta(
        val currentList: ShoppingListEntity,
        val allLists: List<ShoppingListEntity>,
        val tags: List<TagEntity>,
        val promotions: List<com.yoplist.app.data.local.db.entity.PaymentPromotionEntity>
    )
}
