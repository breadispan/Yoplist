package com.yoplist.app.ui.shopping

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.yoplist.domain.format.ArsAmountParser
import com.yoplist.domain.model.ItemDiscount
import com.yoplist.domain.model.PaymentPromotion
import com.yoplist.domain.model.ShoppingItem
import com.yoplist.domain.model.ShoppingList
import com.yoplist.domain.model.Tag
import kotlinx.coroutines.launch
import java.math.BigDecimal

private enum class DiscountEditorMode(val label: String) {
    NONE("Sin desc."),
    PERCENTAGE("%"),
    FIXED("$ Fijo"),
    SECOND_UNIT("% 2da u."),
    THIRD_UNIT("% 3ra u."),
    TWO_FOR_ONE("2x1"),
    THREE_FOR_TWO("3x2")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun EditItemSheet(
    item: ShoppingItem,
    allTags: List<Tag>,
    allPromotions: List<PaymentPromotion>,
    onDismiss: () -> Unit,
    onSave: (
        rawAmount: String,
        rawQty: String,
        description: String,
        tag: Tag?,
        discount: ItemDiscount?,
        isDiscountActive: Boolean,
        individualPromotionId: String?
    ) -> Boolean,
    onDelete: () -> Unit
) {
    var amountText by remember(item.id) {
        mutableStateOf(
            item.unitPrice?.toBigDecimal()?.stripTrailingZeros()?.toPlainString()
                ?.replace('.', ',') ?: ""
        )
    }
    var qtyText by remember(item.id) {
        mutableStateOf(item.quantity.stripTrailingZeros().toPlainString().replace('.', ','))
    }
    var descriptionText by remember(item.id) { mutableStateOf(item.description.orEmpty()) }
    var selectedTagId by remember(item.id) { mutableStateOf(item.tagId) }

    var discountMode by remember(item.id) {
        mutableStateOf(
            when (val d = item.discount) {
                null -> DiscountEditorMode.NONE
                is ItemDiscount.Percentage -> DiscountEditorMode.PERCENTAGE
                is ItemDiscount.FixedAmount -> DiscountEditorMode.FIXED
                is ItemDiscount.SecondUnitPercentage -> DiscountEditorMode.SECOND_UNIT
                is ItemDiscount.ThirdUnitPercentage -> DiscountEditorMode.THIRD_UNIT
                is ItemDiscount.BuyNPayM -> when (d.buy to d.pay) {
                    3 to 2 -> DiscountEditorMode.THREE_FOR_TWO
                    else -> DiscountEditorMode.TWO_FOR_ONE
                }
            }
        )
    }
    var discountValueText by remember(item.id) {
        mutableStateOf(
            when (val d = item.discount) {
                is ItemDiscount.Percentage -> d.percent.stripTrailingZeros().toPlainString().replace('.', ',')
                is ItemDiscount.FixedAmount -> d.amount.toBigDecimal().stripTrailingZeros().toPlainString().replace('.', ',')
                is ItemDiscount.SecondUnitPercentage -> d.percent.stripTrailingZeros().toPlainString().replace('.', ',')
                is ItemDiscount.ThirdUnitPercentage -> d.percent.stripTrailingZeros().toPlainString().replace('.', ',')
                else -> ""
            }
        )
    }
    var fixedPerUnit by remember(item.id) {
        mutableStateOf((item.discount as? ItemDiscount.FixedAmount)?.perUnit ?: false)
    }
    var isDiscountActive by remember(item.id) { mutableStateOf(item.isDiscountActive) }
    var selectedIndividualPromotionId by remember(item.id) {
        mutableStateOf(item.individualPromotionId)
    }
    var showTagsSection by remember { mutableStateOf(false) }
    // E: la sección de promoción individual está contraída por defecto.
    var showPromotionSection by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val bringIntoViewRequester = remember { BringIntoViewRequester() }
    val scope = rememberCoroutineScope()

    fun buildDiscountOrError(): Pair<ItemDiscount?, String?> {
        val rawNum = discountValueText.trim().replace(',', '.')
        return when (discountMode) {
            DiscountEditorMode.NONE -> null to null
            DiscountEditorMode.TWO_FOR_ONE -> ItemDiscount.BuyNPayM.TWO_FOR_ONE to null
            DiscountEditorMode.THREE_FOR_TWO -> ItemDiscount.BuyNPayM(buy = 3, pay = 2) to null
            DiscountEditorMode.PERCENTAGE -> {
                val pct = rawNum.toBigDecimalOrNull()
                    ?.takeIf { it > BigDecimal.ZERO && it <= BigDecimal(100) }
                if (pct == null) null to "Ingresá un porcentaje válido (1 a 100)"
                else ItemDiscount.Percentage(pct) to null
            }

            DiscountEditorMode.SECOND_UNIT -> {
                val pct = rawNum.toBigDecimalOrNull()
                    ?.takeIf { it > BigDecimal.ZERO && it <= BigDecimal(100) }
                if (pct == null) null to "Ingresá un porcentaje válido para la 2da unidad (1 a 100)"
                else ItemDiscount.SecondUnitPercentage(pct) to null
            }

            DiscountEditorMode.THIRD_UNIT -> {
                val pct = rawNum.toBigDecimalOrNull()
                    ?.takeIf { it > BigDecimal.ZERO && it <= BigDecimal(100) }
                if (pct == null) null to "Ingresá un porcentaje válido para la 3ra unidad (1 a 100)"
                else ItemDiscount.ThirdUnitPercentage(pct) to null
            }

            DiscountEditorMode.FIXED -> {
                val money = ArsAmountParser.parsePositiveOrNull(discountValueText)
                if (money == null) null to "Ingresá un importe de descuento válido"
                else ItemDiscount.FixedAmount(money, perUnit = fixedPerUnit) to null
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        contentWindowInsets = { WindowInsets.ime }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 2.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Editar producto",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onDelete) {
                        Icon(
                            Icons.Default.DeleteOutline,
                            contentDescription = "Eliminar",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                    IconButton(
                        onClick = {
                            val (discount, discountErr) = buildDiscountOrError()
                            if (discountErr != null) {
                                validationError = discountErr
                                return@IconButton
                            }
                            val tag = selectedTagId?.let { id -> allTags.firstOrNull { it.id == id } }
                            val saved = onSave(
                                amountText,
                                qtyText,
                                descriptionText,
                                tag,
                                discount,
                                isDiscountActive,
                                selectedIndividualPromotionId
                            )
                            if (saved) {
                                onDismiss()
                            } else {
                                validationError = "Revisá que precio y cantidad sean mayores a 0"
                            }
                        }
                    ) {
                        Icon(
                            Icons.Default.Check,
                            contentDescription = "Guardar",
                            modifier = Modifier.size(32.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            OutlinedTextField(
                value = descriptionText,
                onValueChange = { descriptionText = it },
                label = { Text("Nombre del producto") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = {
                        amountText = it.filter { ch -> ch.isDigit() || ch == ',' || ch == '.' }
                        validationError = null
                    },
                    label = { Text("Precio unitario ($)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1.4f)
                )

                OutlinedTextField(
                    value = qtyText,
                    onValueChange = {
                        qtyText = it.filter { ch -> ch.isDigit() || ch == ',' || ch == '.' }
                        validationError = null
                    },
                    label = { Text("Cantidad") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            // --- Promoción / descuento individual (segunda posición, plegable) ---
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .bringIntoViewRequester(bringIntoViewRequester),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (showPromotionSection) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        contentDescription = if (showPromotionSection) {
                            "Contraer promoción individual"
                        } else {
                            "Expandir promoción individual"
                        },
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(24.dp)
                            .clickable {
                                val expanding = !showPromotionSection
                                showPromotionSection = expanding
                                if (expanding) {
                                    scope.launch {
                                        sheetState.expand()
                                        bringIntoViewRequester.bringIntoView()
                                    }
                                }
                            }
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Promoción / descuento individual",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (showPromotionSection &&
                    (discountMode != DiscountEditorMode.NONE || selectedIndividualPromotionId != null)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (isDiscountActive) "Activo" else "Pausado",
                            style = MaterialTheme.typography.labelMedium
                        )
                        Spacer(Modifier.width(6.dp))
                        Switch(
                            checked = isDiscountActive,
                            onCheckedChange = { isDiscountActive = it }
                        )
                    }
                }
            }

            if (showPromotionSection) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                DiscountEditorMode.entries.forEach { mode ->
                    FilterChip(
                        selected = discountMode == mode,
                        onClick = {
                            discountMode = mode
                            selectedIndividualPromotionId = null
                            validationError = null
                            if ((mode == DiscountEditorMode.SECOND_UNIT ||
                                    mode == DiscountEditorMode.THIRD_UNIT) &&
                                discountValueText.isBlank()
                            ) {
                                discountValueText = "70"
                            }
                        },
                        label = { Text(mode.label) }
                    )
                }
            }

            if (discountMode == DiscountEditorMode.PERCENTAGE ||
                discountMode == DiscountEditorMode.FIXED ||
                discountMode == DiscountEditorMode.SECOND_UNIT ||
                discountMode == DiscountEditorMode.THIRD_UNIT
            ) {
                OutlinedTextField(
                    value = discountValueText,
                    onValueChange = {
                        discountValueText = it.filter { ch -> ch.isDigit() || ch == ',' || ch == '.' }
                        validationError = null
                    },
                    label = {
                        Text(
                            when (discountMode) {
                                DiscountEditorMode.PERCENTAGE -> "Porcentaje de descuento (%)"
                                DiscountEditorMode.SECOND_UNIT -> "Descuento en 2da unidad (%)"
                                DiscountEditorMode.THIRD_UNIT -> "Descuento en 3ra unidad (%)"
                                DiscountEditorMode.FIXED -> "Importe a descontar ($)"
                                else -> ""
                            }
                        )
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (discountMode == DiscountEditorMode.FIXED) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Checkbox(
                        checked = fixedPerUnit,
                        onCheckedChange = { fixedPerUnit = it }
                    )
                    Text(
                        text = "Aplicar descuento por cada unidad",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            if ((discountMode == DiscountEditorMode.TWO_FOR_ONE ||
                    discountMode == DiscountEditorMode.THREE_FOR_TWO ||
                    discountMode == DiscountEditorMode.SECOND_UNIT ||
                    discountMode == DiscountEditorMode.THIRD_UNIT) &&
                (qtyText.replace(',', '.').toBigDecimalOrNull() ?: BigDecimal.ONE) <
                (if (discountMode == DiscountEditorMode.THIRD_UNIT) BigDecimal(3) else BigDecimal(2))
            ) {
                Text(
                    text = "Requiere ${if (discountMode == DiscountEditorMode.THIRD_UNIT) "3" else "2"} o más unidades para aplicarse.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            if (allPromotions.isNotEmpty()) {
                Text(
                    text = "O promoción del catálogo (excluye lo anterior)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    allPromotions.forEach { promo ->
                        FilterChip(
                            selected = selectedIndividualPromotionId == promo.id,
                            onClick = {
                                selectedIndividualPromotionId =
                                    if (selectedIndividualPromotionId == promo.id) null else promo.id
                                if (selectedIndividualPromotionId != null) {
                                    discountMode = DiscountEditorMode.NONE
                                }
                                validationError = null
                            },
                            label = {
                                Text("${promo.name} ${promo.percent.stripTrailingZeros().toPlainString()}%")
                            }
                        )
                    }
                }
            }
            } // fin showPromotionSection

            // --- Etiquetas (tercera posición, plegable por icono y por scroll) ---
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Etiqueta",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                IconButton(onClick = { showTagsSection = !showTagsSection }) {
                    Icon(
                        Icons.AutoMirrored.Filled.Label,
                        contentDescription = "Desplegar etiquetas",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (showTagsSection) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    // Etiqueta vacía por defecto: texto "producto" (FASE 6).
                    FilterChip(
                        selected = selectedTagId == null,
                        onClick = { selectedTagId = null },
                        label = { Text("producto") }
                    )
                    allTags.forEach { tag ->
                        FilterChip(
                            selected = selectedTagId == tag.id,
                            onClick = {
                                selectedTagId = if (selectedTagId == tag.id) null else tag.id
                            },
                            label = { Text(tag.name) }
                        )
                    }
                }
            }

            if (validationError != null) {
                Text(
                    text = validationError.orEmpty(),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Spacer(Modifier.height(8.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TagsManagementSheet(
    tags: List<Tag>,
    onDismiss: () -> Unit,
    onCreateTag: (String) -> Unit,
    onRenameTag: (String, String) -> Unit,
    onDeleteTag: (String) -> Unit
) {
    var newTagName by remember { mutableStateOf("") }
    var editingTag by remember { mutableStateOf<Tag?>(null) }
    var editName by remember { mutableStateOf("") }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Etiquetas",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = newTagName,
                    onValueChange = { newTagName = it },
                    label = { Text("Nueva etiqueta") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        if (newTagName.isNotBlank()) {
                            onCreateTag(newTagName)
                            newTagName = ""
                        }
                    },
                    modifier = Modifier.height(52.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Crear etiqueta")
                }
            }

            if (editingTag != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = editName,
                        onValueChange = { editName = it },
                        label = { Text("Renombrar") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            editingTag?.let { tag ->
                                if (editName.isNotBlank()) {
                                    onRenameTag(tag.id, editName)
                                    editingTag = null
                                }
                            }
                        }
                    ) {
                        Icon(Icons.Default.Check, contentDescription = "Confirmar")
                    }
                }
            }

            HorizontalDivider()

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(240.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(tags, key = { it.id }) { tag ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = tag.name,
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Row {
                            IconButton(
                                onClick = {
                                    editingTag = tag
                                    editName = tag.name
                                }
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = "Renombrar")
                            }
                            IconButton(onClick = { onDeleteTag(tag.id) }) {
                                Icon(
                                    Icons.Default.DeleteOutline,
                                    contentDescription = "Eliminar",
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListsSheet(
    currentList: ShoppingList,
    activeLists: List<ShoppingList>,
    onDismiss: () -> Unit,
    onSelectList: (String) -> Unit,
    onCreateList: (String?) -> Unit,
    onRenameCurrentList: (String) -> Unit
) {
    var newListName by remember { mutableStateOf("") }
    var renameText by remember(currentList.id) { mutableStateOf(currentList.name.orEmpty()) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Listas activas",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    label = { Text("Nombre de lista actual") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                    onClick = {
                        onRenameCurrentList(renameText)
                    },
                    modifier = Modifier.height(52.dp)
                ) {
                    Text("Renombrar")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = newListName,
                    onValueChange = { newListName = it },
                    label = { Text("Crear nueva lista") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        onCreateList(newListName)
                        newListName = ""
                        onDismiss()
                    },
                    modifier = Modifier.height(52.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Nueva lista")
                }
            }

            HorizontalDivider()

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(activeLists, key = { it.id }) { list ->
                    val isCurrent = list.id == currentList.id
                    Surface(
                        onClick = {
                            onSelectList(list.id)
                            onDismiss()
                        },
                        shape = MaterialTheme.shapes.medium,
                        color = if (isCurrent) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = list.name ?: "Compra sin nombre",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal
                            )
                            if (isCurrent) {
                                Icon(
                                    Icons.Default.Check,
                                    contentDescription = "Activa",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
