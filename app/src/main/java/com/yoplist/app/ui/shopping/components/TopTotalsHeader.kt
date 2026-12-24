package com.yoplist.app.ui.shopping.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.yoplist.app.ui.theme.YoplistColors
import com.yoplist.domain.format.ArsMoneyFormatter
import com.yoplist.domain.model.Money
import com.yoplist.domain.model.PaymentPromotion
import com.yoplist.domain.model.PromotionType
import com.yoplist.domain.model.PurchaseSummary
import com.yoplist.domain.model.ShoppingList

@Composable
fun TopTotalsHeader(
    list: ShoppingList,
    summary: PurchaseSummary,
    activePromotion: PaymentPromotion?,
    isReadOnly: Boolean,
    onOpenLists: () -> Unit,
    onOpenPromotions: () -> Unit,
    onFinalizeClick: () -> Unit
) {
    var detailsExpanded by remember { mutableStateOf(false) }

    Surface(tonalElevation = 1.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // --- Card 1: encabezado ---
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "YOPLIST",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.padding(end = 8.dp)
                )

                // Centro: nombre de la lista (conserva funcionalidad: abre listas).
                Text(
                    text = list.name ?: "Compra actual",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = onOpenLists)
                        .padding(horizontal = 4.dp)
                )

                if (!isReadOnly && summary.itemCount > 0) {
                    // Checkmark grande: finalizar compra.
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .background(
                                color = MaterialTheme.colorScheme.primary,
                                shape = CircleShape
                            )
                            .clickable(onClick = onFinalizeClick),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Check,
                            contentDescription = "Finalizar compra",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            }

            // --- Card 2: precio final colapsable (#DEDEDE) ---
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        color = YoplistColors.InputBarBackground,
                        shape = MaterialTheme.shapes.small
                    )
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { detailsExpanded = !detailsExpanded },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (detailsExpanded) {
                            Icons.Default.ExpandLess
                        } else {
                            Icons.Default.ExpandMore
                        },
                        contentDescription = if (detailsExpanded) {
                            "Ocultar detalles"
                        } else {
                            "Ver detalles"
                        },
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = ArsMoneyFormatter.format(summary.checkoutTotal),
                        style = MaterialTheme.typography.headlineMedium.merge(
                            TextStyle(fontFeatureSettings = "tnum")
                        ),
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                    // Espacio simétrico para mantener el precio centrado.
                    Spacer(Modifier.size(20.dp))
                }

                AnimatedVisibility(visible = detailsExpanded) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        // Línea 1: ítems/unidades y ahorro en productos.
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${summary.itemCount} ítems · " +
                                    "${summary.totalUnits.stripTrailingZeros().toPlainString()} u.",
                                style = MaterialTheme.typography.labelMedium
                            )
                            if (summary.individualDiscountsTotal > Money.ZERO ||
                                summary.individualPromotionDiscountsTotal > Money.ZERO
                            ) {
                                val total = summary.individualDiscountsTotal +
                                    summary.individualPromotionDiscountsTotal
                                Text(
                                    text = "Ahorro en productos: -${ArsMoneyFormatter.format(total)}",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }

                        // Línea 2: promoción de lista y reintegro/neto.
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            val promoLabel = if (activePromotion == null) {
                                "Sin promoción · Tocá para elegir promo."
                            } else {
                                val pct = activePromotion.percent.stripTrailingZeros().toPlainString()
                                val kind = if (activePromotion.type == PromotionType.DIRECT_DISCOUNT) {
                                    "directo"
                                } else {
                                    "reintegro"
                                }
                                "${activePromotion.name} ($pct% $kind)"
                            }
                            Text(
                                text = promoLabel,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f, fill = false)
                                    .clickable(onClick = onOpenPromotions)
                            )
                            if (summary.estimatedCashback > Money.ZERO) {
                                val capNote = if (summary.promotionCapReached) " (tope)" else ""
                                Text(
                                    text = "Reintegro$capNote: +${ArsMoneyFormatter.format(summary.estimatedCashback)} · " +
                                        "Neto: ${ArsMoneyFormatter.format(summary.estimatedNetCost)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
