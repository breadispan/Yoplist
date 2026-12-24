package com.yoplist.app.ui.shopping

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.yoplist.domain.format.ArsMoneyFormatter
import com.yoplist.domain.model.ListStatus
import com.yoplist.domain.model.Money
import com.yoplist.domain.model.PaymentPromotion
import com.yoplist.domain.model.PromotionType
import com.yoplist.domain.model.PurchaseSummary
import com.yoplist.domain.model.ShoppingList
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PromotionsSheet(
    promotions: List<PaymentPromotion>,
    activePromotion: PaymentPromotion?,
    baseSummary: PurchaseSummary,
    previewCalculator: (PaymentPromotion?) -> PurchaseSummary?,
    onSelectPromotion: (String?) -> Unit,
    onSavePromotion: (
        existingId: String?,
        name: String,
        rawPercent: String,
        rawMaxCap: String,
        type: PromotionType,
        conditions: String
    ) -> Boolean,
    onArchivePromotion: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var showForm by remember { mutableStateOf(false) }
    var editingPromo by remember { mutableStateOf<PaymentPromotion?>(null) }

    var nameInput by remember { mutableStateOf("") }
    var percentInput by remember { mutableStateOf("") }
    var capInput by remember { mutableStateOf("") }
    var conditionsInput by remember { mutableStateOf("") }
    var promoType by remember { mutableStateOf(PromotionType.DIRECT_DISCOUNT) }
    var formError by remember { mutableStateOf<String?>(null) }

    fun openForm(existing: PaymentPromotion?) {
        editingPromo = existing
        nameInput = existing?.name.orEmpty()
        percentInput = existing?.percent?.stripTrailingZeros()?.toPlainString()?.replace('.', ',') ?: ""
        capInput = existing?.maxCap?.toBigDecimal()?.stripTrailingZeros()?.toPlainString()?.replace('.', ',') ?: ""
        conditionsInput = existing?.conditions.orEmpty()
        promoType = existing?.type ?: PromotionType.DIRECT_DISCOUNT
        formError = null
        showForm = true
    }

    val baselineSummary = remember(baseSummary.subtotalAfterIndividual) {
        previewCalculator(null) ?: baseSummary
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (showForm) {
                        if (editingPromo == null) "Nueva promoción" else "Editar promoción"
                    } else {
                        "Medios de pago y promos"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                if (!showForm) {
                    // B1: círculo pequeño con únicamente el signo +.
                    FilledIconButton(
                        onClick = { openForm(null) },
                        shape = CircleShape,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Nueva promoción")
                    }
                }
            }

            if (showForm) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = false,
                        onClick = {
                            nameInput = "Efectivo / Débito 15%"
                            percentInput = "15"
                            capInput = ""
                            promoType = PromotionType.DIRECT_DISCOUNT
                        },
                        label = { Text("15% Directo") }
                    )
                    FilterChip(
                        selected = false,
                        onClick = {
                            nameInput = "Billetera 30%"
                            percentInput = "30"
                            capInput = "5000"
                            promoType = PromotionType.CASHBACK_REBATE
                        },
                        label = { Text("30% Reintegro ($5.000)") }
                    )
                    FilterChip(
                        selected = false,
                        onClick = {
                            nameInput = "Banco 25%"
                            percentInput = "25"
                            capInput = "8000"
                            promoType = PromotionType.CASHBACK_REBATE
                        },
                        label = { Text("25% Reintegro ($8.000)") }
                    )
                }

                OutlinedTextField(
                    value = nameInput,
                    onValueChange = {
                        nameInput = it
                        formError = null
                    },
                    label = { Text("Nombre (ej. Cuenta DNI, Banco X)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = percentInput,
                        onValueChange = {
                            percentInput = it.filter { ch -> ch.isDigit() || ch == ',' || ch == '.' }
                            formError = null
                        },
                        label = { Text("% descuento") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = capInput,
                        onValueChange = {
                            capInput = it.filter { ch -> ch.isDigit() || ch == ',' || ch == '.' }
                            formError = null
                        },
                        label = { Text("Tope $ (opcional)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1.2f)
                    )
                }

                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = promoType == PromotionType.DIRECT_DISCOUNT,
                        onClick = { promoType = PromotionType.DIRECT_DISCOUNT },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                    ) {
                        Text("Descuento en caja")
                    }
                    SegmentedButton(
                        selected = promoType == PromotionType.CASHBACK_REBATE,
                        onClick = { promoType = PromotionType.CASHBACK_REBATE },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                    ) {
                        Text("Reintegro posterior")
                    }
                }

                OutlinedTextField(
                    value = conditionsInput,
                    onValueChange = { conditionsInput = it },
                    label = { Text("Condiciones opcionales (ej. Solo miércoles)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (formError != null) {
                    Text(
                        text = formError.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    OutlinedButton(onClick = { showForm = false }) {
                        Text("Volver")
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val ok = onSavePromotion(
                                editingPromo?.id,
                                nameInput,
                                percentInput,
                                capInput,
                                promoType,
                                conditionsInput
                            )
                            if (ok) {
                                showForm = false
                            } else {
                                formError = "Completá un nombre y un porcentaje entre 1 y 100"
                            }
                        }
                    ) {
                        Text("Guardar y aplicar")
                    }
                }
            } else {
                // Comparador en vivo: Sin promo vs Con promo activa
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Sin promoción:", style = MaterialTheme.typography.bodySmall)
                            Text(
                                ArsMoneyFormatter.format(baselineSummary.subtotalAfterIndividual),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        if (activePromotion != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("En caja (${activePromotion.name}):", style = MaterialTheme.typography.bodySmall)
                                Text(
                                    ArsMoneyFormatter.format(baseSummary.checkoutTotal),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (baseSummary.estimatedCashback > Money.ZERO) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = if (baseSummary.promotionCapReached) {
                                            "Reintegro (tope alcanzado):"
                                        } else {
                                            "Reintegro estimado:"
                                        },
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    Text(
                                        text = "+${ArsMoneyFormatter.format(baseSummary.estimatedCashback)}",
                                        color = MaterialTheme.colorScheme.primary,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                            HorizontalDivider(modifier = Modifier.padding(vertical = 1.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "Costo neto estimado:",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    ArsMoneyFormatter.format(baseSummary.estimatedNetCost),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    item(key = "none") {
                        val selected = activePromotion == null
                        Surface(
                            onClick = {
                                onSelectPromotion(null)
                                onDismiss()
                            },
                            shape = MaterialTheme.shapes.medium,
                            color = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "Sin promoción aplicada",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                )
                                if (selected) {
                                    Icon(Icons.Default.Check, contentDescription = null)
                                }
                            }
                        }
                    }

                    items(promotions, key = { it.id }) { promo ->
                        val selected = activePromotion?.id == promo.id
                        val preview = previewCalculator(promo)
                        val modeLabel = if (promo.type == PromotionType.DIRECT_DISCOUNT) {
                            "Directo"
                        } else {
                            "Reintegro"
                        }
                        val capLabel = promo.maxCap?.let { " · tope ${ArsMoneyFormatter.format(it)}" }.orEmpty()

                        Surface(
                            onClick = {
                                onSelectPromotion(promo.id)
                                onDismiss()
                            },
                            shape = MaterialTheme.shapes.medium,
                            color = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = promo.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                    Text(
                                        text = "${promo.percent.stripTrailingZeros().toPlainString()}% $modeLabel$capLabel",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (preview != null && baseSummary.subtotalAfterIndividual > Money.ZERO) {
                                        Text(
                                            text = "Neto est.: ${ArsMoneyFormatter.format(preview.estimatedNetCost)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                Row {
                                    IconButton(onClick = { openForm(promo) }, modifier = Modifier.size(32.dp)) {
                                        Icon(
                                            Icons.Default.Edit,
                                            contentDescription = "Editar promo",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(onClick = { onArchivePromotion(promo.id) }, modifier = Modifier.size(32.dp)) {
                                        Icon(
                                            Icons.Default.DeleteOutline,
                                            contentDescription = "Archivar promo",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FinalizePurchaseDialog(
    summary: PurchaseSummary,
    onDismiss: () -> Unit,
    onConfirmFinalize: (rawRealTicketTotal: String) -> Boolean
) {
    var ticketInput by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Finalizar compra") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "La lista pasará a solo lectura guardando un snapshot de precios y promociones. Podrás reabrirla si necesitás corregir algo.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "Total en caja estimado: ${ArsMoneyFormatter.format(summary.checkoutTotal)}",
                    fontWeight = FontWeight.SemiBold
                )
                if (summary.estimatedCashback > Money.ZERO) {
                    Text(
                        text = "Costo neto c/ reintegro: ${ArsMoneyFormatter.format(summary.estimatedNetCost)}",
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                OutlinedTextField(
                    value = ticketInput,
                    onValueChange = {
                        ticketInput = it.filter { ch -> ch.isDigit() || ch == ',' || ch == '.' }
                        errorText = null
                    },
                    label = { Text("Ingresa el monto del ticket o finaliza") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    isError = errorText != null,
                    supportingText = errorText?.let { msg -> { Text(msg) } },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val ok = onConfirmFinalize(ticketInput)
                    if (ok) {
                        onDismiss()
                    } else {
                        errorText = "Ingresá un importe válido o dejalo vacío"
                    }
                }
            ) {
                Text("Finalizar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistorySheet(
    allLists: List<ShoppingList>,
    currentListId: String,
    onDismiss: () -> Unit,
    onOpenList: (String) -> Unit,
    onDuplicateList: (String) -> Unit,
    onArchiveList: (String) -> Unit,
    onUnarchiveList: (String) -> Unit,
    onDeleteList: (String) -> Unit
) {
    var selectedStatus by remember { mutableStateOf(ListStatus.FINALIZED) }
    val filteredLists = remember(allLists, selectedStatus) {
        allLists.filter { it.status == selectedStatus }
    }
    val dateFormat = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Historial de compras",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                val tabs = listOf(
                    ListStatus.ACTIVE to "Activas",
                    ListStatus.FINALIZED to "Finalizadas",
                    ListStatus.ARCHIVED to "Archivadas"
                )
                tabs.forEachIndexed { index, (status, label) ->
                    SegmentedButton(
                        selected = selectedStatus == status,
                        onClick = { selectedStatus = status },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = tabs.size)
                    ) {
                        Text(label)
                    }
                }
            }

            if (filteredLists.isEmpty()) {
                Text(
                    text = "No hay listas en esta sección.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 24.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filteredLists, key = { it.id }) { list ->
                        val isCurrent = list.id == currentListId
                        val timestamp = list.finalizedAt ?: list.updatedAt
                        val frozen = list.frozenSummary

                        Card(
                            onClick = {
                                onOpenList(list.id)
                                onDismiss()
                            },
                            colors = CardDefaults.cardColors(
                                containerColor = if (isCurrent) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                }
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = list.name ?: "Compra",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    if (frozen != null) {
                                        Text(
                                            text = ArsMoneyFormatter.format(frozen.checkoutTotal),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }

                                Text(
                                    text = dateFormat.format(Date(timestamp)),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                if (frozen != null) {
                                    val detail = buildString {
                                        append("${frozen.itemCount} ítems")
                                        if (frozen.estimatedCashback > Money.ZERO) {
                                            append(" · Neto ${ArsMoneyFormatter.format(frozen.estimatedNetCost)}")
                                        }
                                        list.realTicketTotal?.let {
                                            append(" · Ticket ${ArsMoneyFormatter.format(it)}")
                                        }
                                    }
                                    Text(
                                        text = detail,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    IconButton(onClick = {
                                        onDuplicateList(list.id)
                                        onDismiss()
                                    }) {
                                        Icon(
                                            Icons.Default.ContentCopy,
                                            contentDescription = "Duplicar lista"
                                        )
                                    }
                                    if (list.status == ListStatus.ARCHIVED) {
                                        IconButton(onClick = { onUnarchiveList(list.id) }) {
                                            Icon(
                                                Icons.Default.Unarchive,
                                                contentDescription = "Desarchivar"
                                            )
                                        }
                                    } else {
                                        IconButton(onClick = { onArchiveList(list.id) }) {
                                            Icon(
                                                Icons.Default.Archive,
                                                contentDescription = "Archivar"
                                            )
                                        }
                                    }
                                    IconButton(onClick = { onDeleteList(list.id) }) {
                                        Icon(
                                            Icons.Default.DeleteOutline,
                                            contentDescription = "Eliminar lista",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
