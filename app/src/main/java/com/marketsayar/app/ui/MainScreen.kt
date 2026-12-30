package com.marketsayar.app.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.marketsayar.app.data.CartStore
import com.marketsayar.app.model.CartItem
import com.marketsayar.app.model.ParsedTag
import com.marketsayar.app.parser.ScanStabilizer
import com.marketsayar.app.scanner.CameraScannerPreview
import com.marketsayar.app.ui.theme.AmberScan
import com.marketsayar.app.ui.theme.DangerRed
import com.marketsayar.app.ui.theme.EmeraldBright
import com.marketsayar.app.ui.theme.EmeraldLight
import com.marketsayar.app.ui.theme.EmeraldPrimary
import com.marketsayar.app.ui.theme.SlateCard
import com.marketsayar.app.ui.theme.SlateDark
import com.marketsayar.app.ui.theme.SlateMuted
import com.marketsayar.app.util.CurrencyFormatter
import com.marketsayar.app.util.FeedbackHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class ViewfinderState {
    IDLE, READING, ADDED
}

@Composable
fun MainScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cartStore = remember { CartStore(context) }
    val stabilizer = remember { ScanStabilizer() }
    val snackbarHostState = remember { SnackbarHostState() }

    var cartItems by remember { mutableStateOf(cartStore.loadItems()) }
    var autoScanEnabled by remember { mutableStateOf(true) }
    var torchEnabled by remember { mutableStateOf(false) }
    var soundEnabled by remember { mutableStateOf(true) }
    var cameraExpanded by remember { mutableStateOf(true) }

    var latestLiveTag by remember { mutableStateOf<ParsedTag?>(null) }
    var viewfinderState by remember { mutableStateOf(ViewfinderState.IDLE) }
    var statusBannerText by remember { mutableStateOf("Etiketi çerçeveye tutun") }

    var showManualDialog by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<CartItem?>(null) }
    var showClearConfirm by remember { mutableStateOf(false) }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    fun updateCart(newList: List<CartItem>) {
        cartItems = newList
        cartStore.saveItems(newList)
    }

    fun addItem(name: String?, price: Double, quantity: Int = 1, byCamera: Boolean) {
        val nextNum = cartItems.size + 1
        val finalName = name?.takeIf { it.isNotBlank() } ?: "Ürün #$nextNum"
        val newItem = CartItem(
            name = finalName,
            unitPrice = price,
            quantity = quantity,
            addedByCamera = byCamera
        )
        updateCart(listOf(newItem) + cartItems)

        if (byCamera) {
            FeedbackHelper.triggerScanSuccess(context, playSound = soundEnabled)
            viewfinderState = ViewfinderState.ADDED
            statusBannerText = "Eklendi: $finalName • ${CurrencyFormatter.formatTl(price)}"
            scope.launch {
                delay(1200L)
                if (viewfinderState == ViewfinderState.ADDED) {
                    viewfinderState = ViewfinderState.IDLE
                    statusBannerText = "Sonraki etiketi tutun"
                }
            }
            scope.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                val result = snackbarHostState.showSnackbar(
                    message = "Eklendi: $finalName (${CurrencyFormatter.formatTl(price)})",
                    actionLabel = "Geri Al",
                    duration = SnackbarDuration.Short
                )
                if (result == SnackbarResult.ActionPerformed) {
                    updateCart(cartItems.filterNot { it.id == newItem.id })
                    stabilizer.reset()
                }
            }
        }
    }

    val totalAmount = remember(cartItems) { cartItems.sumOf { it.lineTotal } }
    val totalPieces = remember(cartItems) { cartItems.sumOf { it.quantity } }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding())
                .navigationBarsPadding()
        ) {
            // Top Dark Header + Live Camera Scanner
            Surface(
                color = SlateDark,
                shape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp),
                shadowElevation = 6.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                ) {
                    // Compact Top Control Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.ShoppingCart,
                                contentDescription = null,
                                tint = EmeraldBright,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "MarketSayar",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            // Auto-Scan Toggle Pill
                            Surface(
                                onClick = {
                                    autoScanEnabled = !autoScanEnabled
                                    stabilizer.reset()
                                    statusBannerText = if (autoScanEnabled) {
                                        "Otomatik tarama açık"
                                    } else {
                                        "Manuel okuma: Ekle'ye basın"
                                    }
                                },
                                shape = RoundedCornerShape(20.dp),
                                color = if (autoScanEnabled) EmeraldPrimary else SlateCard,
                                border = BorderStroke(
                                    1.dp,
                                    if (autoScanEnabled) EmeraldBright else Color.White.copy(alpha = 0.2f)
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AutoAwesome,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = if (autoScanEnabled) "Oto" else "Tekli",
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }

                            IconButton(
                                onClick = { torchEnabled = !torchEnabled },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = if (torchEnabled) Icons.Default.FlashOn else Icons.Default.FlashOff,
                                    contentDescription = "Flaş",
                                    tint = if (torchEnabled) AmberScan else Color.White.copy(alpha = 0.8f),
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            IconButton(
                                onClick = { soundEnabled = !soundEnabled },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = if (soundEnabled) Icons.Default.VolumeUp else Icons.Default.VolumeOff,
                                    contentDescription = "Ses",
                                    tint = if (soundEnabled) Color.White else Color.White.copy(alpha = 0.45f),
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            IconButton(
                                onClick = { cameraExpanded = !cameraExpanded },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = if (cameraExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                    contentDescription = "Kamerayı gizle/göster",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }

                    // Camera Viewport
                    AnimatedVisibility(visible = cameraExpanded) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(245.dp)
                                .padding(start = 12.dp, end = 12.dp, bottom = 12.dp)
                        ) {
                            if (hasCameraPermission) {
                                Surface(
                                    modifier = Modifier.fillMaxSize(),
                                    shape = RoundedCornerShape(18.dp),
                                    color = Color.Black
                                ) {
                                    Box(modifier = Modifier.fillMaxSize()) {
                                        CameraScannerPreview(
                                            modifier = Modifier.fillMaxSize(),
                                            torchEnabled = torchEnabled,
                                            isScanningActive = !showManualDialog && editingItem == null,
                                            onTagDetected = { parsed ->
                                                latestLiveTag = parsed
                                                if (autoScanEnabled) {
                                                    when (val res = stabilizer.onFrame(parsed)) {
                                                        is ScanStabilizer.Result.Confirmed -> {
                                                            addItem(
                                                                name = res.tag.productName,
                                                                price = res.tag.price,
                                                                byCamera = true
                                                            )
                                                        }
                                                        is ScanStabilizer.Result.Reading -> {
                                                            if (viewfinderState != ViewfinderState.ADDED) {
                                                                viewfinderState = ViewfinderState.READING
                                                                val pName = res.tag.productName?.let { "$it • " } ?: ""
                                                                statusBannerText = "Okunuyor: $pName${CurrencyFormatter.formatTl(res.tag.price)}"
                                                            }
                                                        }
                                                        is ScanStabilizer.Result.Cooldown -> {
                                                            // Keep status calm while pointing at same tag
                                                        }
                                                        is ScanStabilizer.Result.Idle -> {
                                                            if (viewfinderState != ViewfinderState.ADDED) {
                                                                viewfinderState = ViewfinderState.IDLE
                                                                statusBannerText = "Etiketi çerçeveye tutun"
                                                            }
                                                        }
                                                    }
                                                } else {
                                                    if (parsed != null) {
                                                        viewfinderState = ViewfinderState.READING
                                                        val pName = parsed.productName?.let { "$it • " } ?: ""
                                                        statusBannerText = "$pName${CurrencyFormatter.formatTl(parsed.price)}"
                                                    } else if (viewfinderState != ViewfinderState.ADDED) {
                                                        viewfinderState = ViewfinderState.IDLE
                                                        statusBannerText = "Etikete tutun ve Ekle'ye basın"
                                                    }
                                                }
                                            }
                                        )

                                        // Viewfinder Corner Brackets Overlay
                                        ViewfinderOverlay(
                                            state = viewfinderState,
                                            modifier = Modifier.fillMaxSize()
                                        )

                                        // Live Status Pill at bottom of camera
                                        Row(
                                            modifier = Modifier
                                                .align(Alignment.BottomCenter)
                                                .padding(bottom = 10.dp, start = 12.dp, end = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Surface(
                                                color = when (viewfinderState) {
                                                    ViewfinderState.ADDED -> EmeraldPrimary.copy(alpha = 0.94f)
                                                    ViewfinderState.READING -> AmberScan.copy(alpha = 0.92f)
                                                    ViewfinderState.IDLE -> Color.Black.copy(alpha = 0.62f)
                                                },
                                                shape = RoundedCornerShape(20.dp)
                                            ) {
                                                Text(
                                                    text = statusBannerText,
                                                    color = Color.White,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                                )
                                            }

                                            // Manual capture button when Auto-Scan is OFF
                                            if (!autoScanEnabled && latestLiveTag != null) {
                                                Button(
                                                    onClick = {
                                                        latestLiveTag?.let { tag ->
                                                            addItem(tag.productName, tag.price, byCamera = true)
                                                        }
                                                    },
                                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                                                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldBright),
                                                    modifier = Modifier.height(32.dp)
                                                ) {
                                                    Text("Ekle", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        }
                                    }
                                }
                            } else {
                                // Camera Permission Request Card
                                Surface(
                                    modifier = Modifier.fillMaxSize(),
                                    shape = RoundedCornerShape(18.dp),
                                    color = SlateCard
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(20.dp),
                                        verticalArrangement = Arrangement.Center,
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.CameraAlt,
                                            contentDescription = null,
                                            tint = EmeraldBright,
                                            modifier = Modifier.size(38.dp)
                                        )
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Text(
                                            text = "Etiketleri otomatik okumak için kamera izni gerekiyor.",
                                            color = Color.White,
                                            textAlign = TextAlign.Center,
                                            fontSize = 14.sp
                                        )
                                        Spacer(modifier = Modifier.height(12.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(
                                                onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }
                                            ) {
                                                Text("İzin Ver")
                                            }
                                            TextButton(
                                                onClick = {
                                                    val intent = Intent(
                                                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                                        Uri.fromParts("package", context.packageName, null)
                                                    )
                                                    context.startActivity(intent)
                                                }
                                            ) {
                                                Text("Ayarlar", color = Color.White.copy(alpha = 0.8f))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Grand Total Summary Bar
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "TOPLAM TUTAR",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SlateMuted,
                            letterSpacing = 0.8.sp
                        )
                        Text(
                            text = CurrencyFormatter.formatTl(totalAmount),
                            fontSize = 28.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = SlateDark
                        )
                        Text(
                            text = if (cartItems.isEmpty()) "Sepet boş" else "${cartItems.size} çeşit • $totalPieces adet",
                            fontSize = 12.sp,
                            color = EmeraldPrimary,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = { showManualDialog = true },
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Manuel", fontWeight = FontWeight.SemiBold)
                        }

                        if (cartItems.isNotEmpty()) {
                            IconButton(
                                onClick = { showClearConfirm = true },
                                modifier = Modifier
                                    .size(42.dp)
                                    .background(DangerRed.copy(alpha = 0.1f), CircleShape)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = "Sepeti Temizle",
                                    tint = DangerRed
                                )
                            }
                        }
                    }
                }
            }

            // Shopping Cart List
            if (cartItems.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.ShoppingCart,
                            contentDescription = null,
                            tint = SlateMuted.copy(alpha = 0.35f),
                            modifier = Modifier.size(52.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Kamerayı raf etiketine tutun",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 16.sp,
                            color = SlateDark
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Ürün adı ve fiyatı otomatik okunup sepete eklenir. İsterseniz Manuel butonuyla da ekleyebilirsiniz.",
                            textAlign = TextAlign.Center,
                            fontSize = 13.sp,
                            color = SlateMuted
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(cartItems, key = { it.id }) { item ->
                        CartItemRow(
                            item = item,
                            onEdit = { editingItem = item },
                            onIncrement = {
                                updateCart(
                                    cartItems.map {
                                        if (it.id == item.id) it.copy(quantity = it.quantity + 1) else it
                                    }
                                )
                            },
                            onDecrement = {
                                if (item.quantity <= 1) {
                                    updateCart(cartItems.filterNot { it.id == item.id })
                                } else {
                                    updateCart(
                                        cartItems.map {
                                            if (it.id == item.id) it.copy(quantity = it.quantity - 1) else it
                                        }
                                    )
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    if (showManualDialog) {
        ItemEntryDialog(
            existingItem = null,
            defaultProductNumber = cartItems.size + 1,
            onDismiss = { showManualDialog = false },
            onSave = { name, price, qty ->
                addItem(name = name, price = price, quantity = qty, byCamera = false)
                showManualDialog = false
            }
        )
    }

    editingItem?.let { current ->
        ItemEntryDialog(
            existingItem = current,
            defaultProductNumber = cartItems.size,
            onDismiss = { editingItem = null },
            onSave = { name, price, qty ->
                updateCart(
                    cartItems.map {
                        if (it.id == current.id) it.copy(name = name, unitPrice = price, quantity = qty) else it
                    }
                )
                editingItem = null
            },
            onDelete = {
                updateCart(cartItems.filterNot { it.id == current.id })
                editingItem = null
            }
        )
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("Sepeti temizle?", fontWeight = FontWeight.Bold) },
            text = { Text("Listedeki tüm ürünler (${cartItems.size} çeşit) silinecek.") },
            confirmButton = {
                Button(
                    onClick = {
                        updateCart(emptyList())
                        stabilizer.reset()
                        showClearConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed)
                ) {
                    Text("Temizle")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text("İptal")
                }
            }
        )
    }
}

@Composable
private fun ViewfinderOverlay(
    state: ViewfinderState,
    modifier: Modifier = Modifier
) {
    val frameColor by animateColorAsState(
        targetValue = when (state) {
            ViewfinderState.IDLE -> Color.White.copy(alpha = 0.85f)
            ViewfinderState.READING -> AmberScan
            ViewfinderState.ADDED -> EmeraldBright
        },
        label = "viewfinderColor"
    )

    Canvas(modifier = modifier) {
        val left = size.width * 0.08f
        val right = size.width * 0.92f
        val top = size.height * 0.14f
        val bottom = size.height * 0.78f
        val cornerLen = 28.dp.toPx()
        val strokeW = 3.5.dp.toPx()

        // Top-Left
        drawLine(frameColor, Offset(left, top), Offset(left + cornerLen, top), strokeW, StrokeCap.Round)
        drawLine(frameColor, Offset(left, top), Offset(left, top + cornerLen), strokeW, StrokeCap.Round)
        // Top-Right
        drawLine(frameColor, Offset(right, top), Offset(right - cornerLen, top), strokeW, StrokeCap.Round)
        drawLine(frameColor, Offset(right, top), Offset(right, top + cornerLen), strokeW, StrokeCap.Round)
        // Bottom-Left
        drawLine(frameColor, Offset(left, bottom), Offset(left + cornerLen, bottom), strokeW, StrokeCap.Round)
        drawLine(frameColor, Offset(left, bottom), Offset(left, bottom - cornerLen), strokeW, StrokeCap.Round)
        // Bottom-Right
        drawLine(frameColor, Offset(right, bottom), Offset(right - cornerLen, bottom), strokeW, StrokeCap.Round)
        drawLine(frameColor, Offset(right, bottom), Offset(right, bottom - cornerLen), strokeW, StrokeCap.Round)
    }
}

@Composable
private fun CartItemRow(
    item: CartItem,
    onEdit: () -> Unit,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Camera / Manual badge icon
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(
                        color = if (item.addedByCamera) EmeraldLight else Color(0xFFE2E8F0),
                        shape = RoundedCornerShape(10.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (item.addedByCamera) Icons.Default.CameraAlt else Icons.Default.Edit,
                    contentDescription = null,
                    tint = if (item.addedByCamera) EmeraldPrimary else SlateMuted,
                    modifier = Modifier.size(18.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.name,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    color = SlateDark,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (item.quantity > 1) {
                        "${item.quantity} × ${CurrencyFormatter.formatTl(item.unitPrice)}"
                    } else {
                        CurrencyFormatter.formatTl(item.unitPrice)
                    },
                    fontSize = 13.sp,
                    color = SlateMuted
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Quantity Stepper + Line Total
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = CurrencyFormatter.formatTl(item.lineTotal),
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = SlateDark
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        onClick = onDecrement,
                        shape = CircleShape,
                        color = Color(0xFFF1F5F9),
                        modifier = Modifier.size(28.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("−", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = SlateDark)
                        }
                    }

                    Text(
                        text = item.quantity.toString(),
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = SlateDark
                    )

                    Surface(
                        onClick = onIncrement,
                        shape = CircleShape,
                        color = EmeraldLight,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("+", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = EmeraldPrimary)
                        }
                    }
                }
            }
        }
    }
}
