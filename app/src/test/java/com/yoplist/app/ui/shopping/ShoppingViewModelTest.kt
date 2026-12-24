package com.yoplist.app.ui.shopping

import com.yoplist.app.data.repository.ActiveShoppingSession
import com.yoplist.app.data.repository.DeletedItemRecord
import com.yoplist.app.data.repository.OperationResult
import com.yoplist.app.data.repository.ShoppingRepository
import com.yoplist.domain.calculator.PurchaseCalculator
import com.yoplist.domain.model.FrozenListSummary
import com.yoplist.domain.model.InputSource
import com.yoplist.domain.model.ItemDiscount
import com.yoplist.domain.model.ListStatus
import com.yoplist.domain.model.Money
import com.yoplist.domain.model.PaymentPromotion
import com.yoplist.domain.model.PromotionType
import com.yoplist.domain.model.ShoppingItem
import com.yoplist.domain.model.ShoppingList
import com.yoplist.domain.model.Tag
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.math.BigDecimal

@OptIn(ExperimentalCoroutinesApi::class)
class ShoppingViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val calculator = PurchaseCalculator()
    private lateinit var fakeRepo: FakeShoppingRepository
    private lateinit var viewModel: ShoppingViewModel

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        fakeRepo = FakeShoppingRepository(calculator)
        viewModel = ShoppingViewModel(fakeRepo, calculator)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `adding valid manual item updates total and clears draft`() = runTest {
        val collector = launch { viewModel.uiState.collect {} }
        advanceUntilIdle()

        viewModel.onAmountChanged("2.500,50")
        viewModel.onDescriptionChanged("Leche")
        viewModel.onAddManualItem()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(1, state.session?.items?.size)
        assertEquals(
            Money.fromBigDecimal(BigDecimal("2500.50")),
            state.session?.summary?.checkoutTotal
        )
        assertEquals("", state.draft.amountInput)
        assertEquals("", state.draft.descriptionInput)
        assertNull(state.draft.amountError)

        collector.cancel()
    }

    @Test
    fun `invalid amount shows error and does not insert item`() = runTest {
        val collector = launch { viewModel.uiState.collect {} }
        advanceUntilIdle()

        viewModel.onAmountChanged("0")
        viewModel.onAddManualItem()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(0, state.session?.items?.size)
        assertNotNull(state.draft.amountError)

        collector.cancel()
    }

    @Test
    fun `name only item is created without price`() = runTest {
        val collector = launch { viewModel.uiState.collect {} }
        advanceUntilIdle()

        viewModel.onAmountChanged("")
        viewModel.onDescriptionChanged("Pan")
        viewModel.onAddManualItem()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(1, state.session?.items?.size)
        val created = state.session?.items?.first()
        assertNotNull(created)
        assertEquals("Pan", created?.description)
        assertNull(created?.unitPrice)
        assertEquals(Money.ZERO, state.session?.summary?.checkoutTotal)
        assertEquals("", state.draft.amountInput)
        assertEquals("", state.draft.descriptionInput)

        collector.cancel()
    }

    @Test
    fun `blank amount without description shows error and does not insert item`() = runTest {
        val collector = launch { viewModel.uiState.collect {} }
        advanceUntilIdle()

        viewModel.onAmountChanged("")
        viewModel.onDescriptionChanged("   ")
        viewModel.onAddManualItem()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(0, state.session?.items?.size)
        assertNotNull(state.draft.amountError)

        collector.cancel()
    }

    @Test
    fun `invalid amount with description shows error and does not insert item`() = runTest {
        val collector = launch { viewModel.uiState.collect {} }
        advanceUntilIdle()

        viewModel.onAmountChanged("0")
        viewModel.onDescriptionChanged("Pan")
        viewModel.onAddManualItem()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(0, state.session?.items?.size)
        assertNotNull(state.draft.amountError)

        collector.cancel()
    }

    @Test
    fun `increment quantity recalculates total and delete supports undo`() = runTest {
        val collector = launch { viewModel.uiState.collect {} }
        val capturedEvents = mutableListOf<ShoppingUiEvent>()
        val eventCollector = launch { viewModel.events.collect { capturedEvents += it } }
        advanceUntilIdle()

        viewModel.onAmountChanged("1000")
        viewModel.onAddManualItem()
        advanceUntilIdle()

        val item = viewModel.uiState.value.session!!.items.first()
        viewModel.onIncrementQuantity(item)
        advanceUntilIdle()
        assertEquals(Money.fromPesos(2_000), viewModel.uiState.value.session?.summary?.checkoutTotal)

        viewModel.onDeleteItem(item.id)
        advanceUntilIdle()
        assertEquals(0, viewModel.uiState.value.session?.items?.size)

        val undoEvent = capturedEvents.filterIsInstance<ShoppingUiEvent.ShowUndoDelete>().first()
        viewModel.onUndoDelete(undoEvent.record)
        advanceUntilIdle()

        assertEquals(1, viewModel.uiState.value.session?.items?.size)
        assertEquals(Money.fromPesos(2_000), viewModel.uiState.value.session?.summary?.checkoutTotal)

        collector.cancel()
        eventCollector.cancel()
    }

    @Test
    fun `saving promotion and item discount recalculates checkout and cashback`() = runTest {
        val collector = launch { viewModel.uiState.collect {} }
        advanceUntilIdle()

        viewModel.onAmountChanged("10000")
        viewModel.onAddManualItem()
        advanceUntilIdle()

        val item = viewModel.uiState.value.session!!.items.first()
        viewModel.onUpdateItem(
            itemId = item.id,
            rawAmount = "10000",
            rawQuantity = "1",
            description = "Café",
            tag = null,
            discount = ItemDiscount.BuyNPayM.TWO_FOR_ONE,
            isDiscountActive = true
        )
        advanceUntilIdle()

        // Con 1 unidad el 2x1 aún no aplica -> $10.000
        assertFalse(viewModel.uiState.value.session!!.summary.itemResults.getValue(item.id).isDiscountApplicable)
        assertEquals(Money.fromPesos(10_000), viewModel.uiState.value.session!!.summary.checkoutTotal)

        viewModel.onRaiseQuantityToTwo(viewModel.uiState.value.session!!.items.first())
        advanceUntilIdle()

        // Al subir a 2 unidades -> $20.000 bruto - $10.000 2x1 = $10.000
        assertTrue(viewModel.uiState.value.session!!.summary.itemResults.getValue(item.id).isDiscountApplicable)
        assertEquals(Money.fromPesos(10_000), viewModel.uiState.value.session!!.summary.checkoutTotal)

        // Aplicamos promoción de reintegro 30% con tope $2.000
        val saved = viewModel.onSavePromotion(
            existingId = null,
            name = "Billetera",
            rawPercent = "30",
            rawMaxCap = "2000",
            type = PromotionType.CASHBACK_REBATE,
            conditions = "",
            applyToCurrentList = true
        )
        assertTrue(saved)
        advanceUntilIdle()

        val summary = viewModel.uiState.value.session!!.summary
        // El ítem tiene 2x1 activo: la promoción de lista NO se acumula con la
        // individual (exclusividad de FASE 1), por lo que no hay reintegro.
        assertEquals(Money.fromPesos(10_000), summary.checkoutTotal)
        assertEquals(Money.ZERO, summary.estimatedCashback)
        assertFalse(summary.promotionCapReached)
        assertEquals(Money.fromPesos(10_000), summary.estimatedNetCost)

        collector.cancel()
    }

    @Test
    fun `finalizing list enables read only mode and reopening restores editing`() = runTest {
        val collector = launch { viewModel.uiState.collect {} }
        advanceUntilIdle()

        viewModel.onAmountChanged("5000")
        viewModel.onAddManualItem()
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isReadOnly)
        assertTrue(viewModel.onFinalizeCurrentList("5100"))
        advanceUntilIdle()

        val finalizedState = viewModel.uiState.value
        assertTrue(finalizedState.isReadOnly)
        assertEquals(ListStatus.FINALIZED, finalizedState.session?.list?.status)
        assertEquals(Money.fromPesos(5_100), finalizedState.session?.list?.realTicketTotal)
        assertNotNull(finalizedState.session?.list?.frozenSummary)

        // En solo lectura no agrega ítems nuevos
        viewModel.onAmountChanged("999")
        viewModel.onAddManualItem()
        advanceUntilIdle()
        assertEquals(1, viewModel.uiState.value.session?.items?.size)

        viewModel.onReopenList(finalizedState.session!!.list.id)
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.isReadOnly)
        assertEquals(ListStatus.ACTIVE, viewModel.uiState.value.session?.list?.status)

        collector.cancel()
    }

    @Test
    fun `rapid quantity increments accumulate atomically`() = runTest {
        val collector = launch { viewModel.uiState.collect {} }
        advanceUntilIdle()

        viewModel.onAmountChanged("1000")
        viewModel.onAddManualItem()
        advanceUntilIdle()

        // Dos toques rápidos consecutivos usando el MISMO ítem capturado antes
        // de que el estado se refresque: la cantidad final debe ser 3, no 2.
        val staleItem = viewModel.uiState.value.session!!.items.first()
        viewModel.onIncrementQuantity(staleItem)
        viewModel.onIncrementQuantity(staleItem)
        advanceUntilIdle()

        assertEquals(
            BigDecimal(3),
            viewModel.uiState.value.session!!.items.first().quantity.stripTrailingZeros()
        )
        assertEquals(Money.fromPesos(3_000), viewModel.uiState.value.session?.summary?.checkoutTotal)

        collector.cancel()
    }

    @Test
    fun `adding item to non active list keeps draft and reports rejection`() = runTest {
        val collector = launch { viewModel.uiState.collect {} }
        val capturedEvents = mutableListOf<ShoppingUiEvent>()
        val eventCollector = launch { viewModel.events.collect { capturedEvents += it } }
        advanceUntilIdle()

        viewModel.onAmountChanged("2500")
        viewModel.onDescriptionChanged("Arroz")
        advanceUntilIdle()

        // Simula la carrera: la lista deja de estar activa antes de que se confirme la escritura.
        fakeRepo.setListStatus(ListStatus.FINALIZED)

        viewModel.onAddManualItem()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(0, state.session?.items?.size)
        // El borrador NO se limpia porque la escritura no se confirmó.
        assertEquals("2500", state.draft.amountInput)
        assertEquals("Arroz", state.draft.descriptionInput)
        assertFalse(state.draft.isSubmitting)
        assertTrue(capturedEvents.any { it is ShoppingUiEvent.ShowMessage })

        collector.cancel()
        eventCollector.cancel()
    }

    private class FakeShoppingRepository(
        private val calculator: PurchaseCalculator
    ) : ShoppingRepository {
        private val listFlow = MutableStateFlow(
            ShoppingList(
                id = "list-1",
                name = "Compra actual",
                status = ListStatus.ACTIVE,
                createdAt = 1L,
                updatedAt = 1L
            )
        )
        private val itemsFlow = MutableStateFlow<List<ShoppingItem>>(emptyList())
        private val tagsFlow = MutableStateFlow(listOf(Tag(id = "t1", name = "Almacén")))
        private val promosFlow = MutableStateFlow<List<PaymentPromotion>>(emptyList())
        private var counter = 0

        fun setListStatus(status: ListStatus) {
            listFlow.value = listFlow.value.copy(status = status)
        }

        override fun observeActiveSession(): Flow<ActiveShoppingSession> =
            combine(listFlow, itemsFlow, tagsFlow, promosFlow) { list, items, tags, promos ->
                val activePromo = promos.firstOrNull { it.id == list.activePromotionId }
                ActiveShoppingSession(
                    list = list,
                    items = items,
                    summary = calculator.calculate(items, activePromo),
                    activePromotion = activePromo,
                    allTags = tags,
                    allPromotions = promos,
                    activeLists = listOf(list).filter { it.status == ListStatus.ACTIVE },
                    allLists = listOf(list)
                )
            }

        override suspend fun ensureActiveList(): ShoppingList = listFlow.value

        override suspend fun selectList(listId: String) = Unit

        override suspend fun createNewList(name: String?): ShoppingList = listFlow.value

        override suspend fun renameList(listId: String, name: String?) {
            listFlow.value = listFlow.value.copy(name = name)
        }

        override suspend fun addItem(
            listId: String,
            unitPrice: Money?,
            quantity: BigDecimal,
            description: String?,
            tag: Tag?,
            inputSource: InputSource
        ): OperationResult {
            if (listFlow.value.status != ListStatus.ACTIVE) return OperationResult.Rejected
            counter += 1
            val newItem = ShoppingItem(
                id = "item-$counter",
                unitPrice = unitPrice,
                quantity = quantity,
                description = description?.trim()?.takeIf { it.isNotEmpty() },
                tagId = tag?.id,
                tagName = tag?.name,
                inputSource = inputSource
            )
            itemsFlow.value = listOf(newItem) + itemsFlow.value
            return OperationResult.Success
        }

        override suspend fun adjustItemQuantity(itemId: String, delta: BigDecimal): OperationResult {
            if (listFlow.value.status != ListStatus.ACTIVE) return OperationResult.Rejected
            val current = itemsFlow.value.firstOrNull { it.id == itemId } ?: return OperationResult.Rejected
            val next = current.quantity.add(delta)
            if (next <= BigDecimal.ZERO) return OperationResult.Rejected
            itemsFlow.value = itemsFlow.value.map {
                if (it.id == itemId) it.copy(quantity = next) else it
            }
            return OperationResult.Success
        }

        override suspend fun setItemQuantity(itemId: String, newQuantity: BigDecimal): OperationResult {
            if (listFlow.value.status != ListStatus.ACTIVE) return OperationResult.Rejected
            if (newQuantity <= BigDecimal.ZERO) return OperationResult.Rejected
            if (itemsFlow.value.none { it.id == itemId }) return OperationResult.Rejected
            itemsFlow.value = itemsFlow.value.map {
                if (it.id == itemId) it.copy(quantity = newQuantity) else it
            }
            return OperationResult.Success
        }

        override suspend fun updateItemDetails(
            itemId: String,
            unitPrice: Money?,
            quantity: BigDecimal,
            description: String?,
            tag: Tag?,
            discount: ItemDiscount?,
            isDiscountActive: Boolean,
            individualPromotionId: String?
        ): OperationResult {
            if (listFlow.value.status != ListStatus.ACTIVE) return OperationResult.Rejected
            if (unitPrice != null && unitPrice <= Money.ZERO) return OperationResult.Rejected
            if (quantity <= BigDecimal.ZERO) return OperationResult.Rejected
            if (itemsFlow.value.none { it.id == itemId }) return OperationResult.Rejected
            itemsFlow.value = itemsFlow.value.map {
                if (it.id == itemId) {
                    it.copy(
                        unitPrice = unitPrice,
                        quantity = quantity,
                        description = description?.trim()?.takeIf { d -> d.isNotEmpty() },
                        tagId = tag?.id,
                        tagName = tag?.name,
                        discount = discount,
                        isDiscountActive = isDiscountActive,
                        individualPromotionId = if (discount != null) null else individualPromotionId
                    )
                } else {
                    it
                }
            }
            return OperationResult.Success
        }

        override suspend fun toggleItemDiscount(itemId: String) {
            if (listFlow.value.status != ListStatus.ACTIVE) return
            itemsFlow.value = itemsFlow.value.map {
                if (it.id == itemId && it.discount != null) {
                    it.copy(isDiscountActive = !it.isDiscountActive)
                } else {
                    it
                }
            }
        }

        override suspend fun setIndividualPromotion(itemId: String, promotionId: String?): OperationResult {
            if (listFlow.value.status != ListStatus.ACTIVE) return OperationResult.Rejected
            if (itemsFlow.value.none { it.id == itemId }) return OperationResult.Rejected
            if (promotionId != null && promosFlow.value.none { it.id == promotionId }) {
                return OperationResult.Rejected
            }
            itemsFlow.value = itemsFlow.value.map {
                if (it.id == itemId) {
                    it.copy(
                        individualPromotionId = promotionId,
                        discount = null,
                        isDiscountActive = true
                    )
                } else {
                    it
                }
            }
            return OperationResult.Success
        }

        override suspend fun deleteItem(itemId: String): DeletedItemRecord? {
            if (listFlow.value.status != ListStatus.ACTIVE) return null
            val found = itemsFlow.value.firstOrNull { it.id == itemId } ?: return null
            itemsFlow.value = itemsFlow.value.filterNot { it.id == itemId }
            return DeletedItemRecord(listFlow.value.id, found, 1L, 1L)
        }

        override suspend fun restoreItem(record: DeletedItemRecord) {
            if (listFlow.value.status != ListStatus.ACTIVE) return
            itemsFlow.value = listOf(record.item) + itemsFlow.value
        }

        override suspend fun createOrGetTag(name: String, colorHex: Long): Tag =
            Tag(id = "t-new", name = name)

        override suspend fun renameTag(tagId: String, newName: String) = Unit

        override suspend fun deleteTag(tagId: String) = Unit

        override suspend fun setListPromotion(listId: String, promotionId: String?): OperationResult {
            if (listFlow.value.status != ListStatus.ACTIVE) return OperationResult.Rejected
            listFlow.value = listFlow.value.copy(activePromotionId = promotionId)
            return OperationResult.Success
        }

        override suspend fun savePromotion(promotion: PaymentPromotion) {
            promosFlow.value = promosFlow.value.filterNot { it.id == promotion.id } + promotion
        }

        override suspend fun archivePromotion(promotionId: String) {
            promosFlow.value = promosFlow.value.filterNot { it.id == promotionId }
        }

        override suspend fun finalizeList(listId: String, realTicketTotal: Money?): OperationResult {
            if (listFlow.value.status != ListStatus.ACTIVE) return OperationResult.Rejected
            val activePromo = promosFlow.value.firstOrNull { it.id == listFlow.value.activePromotionId }
            val summary = calculator.calculate(itemsFlow.value, activePromo)
            listFlow.value = listFlow.value.copy(
                status = ListStatus.FINALIZED,
                finalizedAt = 2L,
                realTicketTotal = realTicketTotal,
                frozenSummary = FrozenListSummary(
                    itemCount = summary.itemCount,
                    totalUnits = summary.totalUnits,
                    grossSubtotal = summary.grossSubtotal,
                    individualDiscountsTotal = summary.individualDiscountsTotal,
                    subtotalAfterIndividual = summary.subtotalAfterIndividual,
                    promotionDiscountApplied = summary.promotionDiscountApplied,
                    estimatedCashback = summary.estimatedCashback,
                    promotionCapReached = summary.promotionCapReached,
                    checkoutTotal = summary.checkoutTotal,
                    estimatedNetCost = summary.estimatedNetCost
                )
            )
            return OperationResult.Success
        }

        override suspend fun reopenList(listId: String) {
            listFlow.value = listFlow.value.copy(
                status = ListStatus.ACTIVE,
                finalizedAt = null,
                frozenSummary = null
            )
        }

        override suspend fun archiveList(listId: String) {
            listFlow.value = listFlow.value.copy(status = ListStatus.ARCHIVED)
        }

        override suspend fun unarchiveList(listId: String) {
            listFlow.value = listFlow.value.copy(status = ListStatus.FINALIZED)
        }

        override suspend fun updateRealTicketTotal(listId: String, realTicketTotal: Money?) {
            listFlow.value = listFlow.value.copy(realTicketTotal = realTicketTotal)
        }

        override suspend fun duplicateList(sourceListId: String, newName: String?): ShoppingList =
            listFlow.value

        override suspend fun deleteList(listId: String) = Unit
    }
}
