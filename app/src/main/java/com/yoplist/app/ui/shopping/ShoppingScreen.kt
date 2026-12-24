package com.yoplist.app.ui.shopping

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yoplist.app.ui.shopping.components.FunctionBar
import com.yoplist.app.ui.shopping.components.QuickManualInputBar
import com.yoplist.app.ui.shopping.components.ShoppingItemCard
import com.yoplist.app.ui.shopping.components.TopTotalsHeader
import com.yoplist.domain.model.ShoppingItem
import kotlinx.coroutines.flow.distinctUntilChanged

@Composable
fun ShoppingScreen(
    viewModel: ShoppingViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val keyboardController = LocalSoftwareKeyboardController.current

    var editingItem by remember { mutableStateOf<ShoppingItem?>(null) }
    var showTagsSheet by remember { mutableStateOf(false) }
    var showListsSheet by remember { mutableStateOf(false) }
    var showPromotionsSheet by remember { mutableStateOf(false) }
    var showHistorySheet by remember { mutableStateOf(false) }
    var showFinalizeDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }

    // Card seleccionada con tap mantenido (persistente hasta deseleccionar).
    var selectedItemId by remember { mutableStateOf<String?>(null) }

    // Barra de inserción: colapsada por defecto (solo botón "+").
    var inputBarExpanded by remember { mutableStateOf(false) }

    // Zoom por pinza: 1x a 3x.
    var zoomScale by remember { mutableFloatStateOf(1f) }

    val listState = rememberLazyListState()

    // Al hacer scroll: minimizar la barra de inserción (y el teclado).
    val isScrolling by remember {
        derivedStateOf { listState.isScrollInProgress }
    }
    LaunchedEffect(isScrolling) {
        if (isScrolling) {
            inputBarExpanded = false
            keyboardController?.hide()
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is ShoppingUiEvent.ShowUndoDelete -> {
                    val result = snackbarHostState.showSnackbar(
                        message = "Producto eliminado",
                        actionLabel = "Deshacer",
                        duration = SnackbarDuration.Short
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        viewModel.onUndoDelete(event.record)
                    }
                }

                is ShoppingUiEvent.ShowMessage -> {
                    snackbarHostState.showSnackbar(event.message)
                }

                is ShoppingUiEvent.ItemUpdated -> {
                    editingItem = null
                }

                is ShoppingUiEvent.PromotionSaved -> {
                    showPromotionsSheet = false
                    snackbarHostState.showSnackbar("Promoción guardada")
                }

                is ShoppingUiEvent.ListFinalized -> {
                    showFinalizeDialog = false
                    snackbarHostState.showSnackbar("Compra finalizada (solo lectura)")
                }
            }
        }
    }

    val session = uiState.session
    val isReadOnly = uiState.isReadOnly

    // Visibilidad del IME (teclado) para la barra de funciones (FASE 7):
    // se oculta cuando el teclado está abierto. Se deduce de los insets del IME.
    val imeInsets = WindowInsets.ime
    val isImeVisible = imeInsets.getBottom(LocalDensity.current) > 0

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            if (session != null) {
                TopTotalsHeader(
                    list = session.list,
                    summary = session.summary,
                    activePromotion = session.activePromotion,
                    isReadOnly = isReadOnly,
                    onOpenLists = { showListsSheet = true },
                    onOpenPromotions = { if (!isReadOnly) showPromotionsSheet = true },
                    onFinalizeClick = { showFinalizeDialog = true }
                )
            }
        },
        bottomBar = {
            if (session != null) {
                if (isReadOnly) {
                    ReadOnlyBottomBar(
                        list = session.list,
                        summary = session.summary,
                        onReopen = { viewModel.onReopenList(session.list.id) },
                        onDuplicate = { viewModel.onDuplicateList(session.list.id) },
                        onUpdateRealTicket = { raw ->
                            viewModel.onUpdateRealTicketTotal(session.list.id, raw)
                        }
                    )
                } else {
                    Column {
                        // Nueva barra de funciones: visible con teclado oculto
                        // y barra de inserción restaurada; se oculta al abrir el
                        // teclado o durante el scroll.
                        FunctionBar(
                            isVisible = inputBarExpanded && !isImeVisible,
                            hasSelectedCard = selectedItemId != null,
                            onCaptureClick = { /* Sin acción por ahora (FASE 7). */ },
                            onBarcodesClick = { /* Reservado para escaneo futuro. */ },
                            onTagsClick = { showTagsSheet = true },
                            onOpenHistory = { showHistorySheet = true },
                            onOpenPromotions = { showPromotionsSheet = true },
                            onOpenLists = { showListsSheet = true },
                            onDuplicateList = { viewModel.onDuplicateList(session.list.id) },
                            onFinalize = { showFinalizeDialog = true },
                            onOpenAbout = { showAboutDialog = true }
                        )
                        QuickManualInputBar(
                            draft = uiState.draft,
                            tags = session.allTags,
                            isExpanded = inputBarExpanded,
                            onToggleExpanded = { inputBarExpanded = !inputBarExpanded },
                            onAmountChanged = viewModel::onAmountChanged,
                            onDescriptionChanged = viewModel::onDescriptionChanged,
                            onToggleOptionalDetails = viewModel::onToggleOptionalDetails,
                            onSelectTag = viewModel::onSelectQuickTag,
                            onConfirmAdd = viewModel::onAddManualItem
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        if (uiState.isLoading || session == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else if (session.items.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (isReadOnly) "Compra vacía" else "Tu carrito está vacío",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (isReadOnly) {
                            "Esta lista no tiene productos registrados."
                        } else {
                            "Pulsá + abajo para ir sumando mientras recorrés el súper."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            // Zoom por pinza sobre la lista (1x a 3x). El orden y la distribución
            // de los componentes se conservan; el zoom escala el contenido.
            val scaledHorizontalPadding = (8 * zoomScale).dp
            val scaledVerticalPadding = (6 * zoomScale).dp
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .pointerInput(Unit) {
                        // Solo reacciona a 2+ dedos; el arrastre de un dedo sigue
                        // haciendo scroll y los taps funcionan normal.
                        awaitEachGesture {
                            // Pass Initial: se intercepta antes que el scrollable y las
                            // cards, evitando que el zoom colisione con scroll/taps.
                            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                            do {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                if (event.changes.size >= 2) {
                                    val zoomChange = event.calculateZoom()
                                    if (zoomChange != 1f) {
                                        zoomScale = (zoomScale * zoomChange).coerceIn(1f, 3f)
                                    }
                                    // Con 2+ dedos se consume siempre para que no
                                    // se dispare un tap ni un scroll accidental.
                                    event.changes.forEach { it.consume() }
                                }
                            } while (event.changes.any { it.pressed })
                        }
                    },
                contentPadding = PaddingValues(
                    horizontal = scaledHorizontalPadding,
                    vertical = scaledVerticalPadding
                ),
                verticalArrangement = Arrangement.spacedBy((2 * zoomScale).dp)
            ) {
                items(session.items, key = { it.id }) { item ->
                    val calc = session.summary.itemResults[item.id]
                    ShoppingItemCard(
                        item = item,
                        calculation = calc,
                        isReadOnly = isReadOnly,
                        isSelected = selectedItemId == item.id,
                        zoomScale = zoomScale,
                        listPromotionPercent = session.activePromotion?.percent,
                        onClick = { if (!isReadOnly) editingItem = item },
                        onLongPress = {
                            selectedItemId = if (selectedItemId == item.id) null else item.id
                        },
                        onIncrement = { viewModel.onIncrementQuantity(item) },
                        onDecrement = { viewModel.onDecrementQuantity(item) },
                        onToggleDiscount = { viewModel.onToggleItemDiscount(item.id) },
                        onRaiseToTwo = { viewModel.onRaiseQuantityToTwo(item) },
                        onDelete = { viewModel.onDeleteItem(item.id) }
                    )
                }
            }
        }
    }

    if (session != null) {
        editingItem?.let { target ->
            EditItemSheet(
                item = target,
                allTags = session.allTags,
                allPromotions = session.allPromotions,
                onDismiss = { editingItem = null },
                onSave = { amount, qty, desc, tag, discount, isDiscountActive, individualPromotionId ->
                    viewModel.onUpdateItem(
                        itemId = target.id,
                        rawAmount = amount,
                        rawQuantity = qty,
                        description = desc,
                        tag = tag,
                        discount = discount,
                        isDiscountActive = isDiscountActive,
                        individualPromotionId = individualPromotionId
                    )
                },
                onDelete = {
                    viewModel.onDeleteItem(target.id)
                    editingItem = null
                }
            )
        }

        if (showTagsSheet) {
            TagsManagementSheet(
                tags = session.allTags,
                onDismiss = { showTagsSheet = false },
                onCreateTag = { name -> viewModel.onCreateTag(name) },
                onRenameTag = viewModel::onRenameTag,
                onDeleteTag = viewModel::onDeleteTag
            )
        }

        if (showListsSheet) {
            ListsSheet(
                currentList = session.list,
                activeLists = session.activeLists,
                onDismiss = { showListsSheet = false },
                onSelectList = viewModel::onSelectList,
                onCreateList = viewModel::onCreateNewList,
                onRenameCurrentList = viewModel::onRenameCurrentList
            )
        }

        if (showPromotionsSheet) {
            PromotionsSheet(
                promotions = session.allPromotions,
                activePromotion = session.activePromotion,
                baseSummary = session.summary,
                previewCalculator = viewModel::previewSummaryWithPromotion,
                onSelectPromotion = viewModel::onSelectPromotion,
                onSavePromotion = { id, name, pct, cap, type, cond ->
                    viewModel.onSavePromotion(id, name, pct, cap, type, cond)
                },
                onArchivePromotion = viewModel::onArchivePromotion,
                onDismiss = { showPromotionsSheet = false }
            )
        }

        if (showHistorySheet) {
            HistorySheet(
                allLists = session.allLists,
                currentListId = session.list.id,
                onDismiss = { showHistorySheet = false },
                onOpenList = viewModel::onSelectList,
                onDuplicateList = viewModel::onDuplicateList,
                onArchiveList = viewModel::onArchiveList,
                onUnarchiveList = viewModel::onUnarchiveList,
                onDeleteList = viewModel::onDeleteList
            )
        }

        if (showFinalizeDialog) {
            FinalizePurchaseDialog(
                summary = session.summary,
                onDismiss = { showFinalizeDialog = false },
                onConfirmFinalize = viewModel::onFinalizeCurrentList
            )
        }

        if (showAboutDialog) {
            AboutDialog(onDismiss = { showAboutDialog = false })
        }
    }
}
