package com.yoplist.app.ui.shopping

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yoplist.domain.format.ArsMoneyFormatter
import com.yoplist.domain.format.DiscountFormatter
import com.yoplist.domain.model.ItemCalculationResult
import com.yoplist.domain.model.ItemDiscount
import com.yoplist.domain.model.ListStatus
import com.yoplist.domain.model.Money
import com.yoplist.domain.model.PaymentPromotion
import com.yoplist.domain.model.PromotionType
import com.yoplist.domain.model.PurchaseSummary
import com.yoplist.domain.model.ShoppingItem
import com.yoplist.domain.model.ShoppingList
import com.yoplist.domain.model.Tag
import java.math.BigDecimal

@Composable
fun ShoppingScreen(
    viewModel: ShoppingViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var editingItem by remember { mutableStateOf<ShoppingItem?>(null) }
    var showTagsSheet by remember { mutableStateOf(false) }
    var showListsSheet by remember { mutableStateOf(false) }
    var showPromotionsSheet by remember { mutableStateOf(false) }
    var showHistorySheet by remember { mutableStateOf(false) }
    var showFinalizeDialog by remember { mutableStateOf(false) }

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
            }
        }
    }

    val session = uiState.session
    val isReadOnly = uiState.isReadOnly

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
                    onOpenHistory = { showHistorySheet = true },
                    onOpenTags = { showTagsSheet = true },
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
                    QuickManualInputBar(
                        draft = uiState.draft,
                        tags = session.allTags,
                        onAmountChanged = viewModel::onAmountChanged,
                        onDescriptionChanged = viewModel::onDescriptionChanged,
                        onToggleOptionalDetails = viewModel::onToggleOptionalDetails,
                        onSelectTag = viewModel::onSelectQuickTag,
                        onConfirmAdd = viewModel::onAddManualItem
                    )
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
                            "Ingresá el primer importe abajo para ir sumando mientras recorrés el súper."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(session.items, key = { it.id }) { item ->
                    val calc = session.summary.itemResults[item.id]
                    ShoppingItemCard(
                        item = item,
                        calculation = calc,
                        isReadOnly = isReadOnly,
                        onClick = { if (!isReadOnly) editingItem = item },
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
                onDismiss = { editingItem = null },
                onSave = { amount, qty, desc, tag, discount, isDiscountActive ->
                    viewModel.onUpdateItem(
                        itemId = target.id,
                        rawAmount = amount,
                        rawQuantity = qty,
                        description = desc,
                        tag = tag,
                        discount = discount,
                        isDiscountActive = isDiscountActive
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
    }
}

@Composable
private fun TopTotalsHeader(
    list: ShoppingList,
    summary: PurchaseSummary,
    activePromotion: PaymentPromotion?,
    isReadOnly: Boolean,
    onOpenLists: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenTags: () -> Unit,
    onOpenPromotions: () -> Unit,
    onFinalizeClick: () -> Unit
) {
    Surface(
        tonalElevation = 3.dp,
        shadowElevation = 2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onOpenLists,
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    Icon(Icons.AutoMirrored.Filled.List, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = list.name ?: "Compra actual",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onOpenHistory) {
                        Icon(Icons.Default.History, contentDescription = "Historial")
                    }
                    IconButton(onClick = onOpenTags) {
                        Icon(
                            Icons.AutoMirrored.Filled.Label,
                            contentDescription = "Administrar etiquetas"
                        )
                    }
                    if (!isReadOnly && summary.itemCount > 0) {
                        FilledTonalButton(
                            onClick = onFinalizeClick,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                Icons.Default.CheckCircleOutline,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("Cerrar")
                        }
                    }
                }
            }

            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Total en caja",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "${summary.itemCount} ítems · ${summary.totalUnits.stripTrailingZeros().toPlainString()} u.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                            )
                        }

                        Text(
                            text = ArsMoneyFormatter.format(summary.checkoutTotal),
                            style = MaterialTheme.typography.headlineMedium.merge(
                                TextStyle(fontFeatureSettings = "tnum")
                            ),
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }

                    if (summary.individualDiscountsTotal > Money.ZERO) {
                        Text(
                            text = "Ahorro en productos: -${ArsMoneyFormatter.format(summary.individualDiscountsTotal)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.9f)
                        )
                    }

                    if (summary.promotionDiscountApplied > Money.ZERO) {
                        val capTag = if (summary.promotionCapReached) " (tope alcanzado)" else ""
                        Text(
                            text = "Desc. medio de pago: -${ArsMoneyFormatter.format(summary.promotionDiscountApplied)}$capTag",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.9f)
                        )
                    }

                    if (summary.estimatedCashback > Money.ZERO) {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.15f)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val capNote = if (summary.promotionCapReached) " (tope)" else ""
                            Text(
                                text = "Reintegro est.$capNote: +${ArsMoneyFormatter.format(summary.estimatedCashback)}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "Neto: ${ArsMoneyFormatter.format(summary.estimatedNetCost)}",
                                style = MaterialTheme.typography.titleSmall.merge(
                                    TextStyle(fontFeatureSettings = "tnum")
                                ),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }

                    AssistChip(
                        onClick = onOpenPromotions,
                        enabled = !isReadOnly,
                        leadingIcon = {
                            Icon(
                                Icons.Default.LocalOffer,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = {
                            val promoLabel = if (activePromotion == null) {
                                if (isReadOnly) "Sin promoción aplicada" else "Aplicar promo de medio de pago"
                            } else {
                                val pct = activePromotion.percent.stripTrailingZeros().toPlainString()
                                val kind = if (activePromotion.type == PromotionType.DIRECT_DISCOUNT) "directo" else "reintegro"
                                "${activePromotion.name} ($pct% $kind)"
                            }
                            Text(
                                text = promoLabel,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ShoppingItemCard(
    item: ShoppingItem,
    calculation: ItemCalculationResult?,
    isReadOnly: Boolean,
    onClick: () -> Unit,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
    onToggleDiscount: () -> Unit,
    onRaiseToTwo: () -> Unit,
    onDelete: () -> Unit
) {
    val grossTotal = calculation?.grossLineTotal ?: item.unitPrice
    val netTotal = calculation?.netLineTotal ?: item.unitPrice
    val hasAppliedDiscount = (calculation?.discountAmount ?: Money.ZERO) > Money.ZERO
    val canDecrement = !isReadOnly && item.quantity > BigDecimal.ONE
    val needsTwoUnits = item.discount != null &&
        item.isDiscountActive &&
        (item.discount is ItemDiscount.TwoForOne || item.discount is ItemDiscount.SecondUnitPercentage) &&
        item.quantity < BigDecimal(2)

    Card(
        onClick = onClick,
        enabled = !isReadOnly,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.description ?: "Producto sin descripción",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        color = if (item.description != null) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        if (item.tagName != null) {
                            AssistChip(
                                onClick = onClick,
                                enabled = !isReadOnly,
                                label = { Text(item.tagName.orEmpty()) }
                            )
                        }

                        item.discount?.let { disc ->
                            FilterChip(
                                selected = item.isDiscountActive,
                                onClick = { if (!isReadOnly) onToggleDiscount() },
                                label = { Text(DiscountFormatter.shortLabel(disc)) }
                            )
                        }

                        if (!isReadOnly && needsTwoUnits) {
                            AssistChip(
                                onClick = onRaiseToTwo,
                                label = { Text("Subir a 2 u.") }
                            )
                        }
                    }
                }

                Spacer(Modifier.width(12.dp))

                Column(horizontalAlignment = Alignment.End) {
                    if (hasAppliedDiscount) {
                        Text(
                            text = ArsMoneyFormatter.format(grossTotal),
                            style = MaterialTheme.typography.labelSmall.merge(
                                TextStyle(
                                    fontFeatureSettings = "tnum",
                                    textDecoration = TextDecoration.LineThrough
                                )
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = ArsMoneyFormatter.format(netTotal),
                        style = MaterialTheme.typography.titleMedium.merge(
                            TextStyle(fontFeatureSettings = "tnum")
                        ),
                        fontWeight = FontWeight.Bold
                    )
                    if (item.quantity != BigDecimal.ONE) {
                        Text(
                            text = "${ArsMoneyFormatter.format(item.unitPrice)} c/u",
                            style = MaterialTheme.typography.labelSmall.merge(
                                TextStyle(fontFeatureSettings = "tnum")
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalIconButton(
                        onClick = onDecrement,
                        enabled = canDecrement,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(Icons.Default.Remove, contentDescription = "Restar cantidad")
                    }

                    Text(
                        text = item.quantity.stripTrailingZeros().toPlainString(),
                        style = MaterialTheme.typography.titleMedium.merge(
                            TextStyle(fontFeatureSettings = "tnum")
                        ),
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )

                    FilledTonalIconButton(
                        onClick = onIncrement,
                        enabled = !isReadOnly,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Sumar cantidad")
                    }
                }

                if (!isReadOnly) {
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Eliminar producto",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReadOnlyBottomBar(
    list: ShoppingList,
    summary: PurchaseSummary,
    onReopen: () -> Unit,
    onDuplicate: () -> Unit,
    onUpdateRealTicket: (String) -> Boolean
) {
    var ticketText by remember(list.id, list.realTicketTotal) {
        mutableStateOf(
            list.realTicketTotal?.toBigDecimal()?.stripTrailingZeros()?.toPlainString()?.replace('.', ',')
                .orEmpty()
        )
    }
    var ticketError by remember { mutableStateOf<String?>(null) }

    Surface(tonalElevation = 6.dp, shadowElevation = 8.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = if (list.status == ListStatus.ARCHIVED) {
                    "Compra archivada (solo lectura)"
                } else {
                    "Compra finalizada (solo lectura)"
                },
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = ticketText,
                    onValueChange = {
                        ticketText = it.filter { ch -> ch.isDigit() || ch == ',' || ch == '.' }
                        ticketError = null
                    },
                    label = { Text("Ticket real ($)") },
                    isError = ticketError != null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                    onClick = {
                        if (!onUpdateRealTicket(ticketText)) {
                            ticketError = "Inválido"
                        }
                    },
                    modifier = Modifier.height(52.dp)
                ) {
                    Text("Guardar")
                }
            }

            list.realTicketTotal?.let { real ->
                val diff = real - summary.checkoutTotal
                val diffLabel = when {
                    diff > Money.ZERO -> "+${ArsMoneyFormatter.format(diff)} sobre lo estimado"
                    diff < Money.ZERO -> "${ArsMoneyFormatter.format(diff)} respecto a lo estimado"
                    else -> "Coincide exacto con lo estimado"
                }
                Text(
                    text = diffLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onReopen,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Reabrir")
                }
                Button(
                    onClick = onDuplicate,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Duplicar")
                }
            }
        }
    }
}

@Composable
private fun QuickManualInputBar(
    draft: InputDraftState,
    tags: List<Tag>,
    onAmountChanged: (String) -> Unit,
    onDescriptionChanged: (String) -> Unit,
    onToggleOptionalDetails: () -> Unit,
    onSelectTag: (String?) -> Unit,
    onConfirmAdd: () -> Unit
) {
    Surface(
        tonalElevation = 6.dp,
        shadowElevation = 8.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            HorizontalDivider(thickness = 0.5.dp)

            AnimatedVisibility(visible = draft.showOptionalDetails) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = draft.descriptionInput,
                        onValueChange = onDescriptionChanged,
                        label = { Text("Detalle opcional (ej. leche, arroz)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (tags.isNotEmpty()) {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(tags, key = { it.id }) { tag ->
                                FilterChip(
                                    selected = draft.selectedTagId == tag.id,
                                    onClick = { onSelectTag(tag.id) },
                                    label = { Text(tag.name) }
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onToggleOptionalDetails,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = if (draft.showOptionalDetails) {
                            Icons.Default.ExpandMore
                        } else {
                            Icons.Default.ExpandLess
                        },
                        contentDescription = "Detalle y etiqueta opcional"
                    )
                }

                OutlinedTextField(
                    value = draft.amountInput,
                    onValueChange = onAmountChanged,
                    placeholder = { Text("Importe (ej. 2.450,50)") },
                    prefix = { Text("$ ") },
                    isError = draft.amountError != null,
                    supportingText = draft.amountError?.let { err -> { Text(err) } },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { onConfirmAdd() }
                    ),
                    textStyle = MaterialTheme.typography.titleMedium.merge(
                        TextStyle(fontFeatureSettings = "tnum")
                    ),
                    modifier = Modifier.weight(1f)
                )

                Button(
                    onClick = onConfirmAdd,
                    enabled = !draft.isSubmitting && draft.amountInput.isNotBlank(),
                    modifier = Modifier.height(54.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Sumar")
                }
            }
        }
    }
}
