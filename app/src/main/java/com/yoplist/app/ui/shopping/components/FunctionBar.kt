package com.yoplist.app.ui.shopping.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Nueva barra de funciones (FASE 7), debajo de la barra de inserción.
 *
 * Visible con teclado oculto y barra de inserción restaurada; se oculta al
 * abrir el teclado o durante el scroll. Diseño sutil: botones pequeños, sin
 * bordes, con soporte de globitos de notificación.
 *
 * Los iconos se distribuyen equidistantes a lo ancho de la pantalla.
 */
@Composable
fun FunctionBar(
    isVisible: Boolean,
    hasSelectedCard: Boolean,
    onCaptureClick: () -> Unit,
    onBarcodesClick: () -> Unit,
    onTagsClick: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenPromotions: () -> Unit,
    onOpenLists: () -> Unit,
    onDuplicateList: () -> Unit,
    onFinalize: () -> Unit,
    onOpenAbout: () -> Unit
) {
    if (!isVisible) return

    var menuOpen by remember { mutableStateOf(false) }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 1. Captura 📷 (sin acción por ahora).
            FunctionBarButton(
                emoji = "\uD83D\uDCF7",
                contentDescription = "Captura",
                onClick = onCaptureClick
            )

            // 2. Barcodes: secuencia fija de caracteres Unicode.
            FunctionBarButton(
                glyph = "\u2588\u2590\u2502\u2551\u258C",
                contentDescription = "Barcodes",
                onClick = onBarcodesClick
            )

            // 3. Etiquetas 🏷️: si hay card seleccionada abre el menú de esa card.
            FunctionBarButton(
                emoji = "\uD83C\uDFF7\uFE0F",
                contentDescription = if (hasSelectedCard) {
                    "Etiquetas del producto seleccionado"
                } else {
                    "Etiquetas"
                },
                onClick = onTagsClick
            )

            // 4. Menú adicional: elipsis vertical.
            Box {
                FunctionBarButton(
                    icon = Icons.Default.MoreVert,
                    contentDescription = "Menú adicional",
                    onClick = { menuOpen = true }
                )
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Historial de compras") },
                        onClick = {
                            menuOpen = false
                            onOpenHistory()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Promociones / medios de pago") },
                        onClick = {
                            menuOpen = false
                            onOpenPromotions()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Listas activas") },
                        onClick = {
                            menuOpen = false
                            onOpenLists()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Duplicar lista actual") },
                        onClick = {
                            menuOpen = false
                            onDuplicateList()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Finalizar compra") },
                        onClick = {
                            menuOpen = false
                            onFinalize()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Acerca de") },
                        onClick = {
                            menuOpen = false
                            onOpenAbout()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun FunctionBarButton(
    emoji: String? = null,
    glyph: String? = null,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    contentDescription: String,
    badgeCount: Int = 0,
    onClick: () -> Unit
) {
    Box {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            when {
                emoji != null -> Text(text = emoji, fontSize = 16.sp)
                glyph != null -> Text(
                    text = glyph,
                    fontSize = 13.sp,
                    style = MaterialTheme.typography.labelMedium
                )
                icon != null -> Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        // Globito de notificación (soporte preparado; sin notificaciones activas).
        if (badgeCount > 0) {
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .background(
                        color = MaterialTheme.colorScheme.error,
                        shape = CircleShape
                    )
                    .align(Alignment.TopEnd),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = badgeCount.coerceAtMost(9).toString(),
                    color = Color.White,
                    fontSize = 8.sp
                )
            }
        }
    }
}
