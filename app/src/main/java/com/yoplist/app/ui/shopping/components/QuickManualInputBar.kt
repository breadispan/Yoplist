package com.yoplist.app.ui.shopping.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yoplist.app.ui.shopping.InputDraftState
import com.yoplist.domain.model.Tag

/**
 * Barra inferior de inserción rápida.
 *
 * Colapsada por defecto: solo un botón flotante "+". Al pulsarlo se expande el
 * campo de entrada (fondo #DEDEDE, campo blanco sin bordes) con el icono de
 * notas rápidas 📝, el botón de teclado 🖩 (U+1F5A9) y el campo "Insertar
 * importe" en una misma línea. El botón M+ (agregar) conserva el
 * comportamiento original.
 */
@Composable
fun QuickManualInputBar(
    draft: InputDraftState,
    tags: List<Tag>,
    isExpanded: Boolean,
    onToggleExpanded: () -> Unit,
    onAmountChanged: (String) -> Unit,
    onDescriptionChanged: (String) -> Unit,
    onToggleOptionalDetails: () -> Unit,
    onSelectTag: (String?) -> Unit,
    onConfirmAdd: () -> Unit
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    val amountFocusRequester = FocusRequester()
    val isImeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0

    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 3.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            AnimatedVisibility(visible = isExpanded) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    AnimatedVisibility(visible = draft.showOptionalDetails) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextField(
                                value = draft.descriptionInput,
                                onValueChange = onDescriptionChanged,
                                placeholder = { Text("Detalle (ej. leche, arroz)") },
                                singleLine = true,
                                colors = TextFieldDefaults.colors(
                                    focusedContainerColor = Color.White,
                                    unfocusedContainerColor = Color.White,
                                    focusedIndicatorColor = Color.Transparent,
                                    unfocusedIndicatorColor = Color.Transparent
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )

                            if (tags.isNotEmpty()) {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(tags, key = { it.id }) { tag ->
                                        androidx.compose.material3.FilterChip(
                                            selected = draft.selectedTagId == tag.id,
                                            onClick = { onSelectTag(tag.id) },
                                            label = { Text(tag.name, style = MaterialTheme.typography.labelMedium) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Fondo #DEDEDE con iconos y campo en una misma línea.
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                color = com.yoplist.app.ui.theme.YoplistColors.InputBarBackground,
                                shape = MaterialTheme.shapes.small
                            )
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        // Icono de notas rápidas 📝 (reemplaza al caret de detalles).
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clickable(onClick = onToggleOptionalDetails),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(text = "\uD83D\uDCDD", fontSize = 18.sp)
                        }

                        // Botón de teclado 🖩 (U+1F5A9): abre y cierra el teclado.
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clickable {
                                    if (isImeVisible) {
                                        keyboardController?.hide()
                                    } else {
                                        amountFocusRequester.requestFocus()
                                        keyboardController?.show()
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(text = "\uD83D\uDDA9", fontSize = 18.sp)
                        }

                        // Campo de entrada blanco, sin bordes visibles.
                        TextField(
                            value = draft.amountInput,
                            onValueChange = onAmountChanged,
                            placeholder = { Text("Insertar importe") },
                            isError = draft.amountError != null,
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
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.White,
                                unfocusedContainerColor = Color.White,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent,
                                errorContainerColor = Color.White,
                                errorIndicatorColor = Color.Transparent
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .focusRequester(amountFocusRequester)
                        )

                        // Botón M+ (agregar): conserva el comportamiento original.
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .background(
                                    color = MaterialTheme.colorScheme.primary,
                                    shape = CircleShape
                                )
                                .clickable(
                                    enabled = !draft.isSubmitting && draft.amountInput.isNotBlank(),
                                    onClick = onConfirmAdd
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.Add,
                                contentDescription = "Agregar producto",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    if (draft.amountError != null) {
                        Text(
                            text = draft.amountError.orEmpty(),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(start = 8.dp)
                        )
                    }
                }
            }

            if (!isExpanded) {
                // Botón flotante "+" para restaurar el componente.
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .background(
                            color = MaterialTheme.colorScheme.primary,
                            shape = CircleShape
                        )
                        .clickable(onClick = onToggleExpanded),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.Add,
                        contentDescription = "Insertar producto",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        }
    }
}
