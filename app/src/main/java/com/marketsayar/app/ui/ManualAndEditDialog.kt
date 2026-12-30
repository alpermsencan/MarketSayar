package com.marketsayar.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.marketsayar.app.model.CartItem
import com.marketsayar.app.parser.PriceTagParser
import com.marketsayar.app.ui.theme.DangerRed
import java.util.Locale

@Composable
fun ItemEntryDialog(
    existingItem: CartItem?,
    defaultProductNumber: Int,
    onDismiss: () -> Unit,
    onSave: (name: String, price: Double, quantity: Int) -> Unit,
    onDelete: (() -> Unit)? = null
) {
    val isEdit = existingItem != null
    var nameText by remember { mutableStateOf(existingItem?.name ?: "") }
    var priceText by remember {
        mutableStateOf(
            existingItem?.unitPrice?.let { String.format(Locale("tr", "TR"), "%.2f", it) } ?: ""
        )
    }
    var quantity by remember { mutableIntStateOf(existingItem?.quantity ?: 1) }
    var priceError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isEdit) "Ürünü Düzenle" else "Manuel Ürün Ekle",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = nameText,
                    onValueChange = { nameText = it },
                    label = { Text("Ürün Adı (isteğe bağlı)") },
                    placeholder = { Text("Örn: Ekmek, Süt...") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = priceText,
                    onValueChange = { input ->
                        // Allow digits, comma, dot only
                        val filtered = input.filter { it.isDigit() || it == ',' || it == '.' }
                        priceText = filtered
                        priceError = false
                    },
                    label = { Text("Fiyat (₺)") },
                    placeholder = { Text("Örn: 49,90") },
                    singleLine = true,
                    isError = priceError,
                    supportingText = if (priceError) {
                        { Text("Geçerli bir fiyat girin (örn: 24,50)") }
                    } else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Adet",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        FilledTonalIconButton(
                            onClick = { if (quantity > 1) quantity-- },
                            enabled = quantity > 1
                        ) {
                            Text("−", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = quantity.toString(),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        FilledTonalIconButton(onClick = { quantity++ }) {
                            Text("+", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                if (isEdit && onDelete != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    TextButton(
                        onClick = onDelete,
                        colors = ButtonDefaults.textButtonColors(contentColor = DangerRed),
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text("Sepetten Sil")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsedPrice = PriceTagParser.parseTurkishNumber(priceText)
                    if (parsedPrice == null || parsedPrice <= 0.0 || parsedPrice > 100000.0) {
                        priceError = true
                    } else {
                        val finalName = nameText.trim().ifEmpty { "Ürün #$defaultProductNumber" }
                        onSave(finalName, Math.round(parsedPrice * 100.0) / 100.0, quantity)
                    }
                }
            ) {
                Text(if (isEdit) "Kaydet" else "Sepete Ekle")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("İptal")
            }
        }
    )
}
