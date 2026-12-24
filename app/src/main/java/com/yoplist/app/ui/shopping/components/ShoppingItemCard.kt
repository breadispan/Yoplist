package com.yoplist.app.ui.shopping.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.yoplist.app.ui.theme.YoplistColors
import com.yoplist.domain.format.ArsMoneyFormatter
import com.yoplist.domain.format.DiscountFormatter
import com.yoplist.domain.model.ItemCalculationResult
import com.yoplist.domain.model.Money
import com.yoplist.domain.model.ShoppingItem
import java.math.BigDecimal

/**
 * Card de producto sin bordes ni divisiones explícitas.
 *
 * Línea 1: [Nombre] [Precio total] [Caret]
 * Línea 2 (al expandir el caret):
 * [−] [Cantidad] [+] [Etiqueta] [Descuento] [Precio por unidad] [Papelera]
 *
 * Gestos: tap corto abre opciones (Editar producto); tap mantenido selecciona
 * (#E8EAF6, persistente); doble tap produce un flash momentáneo (#FFEBEE).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ShoppingItemCard(
    item: ShoppingItem,
    calculation: ItemCalculationResult?,
    isReadOnly: Boolean,
    isSelected: Boolean,
    zoomScale: Float = 1f,
    listPromotionPercent: BigDecimal? = null,
    onClick: () -> Unit,
    onLongPress: () -> Unit,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
    onToggleDiscount: () -> Unit,
    onRaiseToTwo: () -> Unit,
    onDelete: () -> Unit
) {
    // Escala tipográfica y de espaciado para el zoom (1x a 3x), conservando
    // el orden y la distribución de los componentes.
    val descriptionStyle = MaterialTheme.typography.bodyMedium.copy(
        fontSize = MaterialTheme.typography.bodyMedium.fontSize * zoomScale
    )
    val priceStyle = MaterialTheme.typography.bodyMedium.copy(
        fontSize = MaterialTheme.typography.bodyMedium.fontSize * zoomScale
    )
    val unitPriceStyle = MaterialTheme.typography.labelSmall.copy(
        fontSize = MaterialTheme.typography.labelSmall.fontSize * zoomScale
    )
    val quantityStyle = MaterialTheme.typography.bodyMedium.copy(
        fontSize = MaterialTheme.typography.bodyMedium.fontSize * zoomScale
    )
    // Los controles táctiles escalan con tope para evitar desbordes a 3x.
    val controlScale = zoomScale.coerceAtMost(1.5f)
    val scaledHorizontalPadding = (6 * zoomScale).dp
    val scaledVerticalPadding = (3 * zoomScale).dp
    val scaledButtonSize = (26 * controlScale).dp
    val scaledIconSize = (16 * controlScale).dp
    val scaledCaretSize = (20 * controlScale).dp
    val netTotal = calculation?.netLineTotal ?: item.unitPrice ?: Money.ZERO
    val canDecrement = !isReadOnly && item.quantity > BigDecimal.ONE

    var isExpanded by remember { mutableStateOf(false) }
    var doubleTapFlash by remember { mutableStateOf(false) }
    LaunchedEffect(doubleTapFlash) {
        if (doubleTapFlash) {
            kotlinx.coroutines.delay(250)
            doubleTapFlash = false
        }
    }

    val backgroundColor by animateColorAsState(
        targetValue = when {
            doubleTapFlash -> YoplistColors.CardDoubleTapFlash
            isSelected -> YoplistColors.CardSelected
            else -> MaterialTheme.colorScheme.surface
        },
        animationSpec = tween(durationMillis = 120),
        label = "cardBackground"
    )

    val interactionSource = remember { MutableInteractionSource() }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(backgroundColor)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = !isReadOnly,
                onClick = onClick,
                onLongClick = onLongPress,
                onDoubleClick = { doubleTapFlash = true }
            )
            .padding(horizontal = scaledHorizontalPadding, vertical = scaledVerticalPadding)
    ) {
        // Línea 1: caret a la izquierda, nombre y precio total a la derecha.
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Icon(
                imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                contentDescription = if (isExpanded) "Contraer detalles" else "Expandir detalles",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .size(scaledCaretSize)
                    .combinedClickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { isExpanded = !isExpanded }
                    )
            )

            Text(
                text = item.description ?: "sin descripción",
                style = descriptionStyle,
                fontWeight = FontWeight.Medium,
                color = if (item.description != null) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            if (item.unitPrice != null) {
                Text(
                    text = ArsMoneyFormatter.format(netTotal),
                    style = priceStyle,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }

        // Línea 2: controles y detalles, con la papelera alineada a la derecha.
        if (isExpanded) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 1.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                // Restar.
                IconButton(
                    onClick = onDecrement,
                    enabled = canDecrement,
                    modifier = Modifier.size(scaledButtonSize)
                ) {
                    Icon(
                        Icons.Default.Remove,
                        contentDescription = "Restar cantidad",
                        modifier = Modifier.size(scaledIconSize)
                    )
                }

                // Cantidad.
                Text(
                    text = item.quantity.stripTrailingZeros().toPlainString(),
                    style = quantityStyle,
                    fontWeight = FontWeight.SemiBold
                )

                // Sumar.
                IconButton(
                    onClick = onIncrement,
                    enabled = !isReadOnly,
                    modifier = Modifier.size(scaledButtonSize)
                ) {
                    Icon(
                        Icons.Default.Add,
                        contentDescription = "Sumar cantidad",
                        modifier = Modifier.size(scaledIconSize)
                    )
                }

                // Etiqueta.
                val tagLabel = item.tagName
                if (tagLabel != null) {
                    Text(
                        text = tagLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Descuento: individual si existe; si no, porcentaje general.
                val itemDiscount = item.discount
                val appliedLabel = when {
                    itemDiscount != null && item.isDiscountActive ->
                        DiscountFormatter.shortLabel(itemDiscount)
                    item.individualPromotionId != null -> "promo"
                    listPromotionPercent != null -> "-${listPromotionPercent.stripTrailingZeros().toPlainString()}%"
                    else -> null
                }
                if (appliedLabel != null) {
                    Text(
                        text = appliedLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1
                    )
                }

                // Precio por unidad: solo con más de una unidad.
                val itemUnitPrice = item.unitPrice
                if (itemUnitPrice != null && item.quantity > BigDecimal.ONE) {
                    Text(
                        text = "${ArsMoneyFormatter.format(itemUnitPrice)} c/u",
                        style = unitPriceStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }

                }

                // Papelera alineada a la derecha.
                if (!isReadOnly) {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(scaledButtonSize)
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Eliminar producto",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(scaledIconSize)
                        )
                    }
                }
            }
        }
    }
}
