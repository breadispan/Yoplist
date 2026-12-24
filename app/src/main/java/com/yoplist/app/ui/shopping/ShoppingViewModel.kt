package com.yoplist.app.ui.shopping

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yoplist.app.data.repository.ActiveShoppingSession
import com.yoplist.app.data.repository.DeletedItemRecord
import com.yoplist.app.data.repository.OperationResult
import com.yoplist.app.data.repository.ShoppingRepository
import com.yoplist.app.ui.theme.TagPalette
import com.yoplist.domain.calculator.PurchaseCalculator
import com.yoplist.domain.format.ArsAmountParser
import com.yoplist.domain.model.InputSource
import com.yoplist.domain.model.ItemDiscount
import com.yoplist.domain.model.ListStatus
import com.yoplist.domain.model.PaymentPromotion
import com.yoplist.domain.model.PromotionType
import com.yoplist.domain.model.PurchaseSummary
import com.yoplist.domain.model.ShoppingItem
import com.yoplist.domain.model.Tag
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.util.UUID
import javax.inject.Inject

data class InputDraftState(
    val amountInput: String = "",
    val descriptionInput: String = "",
    val selectedTagId: String? = null,
    val showOptionalDetails: Boolean = false,
    val amountError: String? = null,
    val isSubmitting: Boolean = false
)

data class ShoppingUiState(
    val isLoading: Boolean = true,
    val session: ActiveShoppingSession? = null,
    val draft: InputDraftState = InputDraftState()
) {
    val isReadOnly: Boolean
        get() = session?.list?.status != ListStatus.ACTIVE
}

sealed interface ShoppingUiEvent {
    data class ShowUndoDelete(val record: DeletedItemRecord) : ShoppingUiEvent
    data class ShowMessage(val message: String) : ShoppingUiEvent

    /** La edición de un ítem se confirmó en la base de datos. */
    data object ItemUpdated : ShoppingUiEvent

    /** La promoción se guardó (y se aplicó a la compra activa, si correspondía). */
    data object PromotionSaved : ShoppingUiEvent

    /** La compra se finalizó y quedó en solo lectura. */
    data object ListFinalized : ShoppingUiEvent
}

