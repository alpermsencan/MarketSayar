package com.marketsayar.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.marketsayar.app.model.CartItem
import com.marketsayar.app.parser.PriceTagParser
import com.marketsayar.app.ui.theme.DangerRed
import com.marketsayar.app.ui.theme.EmeraldLight
import com.marketsayar.app.ui.theme.EmeraldPrimary
import com.marketsayar.app.ui.theme.SlateDark
import com.marketsayar.app.ui.theme.SlateMuted
import com.marketsayar.app.util.CurrencyFormatter
import java.util.Locale

private val weightPresetsKg = listOf(
    0.25 to "250 g",
    0.50 to "500 g",
    0.75 to "750 g",
    1.00 to "1 kg",
    1.50 to "1,5 kg",
    2.00 to "2 kg"
)

/**
 * Shown immediately when the camera scans a per-kg shelf tag (e.g. manav, kasap, şarküteri).
 * Lets the user pick a preset weight or enter kg/gram and automatically calculates the total.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WeightEntryDialog(
    initialName: String?,
    pricePerKg: Double,
    defaultProductNumber: Int,
    onDismiss: () -> Unit,
    onConfirm: (name: String, pricePerKg: Double, weightKg: Double) -> Unit
) {
    var nameText by remember { mutableStateOf(initialName ?: "") }
    var useGrams by remember { mutableStateOf(false) }
    var weightText by remember { mutableStateOf("1") }
    var weightError by remember { mutableStateOf(false) }

    val parsedWeightKg = remember(weightText, useGrams) {
        val raw = PriceTagParser.parseTurkishNumber(weightText)
        if (raw != null && raw > 0.0) {
            if (useGrams) raw / 1000.0 else raw
        } else {
            null
        }
    }

    val calculatedTotal = remember(parsedWeightKg, pricePerKg) {
        parsedWeightKg?.let { Math.round(it * pricePerKg * 100.0) / 100.0 }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Surface(
                    color = EmeraldLight,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "KİLOLUK ÜRÜN ALGILANDI",
                        color = EmeraldPrimary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Kaç kilo ekleyelim?",
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Kilo fiyatı: ${CurrencyFormatter.formatTl(pricePerKg)} / kg",
                    fontSize = 13.sp,
                    color = EmeraldPrimary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = nameText,
                    onValueChange = { nameText = it },
                    label = { Text("Ürün Adı") },
                    placeholder = { Text("Örn: Domates, Kıyma...") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth()
                )

                // Quick preset chips for one-tap selection
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    weightPresetsKg.forEach { (kgVal, label) ->
                        val isSelected = parsedWeightKg != null && kotlin.math.abs(parsedWeightKg - kgVal) < 0.005
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                useGrams = false
                                weightText = if (kgVal == kgVal.toLong().toDouble()) {
                                    kgVal.toLong().toString()
                                } else {
                                    String.format(Locale("tr", "TR"), "%.2f", kgVal).trimEnd('0').trimEnd(',')
                                }
                                weightError = false
                            },
                            label = { Text(label, fontSize = 12.sp) }
                        )
                    }
                }

                // Custom kg / gram input row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = weightText,
                        onValueChange = { input ->
                            weightText = input.filter { it.isDigit() || it == ',' || it == '.' }
                            weightError = false
                        },
                        label = { Text(if (useGrams) "Ağırlık (gram)" else "Ağırlık (kg)") },
                        placeholder = { Text(if (useGrams) "Örn: 350" else "Örn: 1,25") },
                        singleLine = true,
                        isError = weightError,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FilterChip(
                            selected = !useGrams,
                            onClick = {
                                if (useGrams) {
                                    val g = PriceTagParser.parseTurkishNumber(weightText)
                                    useGrams = false
                                    if (g != null && g > 0) {
                                        weightText = String.format(Locale("tr", "TR"), "%.2f", g / 1000.0)
                                    }
                                }
                            },
                            label = { Text("kg", fontSize = 12.sp) }
                        )
                        FilterChip(
                            selected = useGrams,
                            onClick = {
                                if (!useGrams) {
                                    val kg = PriceTagParser.parseTurkishNumber(weightText)
                                    useGrams = true
                                    if (kg != null && kg > 0) {
                                        weightText = Math.round(kg * 1000.0).toString()
                                    }
                                }
                            },
                            label = { Text("gram", fontSize = 12.sp) }
                        )
                    }
                }

                // Live calculated price banner
                Surface(
                    color = Color(0xFFF1F5F9),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (parsedWeightKg != null) {
                                "${CurrencyFormatter.formatWeight(parsedWeightKg)} × ${CurrencyFormatter.formatTl(pricePerKg)}"
                            } else {
                                "Geçerli ağırlık girin"
                            },
                            fontSize = 12.sp,
                            color = SlateMuted
                        )
                        Text(
                            text = calculatedTotal?.let { CurrencyFormatter.formatTl(it) } ?: "—",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = SlateDark
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val kg = parsedWeightKg
                    if (kg == null || kg <= 0.0 || kg > 200.0) {
                        weightError = true
                    } else {
                        val finalName = nameText.trim().ifEmpty { "Ürün #$defaultProductNumber" }
                        onConfirm(finalName, pricePerKg, Math.round(kg * 1000.0) / 1000.0)
                    }
                }
            ) {
                Text("Sepete Ekle")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("İptal")
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ItemEntryDialog(
    existingItem: CartItem?,
    defaultProductNumber: Int,
    onDismiss: () -> Unit,
    onSave: (name: String, price: Double, quantity: Int, isByWeight: Boolean, weightKg: Double) -> Unit,
    onDelete: (() -> Unit)? = null
) {
    val isEdit = existingItem != null
    var nameText by remember { mutableStateOf(existingItem?.name ?: "") }
    var priceText by remember {
        mutableStateOf(
            existingItem?.unitPrice?.let { String.format(Locale("tr", "TR"), "%.2f", it) } ?: ""
        )
    }
    var isByWeight by remember { mutableStateOf(existingItem?.isByWeight ?: false) }
    var quantity by remember { mutableIntStateOf(existingItem?.quantity ?: 1) }
    var weightText by remember {
        mutableStateOf(
            existingItem?.let {
                String.format(Locale("tr", "TR"), "%.2f", it.weightKg).trimEnd('0').trimEnd(',')
            } ?: "1"
        )
    }
    var priceError by remember { mutableStateOf(false) }
    var weightError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isEdit) "Ürünü Düzenle" else "Manuel Ürün Ekle",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // Mode switch: Adet vs Kilo (kg)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !isByWeight,
                        onClick = { isByWeight = false },
                        label = { Text("Adet") }
                    )
                    FilterChip(
                        selected = isByWeight,
                        onClick = { isByWeight = true },
                        label = { Text("Kiloluk (kg)") }
                    )
                }

                OutlinedTextField(
                    value = nameText,
                    onValueChange = { nameText = it },
                    label = { Text("Ürün Adı (isteğe bağlı)") },
                    placeholder = { Text(if (isByWeight) "Örn: Domates, Muz..." else "Örn: Ekmek, Süt...") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = priceText,
                    onValueChange = { input ->
                        priceText = input.filter { it.isDigit() || it == ',' || it == '.' }
                        priceError = false
                    },
                    label = { Text(if (isByWeight) "Kilo Fiyatı (₺/kg)" else "Fiyat (₺)") },
                    placeholder = { Text("Örn: 49,90") },
                    singleLine = true,
                    isError = priceError,
                    supportingText = if (priceError) {
                        { Text("Geçerli bir fiyat girin (örn: 24,50)") }
                    } else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )

                if (isByWeight) {
                    OutlinedTextField(
                        value = weightText,
                        onValueChange = { input ->
                            weightText = input.filter { it.isDigit() || it == ',' || it == '.' }
                            weightError = false
                        },
                        label = { Text("Ağırlık (kg)") },
                        placeholder = { Text("Örn: 0,5 veya 1,25") },
                        singleLine = true,
                        isError = weightError,
                        supportingText = if (weightError) {
                            { Text("Geçerli kilo girin (örn: 0,5)") }
                        } else null,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(0.25 to "250 g", 0.5 to "500 g", 1.0 to "1 kg", 1.5 to "1,5 kg").forEach { (kgVal, label) ->
                            FilterChip(
                                selected = false,
                                onClick = {
                                    weightText = String.format(Locale("tr", "TR"), "%.2f", kgVal)
                                        .trimEnd('0')
                                        .trimEnd(',')
                                    weightError = false
                                },
                                label = { Text(label, fontSize = 11.sp) }
                            )
                        }
                    }
                } else {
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
                }

                if (isEdit && onDelete != null) {
                    Spacer(modifier = Modifier.height(2.dp))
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
                        return@Button
                    }
                    val parsedKg = if (isByWeight) {
                        val kg = PriceTagParser.parseTurkishNumber(weightText)
                        if (kg == null || kg <= 0.0 || kg > 200.0) {
                            weightError = true
                            return@Button
                        }
                        Math.round(kg * 1000.0) / 1000.0
                    } else {
                        1.0
                    }
                    val finalName = nameText.trim().ifEmpty { "Ürün #$defaultProductNumber" }
                    onSave(
                        finalName,
                        Math.round(parsedPrice * 100.0) / 100.0,
                        if (isByWeight) 1 else quantity,
                        isByWeight,
                        parsedKg
                    )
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
