package com.yoplist.app.ui.shopping

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.yoplist.domain.model.PurchaseSummary
import com.yoplist.domain.model.ShoppingList

@Composable
fun ReadOnlyBottomBar(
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