@HiltViewModel
class ShoppingViewModel @Inject constructor(
    private val repository: ShoppingRepository,
    private val calculator: PurchaseCalculator
) : ViewModel() {

    private val draftState = MutableStateFlow(InputDraftState())
    private val _events = MutableSharedFlow<ShoppingUiEvent>()
    val events: SharedFlow<ShoppingUiEvent> = _events.asSharedFlow()

    val uiState: StateFlow<ShoppingUiState> = combine(
        repository.observeActiveSession(),
        draftState
    ) { session, draft ->
        ShoppingUiState(
            isLoading = false,
            session = session,
            draft = draft
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ShoppingUiState()
    )

    fun onAmountChanged(raw: String) {
        val filtered = raw.filter { it.isDigit() || it == '.' || it == ',' }
        draftState.update {
            it.copy(
                amountInput = filtered,
                amountError = null
            )
        }
    }

    fun onDescriptionChanged(text: String) {
        draftState.update { it.copy(descriptionInput = text) }
    }

    fun onToggleOptionalDetails() {
        draftState.update { it.copy(showOptionalDetails = !it.showOptionalDetails) }
    }

    fun onSelectQuickTag(tagId: String?) {
        draftState.update {
            val next = if (it.selectedTagId == tagId) null else tagId
            it.copy(selectedTagId = next)
        }
    }

    fun onAddManualItem() {
        val currentSession = uiState.value.session ?: return
        if (currentSession.list.status != ListStatus.ACTIVE) return
        val currentDraft = draftState.value
        if (currentDraft.isSubmitting) return

        // D3: se permite crear el producto con nombre pero sin precio; solo
        // cuando el importe quedó vacío. Un importe inválido sigue siendo error.
        val isAmountBlank = currentDraft.amountInput.isBlank()
        val parsedMoney =
            if (isAmountBlank) null else ArsAmountParser.parsePositiveOrNull(currentDraft.amountInput)
        val hasDescription = currentDraft.descriptionInput.isNotBlank()
        if (parsedMoney == null && (!isAmountBlank || !hasDescription)) {
            draftState.update { it.copy(amountError = "Ingresá un monto válido mayor a 0") }
            return
        }

        val tag = currentDraft.selectedTagId?.let { id ->
            currentSession.allTags.firstOrNull { it.id == id }
        }

        draftState.update { it.copy(isSubmitting = true, amountError = null) }
        viewModelScope.launch {
            val result = repository.addItem(
                listId = currentSession.list.id,
                unitPrice = parsedMoney,
                quantity = BigDecimal.ONE,
                description = currentDraft.descriptionInput,
                tag = tag,
                inputSource = InputSource.MANUAL
            )
            when (result) {
                is OperationResult.Success -> {
                    // El formulario se limpia recién cuando la escritura quedó confirmada.
                    draftState.update {
                        it.copy(
                            amountInput = "",
                            descriptionInput = "",
                            selectedTagId = null,
                            isSubmitting = false
                        )
                    }
                }

                is OperationResult.Rejected -> {
                    draftState.update { it.copy(isSubmitting = false) }
                    _events.emit(
                        ShoppingUiEvent.ShowMessage("La compra ya no está activa; no se guardó el producto")
                    )
                }

                is OperationResult.Failure -> {
                    draftState.update { it.copy(isSubmitting = false) }
                    _events.emit(ShoppingUiEvent.ShowMessage("No se pudo guardar el producto"))
                }
            }
        }
    }

    fun onIncrementQuantity(item: ShoppingItem) {
        viewModelScope.launch {
            // El delta se aplica en el repositorio sobre la cantidad leída de la BD,
            // para que dos toques rápidos no se pisen.
            val result = repository.adjustItemQuantity(item.id, BigDecimal.ONE)
            if (result !is OperationResult.Success) {
                _events.emit(ShoppingUiEvent.ShowMessage("No se pudo actualizar la cantidad"))
            }
        }
    }

    fun onRaiseQuantityToTwo(item: ShoppingItem) {
        if (item.quantity >= BigDecimal(2)) return
        viewModelScope.launch {
            val result = repository.setItemQuantity(item.id, BigDecimal(2))
            if (result !is OperationResult.Success) {
                _events.emit(ShoppingUiEvent.ShowMessage("No se pudo actualizar la cantidad"))
            }
        }
    }

    fun onDecrementQuantity(item: ShoppingItem) {
        viewModelScope.launch {
            val result = repository.adjustItemQuantity(item.id, BigDecimal.ONE.negate())
            if (result is OperationResult.Rejected) {
                // La cantidad ya está en el mínimo permitido (1).
                return@launch
            }
            if (result !is OperationResult.Success) {
                _events.emit(ShoppingUiEvent.ShowMessage("No se pudo actualizar la cantidad"))
            }
        }
    }

    /**
     * Valida la entrada del usuario de forma síncrona y lanza la escritura.
     * Devuelve `true` solo si la validación pasó; el cierre del diálogo se confirma
     * después vía [ShoppingUiEvent.ItemUpdated] / [ShoppingUiEvent.ShowMessage].
     */
    fun onUpdateItem(
        itemId: String,
        rawAmount: String,
        rawQuantity: String,
        description: String,
        tag: Tag?,
        discount: ItemDiscount?,
        isDiscountActive: Boolean,
        individualPromotionId: String? = null
    ): Boolean {
        // D3: el precio es opcional al editar; vacío significa "sin precio".
        val parsedPrice = if (rawAmount.isBlank()) null else ArsAmountParser.parsePositiveOrNull(rawAmount)
        if (rawAmount.isNotBlank() && parsedPrice == null) return false
        val parsedQty = rawQuantity.trim().replace(',', '.').toBigDecimalOrNull()
            ?.takeIf { it > BigDecimal.ZERO } ?: return false

        viewModelScope.launch {
            val result = repository.updateItemDetails(
                itemId = itemId,
                unitPrice = parsedPrice,
                quantity = parsedQty,
                description = description,
                tag = tag,
                discount = discount,
                isDiscountActive = isDiscountActive,
                individualPromotionId = individualPromotionId
            )
            when (result) {
                is OperationResult.Success -> _events.emit(ShoppingUiEvent.ItemUpdated)
                is OperationResult.Rejected -> _events.emit(
                    ShoppingUiEvent.ShowMessage("La compra ya no está activa; no se guardaron los cambios")
                )
                is OperationResult.Failure -> _events.emit(
                    ShoppingUiEvent.ShowMessage("No se pudieron guardar los cambios")
                )
            }
        }
        return true
    }

    fun onToggleItemDiscount(itemId: String) {
        viewModelScope.launch {
            repository.toggleItemDiscount(itemId)
        }
    }

    fun onDeleteItem(itemId: String) {
        viewModelScope.launch {
            val deleted = repository.deleteItem(itemId)
            if (deleted != null) {
                _events.emit(ShoppingUiEvent.ShowUndoDelete(deleted))
            }
        }
    }

    fun onUndoDelete(record: DeletedItemRecord) {
        viewModelScope.launch {
            repository.restoreItem(record)
        }
    }

    fun onCreateTag(name: String, assignToQuickInput: Boolean = false) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            val existingTags = uiState.value.session?.allTags.orEmpty()
            // Color rotativo de la paleta desaturada, evitando repetir el último usado.
            val nextColor = TagPalette[existingTags.size % TagPalette.size]
            val created = repository.createOrGetTag(clean, nextColor)
            if (assignToQuickInput) {
                draftState.update { it.copy(selectedTagId = created.id) }
            }
        }
    }

    fun onRenameTag(tagId: String, newName: String) {
        viewModelScope.launch {
            repository.renameTag(tagId, newName)
        }
    }

    fun onDeleteTag(tagId: String) {
        viewModelScope.launch {
            repository.deleteTag(tagId)
            draftState.update {
                if (it.selectedTagId == tagId) it.copy(selectedTagId = null) else it
            }
        }
    }

    fun previewSummaryWithPromotion(promotion: PaymentPromotion?): PurchaseSummary? {
        val session = uiState.value.session ?: return null
        return calculator.calculate(session.items, promotion)
    }

    fun onSelectPromotion(promotionId: String?) {
        val listId = uiState.value.session?.list?.id ?: return
        viewModelScope.launch {
            val result = repository.setListPromotion(listId, promotionId)
            if (result !is OperationResult.Success) {
                _events.emit(ShoppingUiEvent.ShowMessage("No se pudo aplicar la promoción"))
            }
        }
    }

    /**
     * Valida la entrada del usuario de forma síncrona y lanza la escritura.
     * Devuelve `true` solo si la validación pasó; el cierre del formulario se confirma
     * después vía [ShoppingUiEvent.PromotionSaved] / [ShoppingUiEvent.ShowMessage].
     */
    fun onSavePromotion(
        existingId: String?,
        name: String,
        rawPercent: String,
        rawMaxCap: String,
        type: PromotionType,
        conditions: String,
        applyToCurrentList: Boolean = true
    ): Boolean {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return false
        val percent = rawPercent.trim().replace(',', '.').toBigDecimalOrNull()
            ?.takeIf { it > BigDecimal.ZERO && it <= BigDecimal(100) } ?: return false

        val maxCap = if (rawMaxCap.isBlank()) {
            null
        } else {
            ArsAmountParser.parsePositiveOrNull(rawMaxCap) ?: return false
        }

        val promotion = PaymentPromotion(
            id = existingId ?: UUID.randomUUID().toString(),
            name = cleanName,
            percent = percent,
            maxCap = maxCap,
            type = type,
            conditions = conditions.trim().takeIf { it.isNotEmpty() }
        )

        viewModelScope.launch {
            repository.savePromotion(promotion)
            val session = uiState.value.session
            if (applyToCurrentList && session?.list?.status == ListStatus.ACTIVE) {
                val applied = repository.setListPromotion(session.list.id, promotion.id)
                if (applied !is OperationResult.Success) {
                    _events.emit(
                        ShoppingUiEvent.ShowMessage("La promoción se guardó pero no se pudo aplicar a la compra")
                    )
                    return@launch
                }
            }
            _events.emit(ShoppingUiEvent.PromotionSaved)
        }
        return true
    }

    fun onArchivePromotion(promotionId: String) {
        val session = uiState.value.session
        viewModelScope.launch {
            if (session?.list?.activePromotionId == promotionId &&
                session.list.status == ListStatus.ACTIVE
            ) {
                repository.setListPromotion(session.list.id, null)
            }
            repository.archivePromotion(promotionId)
        }
    }

    /**
     * Valida la entrada del usuario de forma síncrona y lanza la escritura.
     * Devuelve `true` solo si la validación pasó; el cierre del diálogo se confirma
     * después vía [ShoppingUiEvent.ListFinalized] / [ShoppingUiEvent.ShowMessage].
     */
    fun onFinalizeCurrentList(rawRealTicketTotal: String): Boolean {
        val session = uiState.value.session ?: return false
        if (session.list.status != ListStatus.ACTIVE) return false

        val realTicket = if (rawRealTicketTotal.isBlank()) {
            null
        } else {
            ArsAmountParser.parsePositiveOrNull(rawRealTicketTotal) ?: return false
        }

        viewModelScope.launch {
            val result = repository.finalizeList(session.list.id, realTicket)
            when (result) {
                is OperationResult.Success -> _events.emit(ShoppingUiEvent.ListFinalized)
                is OperationResult.Rejected -> _events.emit(
                    ShoppingUiEvent.ShowMessage("La compra ya no está activa; no se pudo finalizar")
                )
                is OperationResult.Failure -> _events.emit(
                    ShoppingUiEvent.ShowMessage("No se pudo finalizar la compra")
                )
            }
        }
        return true
    }

    fun onReopenList(listId: String) {
        viewModelScope.launch {
            repository.reopenList(listId)
            _events.emit(ShoppingUiEvent.ShowMessage("Compra reabierta para edición"))
        }
    }

    fun onArchiveList(listId: String) {
        viewModelScope.launch {
            repository.archiveList(listId)
            _events.emit(ShoppingUiEvent.ShowMessage("Compra archivada"))
        }
    }

    fun onUnarchiveList(listId: String) {
        viewModelScope.launch {
            repository.unarchiveList(listId)
        }
    }

    fun onUpdateRealTicketTotal(listId: String, rawRealTicketTotal: String): Boolean {
        val realTicket = if (rawRealTicketTotal.isBlank()) {
            null
        } else {
            ArsAmountParser.parsePositiveOrNull(rawRealTicketTotal) ?: return false
        }
        viewModelScope.launch {
            repository.updateRealTicketTotal(listId, realTicket)
        }
        return true
    }

    fun onDuplicateList(listId: String) {
        viewModelScope.launch {
            repository.duplicateList(listId)
            _events.emit(ShoppingUiEvent.ShowMessage("Lista duplicada como compra activa"))
        }
    }

    fun onDeleteList(listId: String) {
        viewModelScope.launch {
            repository.deleteList(listId)
        }
    }

    fun onCreateNewList(name: String?) {
        viewModelScope.launch {
            repository.createNewList(name)
        }
    }

    fun onSelectList(listId: String) {
        viewModelScope.launch {
            repository.selectList(listId)
        }
    }

    fun onRenameCurrentList(name: String) {
        val listId = uiState.value.session?.list?.id ?: return
        viewModelScope.launch {
            repository.renameList(listId, name)
        }
    }
}
