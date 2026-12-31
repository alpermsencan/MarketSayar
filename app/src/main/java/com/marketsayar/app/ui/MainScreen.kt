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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Scale
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import com.marketsayar.app.data.SavedBasketsState
import com.marketsayar.app.model.CartItem
import com.marketsayar.app.model.ParsedTag
import com.marketsayar.app.model.ShoppingBasket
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

    val initialState = remember { cartStore.loadState() }
    var baskets by remember { mutableStateOf(initialState.baskets) }
    var activeBasketId by remember { mutableStateOf(initialState.activeBasketId) }

    val activeBasket = remember(baskets, activeBasketId) {
        baskets.find { it.id == activeBasketId } ?: baskets.first()
    }
    val cartItems = activeBasket.items

    var autoScanEnabled by remember { mutableStateOf(true) }
    var torchEnabled by remember { mutableStateOf(false) }
    var soundEnabled by remember { mutableStateOf(true) }
    var cameraExpanded by remember { mutableStateOf(true) }

    var latestLiveTag by remember { mutableStateOf<ParsedTag?>(null) }
    var viewfinderState by remember { mutableStateOf(ViewfinderState.IDLE) }
    var statusBannerText by remember { mutableStateOf("Etiketi çerçeveye tutun") }

    var pendingWeightTag by remember { mutableStateOf<ParsedTag?>(null) }
    var showManualDialog by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<CartItem?>(null) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var renamingBasket by remember { mutableStateOf<ShoppingBasket?>(null) }
    var showGrandSummaryDialog by remember { mutableStateOf(false) }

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

    fun persist(newBaskets: List<ShoppingBasket>, newActiveId: String = activeBasketId) {
        val safeBaskets = newBaskets.ifEmpty { listOf(ShoppingBasket(name = "Sepet 1")) }
        val safeActiveId = if (safeBaskets.any { it.id == newActiveId }) newActiveId else safeBaskets.first().id
        baskets = safeBaskets
        activeBasketId = safeActiveId
        cartStore.saveState(SavedBasketsState(safeBaskets, safeActiveId))
    }

    fun updateActiveBasketItems(newList: List<CartItem>) {
        val updated = baskets.map { b ->
            if (b.id == activeBasket.id) b.copy(items = newList) else b
        }
        persist(updated)
    }

    fun createNewBasket() {
        val nextIndex = baskets.size + 1
        var candidateName = "Sepet $nextIndex"
        var n = nextIndex
        while (baskets.any { it.name == candidateName }) {
            n++
            candidateName = "Sepet $n"
        }
        val newBasket = ShoppingBasket(name = candidateName)
        persist(baskets + newBasket, newBasket.id)
        stabilizer.reset()
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(
                message = "$candidateName oluşturuldu ve seçildi",
                duration = SnackbarDuration.Short
            )
        }
    }

    fun deleteBasket(target: ShoppingBasket) {
        val remaining = baskets.filterNot { it.id == target.id }
        if (remaining.isEmpty()) {
            val fresh = ShoppingBasket(name = "Sepet 1")
            persist(listOf(fresh), fresh.id)
        } else {
            val nextActive = if (activeBasketId == target.id) remaining.first().id else activeBasketId
            persist(remaining, nextActive)
        }
    }

    fun addItem(
        name: String?,
        price: Double,
        quantity: Int = 1,
        isByWeight: Boolean = false,
        weightKg: Double = 1.0,
        byCamera: Boolean
    ) {
        val nextNum = activeBasket.items.size + 1
        val finalName = name?.takeIf { it.isNotBlank() } ?: "Ürün #$nextNum"
        val newItem = CartItem(
            name = finalName,
            unitPrice = price,
            quantity = if (isByWeight) 1 else quantity,
            isByWeight = isByWeight,
            weightKg = weightKg,
            addedByCamera = byCamera
        )
        val targetBasketId = activeBasket.id
        updateActiveBasketItems(listOf(newItem) + activeBasket.items)

        if (byCamera) {
            FeedbackHelper.triggerScanSuccess(context, playSound = soundEnabled)
            viewfinderState = ViewfinderState.ADDED
            val summaryPrice = CurrencyFormatter.formatTl(newItem.lineTotal)
            statusBannerText = if (isByWeight) {
                "Eklendi: $finalName (${CurrencyFormatter.formatWeight(weightKg)}) • $summaryPrice"
            } else {
                "Eklendi: $finalName • $summaryPrice"
            }
            scope.launch {
                delay(1200L)
                if (viewfinderState == ViewfinderState.ADDED) {
                    viewfinderState = ViewfinderState.IDLE
                    statusBannerText = "Sonraki etiketi tutun"
                }
            }
            scope.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                val msg = if (isByWeight) {
                    "Eklendi: $finalName (${CurrencyFormatter.formatWeight(weightKg)} = $summaryPrice)"
                } else {
                    "Eklendi: $finalName ($summaryPrice)"
                }
                val result = snackbarHostState.showSnackbar(
                    message = msg,
                    actionLabel = "Geri Al",
                    duration = SnackbarDuration.Short
                )
                if (result == SnackbarResult.ActionPerformed) {
                    val reverted = baskets.map { b ->
                        if (b.id == targetBasketId) b.copy(items = b.items.filterNot { it.id == newItem.id }) else b
                    }
                    persist(reverted)
                    stabilizer.reset()
                }
            }
        }
    }

    fun handleConfirmedTag(tag: ParsedTag) {
        if (tag.isPerKg) {
            FeedbackHelper.triggerScanSuccess(context, playSound = soundEnabled)
            viewfinderState = ViewfinderState.ADDED
            statusBannerText = "Kiloluk ürün: ${CurrencyFormatter.formatTl(tag.price)}/kg"
            pendingWeightTag = tag
        } else {
            addItem(
                name = tag.productName,
                price = tag.price,
                byCamera = true
            )
        }
    }

    val activeTotal = activeBasket.totalAmount
    val activePieces = activeBasket.totalCount
    val grandTotal = remember(baskets) { baskets.sumOf { it.totalAmount } }
    val grandItemCount = remember(baskets) { baskets.sumOf { it.totalCount } }

    val anyDialogOpen = pendingWeightTag != null || showManualDialog || editingItem != null ||
        showClearConfirm || renamingBasket != null || showGrandSummaryDialog

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            // Always-visible Grand Total bar at the bottom
            Surface(
                color = SlateDark,
                shadowElevation = 10.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showGrandSummaryDialog = true }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "GENEL TOPLAM",
                            color = EmeraldBright,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        )
                        Text(
                            text = "${baskets.size} sepet • $grandItemCount ürün (detay için dokun)",
                            color = Color.White.copy(alpha = 0.72f),
                            fontSize = 11.sp
                        )
                    }
                    Text(
                        text = CurrencyFormatter.formatTl(grandTotal),
                        color = Color.White,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            // Top Dark Header + Live Camera Scanner
            Surface(
                color = SlateDark,
                shape = RoundedCornerShape(bottomStart = 22.dp, bottomEnd = 22.dp),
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
                                    imageVector = if (soundEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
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
                                .height(215.dp)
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
                                            isScanningActive = !anyDialogOpen,
                                            onTagDetected = { parsed ->
                                                latestLiveTag = parsed
                                                if (autoScanEnabled) {
                                                    when (val res = stabilizer.onFrame(parsed)) {
                                                        is ScanStabilizer.Result.Confirmed -> {
                                                            handleConfirmedTag(res.tag)
                                                        }
                                                        is ScanStabilizer.Result.Reading -> {
                                                            if (viewfinderState != ViewfinderState.ADDED) {
                                                                viewfinderState = ViewfinderState.READING
                                                                val pName = res.tag.productName?.let { "$it • " } ?: ""
                                                                val suffix = if (res.tag.isPerKg) "/kg" else ""
                                                                statusBannerText = "Okunuyor: $pName${CurrencyFormatter.formatTl(res.tag.price)}$suffix"
                                                            }
                                                        }
                                                        is ScanStabilizer.Result.Cooldown -> Unit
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
                                                        val suffix = if (parsed.isPerKg) "/kg" else ""
                                                        statusBannerText = "$pName${CurrencyFormatter.formatTl(parsed.price)}$suffix"
                                                    } else if (viewfinderState != ViewfinderState.ADDED) {
                                                        viewfinderState = ViewfinderState.IDLE
                                                        statusBannerText = "Etikete tutun ve Ekle'ye basın"
                                                    }
                                                }
                                            }
                                        )

                                        ViewfinderOverlay(
                                            state = viewfinderState,
                                            modifier = Modifier.fillMaxSize()
                                        )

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

                                            if (!autoScanEnabled && latestLiveTag != null) {
                                                Button(
                                                    onClick = {
                                                        latestLiveTag?.let { handleConfirmedTag(it) }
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
                                Surface(
                                    modifier = Modifier.fillMaxSize(),
                                    shape = RoundedCornerShape(18.dp),
                                    color = SlateCard
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(18.dp),
                                        verticalArrangement = Arrangement.Center,
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.CameraAlt,
                                            contentDescription = null,
                                            tint = EmeraldBright,
                                            modifier = Modifier.size(34.dp)
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = "Etiketleri otomatik okumak için kamera izni gerekiyor.",
                                            color = Color.White,
                                            textAlign = TextAlign.Center,
                                            fontSize = 13.sp
                                        )
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }) {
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

            // Multi-Basket Selector Row (Each basket shows its own subtotal + "+ Yeni Sepet")
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
                contentPadding = PaddingValues(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items(baskets, key = { it.id }) { basket ->
                    val isSelected = basket.id == activeBasket.id
                    Surface(
                        onClick = {
                            activeBasketId = basket.id
                            persist(baskets, basket.id)
                            stabilizer.reset()
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) EmeraldPrimary else Color.White,
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (isSelected) EmeraldPrimary else Color(0xFFE2E8F0)
                        ),
                        shadowElevation = if (isSelected) 3.dp else 1.dp
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = basket.name,
                                    color = if (isSelected) Color.White else SlateDark,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    maxLines = 1
                                )
                                Text(
                                    text = "(${basket.items.size})",
                                    color = if (isSelected) Color.White.copy(alpha = 0.85f) else SlateMuted,
                                    fontSize = 11.sp
                                )
                            }
                            Text(
                                text = CurrencyFormatter.formatTl(basket.totalAmount),
                                color = if (isSelected) EmeraldLight else EmeraldPrimary,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 13.sp
                            )
                        }
                    }
                }

                item(key = "add_new_basket") {
                    Surface(
                        onClick = { createNewBasket() },
                        shape = RoundedCornerShape(14.dp),
                        color = EmeraldLight,
                        border = BorderStroke(1.dp, EmeraldBright.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Yeni Sepet",
                                tint = EmeraldPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Yeni Sepet",
                                color = EmeraldPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }

            // Active Basket Summary Card
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clickable { renamingBasket = activeBasket }
                        ) {
                            Text(
                                text = "${activeBasket.name.uppercase()} TOPLAMI",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = SlateMuted,
                                letterSpacing = 0.6.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Sepeti Düzenle",
                                tint = SlateMuted,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                        Text(
                            text = CurrencyFormatter.formatTl(activeTotal),
                            fontSize = 24.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = SlateDark
                        )
                        Text(
                            text = if (cartItems.isEmpty()) {
                                "Bu sepet boş"
                            } else {
                                "${cartItems.size} çeşit • $activePieces adet"
                            },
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
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Manuel", fontWeight = FontWeight.SemiBold)
                        }

                        if (cartItems.isNotEmpty() || baskets.size > 1) {
                            IconButton(
                                onClick = { showClearConfirm = true },
                                modifier = Modifier
                                    .size(40.dp)
                                    .background(DangerRed.copy(alpha = 0.1f), CircleShape)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = "Sepeti Temizle/Sil",
                                    tint = DangerRed
                                )
                            }
                        }
                    }
                }
            }

            // Shopping Cart List for Active Basket
            if (cartItems.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.ShoppingCart,
                            contentDescription = null,
                            tint = SlateMuted.copy(alpha = 0.35f),
                            modifier = Modifier.size(46.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "${activeBasket.name} için kamerayı etikete tutun",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp,
                            color = SlateDark,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Normal ürünler otomatik eklenir; kiloluk (TL/kg) etiketlerde ağırlık sorulup otomatik hesaplanır.",
                            textAlign = TextAlign.Center,
                            fontSize = 12.sp,
                            color = SlateMuted
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(cartItems, key = { it.id }) { item ->
                        CartItemRow(
                            item = item,
                            onEdit = { editingItem = item },
                            onIncrement = {
                                if (item.isByWeight) {
                                    val nextKg = Math.round((item.weightKg + 0.25) * 100.0) / 100.0
                                    updateActiveBasketItems(
                                        cartItems.map { if (it.id == item.id) it.copy(weightKg = nextKg) else it }
                                    )
                                } else {
                                    updateActiveBasketItems(
                                        cartItems.map { if (it.id == item.id) it.copy(quantity = it.quantity + 1) else it }
                                    )
                                }
                            },
                            onDecrement = {
                                if (item.isByWeight) {
                                    val nextKg = Math.round((item.weightKg - 0.25) * 100.0) / 100.0
                                    if (nextKg <= 0.0) {
                                        updateActiveBasketItems(cartItems.filterNot { it.id == item.id })
                                    } else {
                                        updateActiveBasketItems(
                                            cartItems.map { if (it.id == item.id) it.copy(weightKg = nextKg) else it }
                                        )
                                    }
                                } else {
                                    if (item.quantity <= 1) {
                                        updateActiveBasketItems(cartItems.filterNot { it.id == item.id })
                                    } else {
                                        updateActiveBasketItems(
                                            cartItems.map { if (it.id == item.id) it.copy(quantity = it.quantity - 1) else it }
                                        )
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    // Per-KG weight entry prompt triggered automatically by camera
    pendingWeightTag?.let { kgTag ->
        WeightEntryDialog(
            initialName = kgTag.productName,
            pricePerKg = kgTag.price,
            defaultProductNumber = activeBasket.items.size + 1,
            onDismiss = {
                pendingWeightTag = null
                viewfinderState = ViewfinderState.IDLE
                statusBannerText = "Sonraki etiketi tutun"
            },
            onConfirm = { name, pricePerKg, weightKg ->
                pendingWeightTag = null
                addItem(
                    name = name,
                    price = pricePerKg,
                    isByWeight = true,
                    weightKg = weightKg,
                    byCamera = true
                )
            }
        )
    }

    if (showManualDialog) {
        ItemEntryDialog(
            existingItem = null,
            defaultProductNumber = activeBasket.items.size + 1,
            onDismiss = { showManualDialog = false },
            onSave = { name, price, qty, isByWeight, weightKg ->
                addItem(
                    name = name,
                    price = price,
                    quantity = qty,
                    isByWeight = isByWeight,
                    weightKg = weightKg,
                    byCamera = false
                )
                showManualDialog = false
            }
        )
    }

    editingItem?.let { current ->
        ItemEntryDialog(
            existingItem = current,
            defaultProductNumber = activeBasket.items.size,
            onDismiss = { editingItem = null },
            onSave = { name, price, qty, isByWeight, weightKg ->
                updateActiveBasketItems(
                    cartItems.map {
                        if (it.id == current.id) {
                            it.copy(
                                name = name,
                                unitPrice = price,
                                quantity = qty,
                                isByWeight = isByWeight,
                                weightKg = weightKg
                            )
                        } else it
                    }
                )
                editingItem = null
            },
            onDelete = {
                updateActiveBasketItems(cartItems.filterNot { it.id == current.id })
                editingItem = null
            }
        )
    }

    renamingBasket?.let { target ->
        var newName by remember(target.id) { mutableStateOf(target.name) }
        AlertDialog(
            onDismissRequest = { renamingBasket = null },
            title = { Text("Sepet Adını Düzenle", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("Sepet Adı") },
                    placeholder = { Text("Örn: Manav, Mutfak, Misafir...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = newName.trim()
                        if (trimmed.isNotEmpty()) {
                            persist(baskets.map { if (it.id == target.id) it.copy(name = trimmed) else it })
                        }
                        renamingBasket = null
                    }
                ) {
                    Text("Kaydet")
                }
            },
            dismissButton = {
                TextButton(onClick = { renamingBasket = null }) {
                    Text("İptal")
                }
            }
        )
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("${activeBasket.name} temizlensin mi?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    if (baskets.size > 1) {
                        "Bu sepetin içindeki ürünleri temizleyebilir veya sepeti tamamen silebilirsiniz."
                    } else {
                        "Bu sepetteki tüm ürünler (${cartItems.size} çeşit) silinecek."
                    }
                )
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (baskets.size > 1) {
                        TextButton(
                            onClick = {
                                deleteBasket(activeBasket)
                                stabilizer.reset()
                                showClearConfirm = false
                            },
                            colors = ButtonDefaults.textButtonColors(contentColor = DangerRed)
                        ) {
                            Text("Sepeti Sil")
                        }
                    }
                    if (cartItems.isNotEmpty()) {
                        Button(
                            onClick = {
                                updateActiveBasketItems(emptyList())
                                stabilizer.reset()
                                showClearConfirm = false
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = DangerRed)
                        ) {
                            Text("İçini Boşalt")
                        }
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text("İptal")
                }
            }
        )
    }

    if (showGrandSummaryDialog) {
        AlertDialog(
            onDismissRequest = { showGrandSummaryDialog = false },
            title = { Text("Tüm Sepetlerin Özeti", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    baskets.forEach { basket ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    activeBasketId = basket.id
                                    persist(baskets, basket.id)
                                    showGrandSummaryDialog = false
                                }
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = basket.name,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (basket.id == activeBasket.id) EmeraldPrimary else SlateDark
                                )
                                Text(
                                    text = "${basket.items.size} çeşit • ${basket.totalCount} ürün",
                                    fontSize = 12.sp,
                                    color = SlateMuted
                                )
                            }
                            Text(
                                text = CurrencyFormatter.formatTl(basket.totalAmount),
                                fontWeight = FontWeight.Bold,
                                color = SlateDark
                            )
                        }
                    }
                    HorizontalDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "GENEL TOPLAM",
                            fontWeight = FontWeight.ExtraBold,
                            color = SlateDark
                        )
                        Text(
                            text = CurrencyFormatter.formatTl(grandTotal),
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 18.sp,
                            color = EmeraldPrimary
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = { showGrandSummaryDialog = false }) {
                    Text("Tamam")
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

        drawLine(frameColor, Offset(left, top), Offset(left + cornerLen, top), strokeW, StrokeCap.Round)
        drawLine(frameColor, Offset(left, top), Offset(left, top + cornerLen), strokeW, StrokeCap.Round)
        drawLine(frameColor, Offset(right, top), Offset(right - cornerLen, top), strokeW, StrokeCap.Round)
        drawLine(frameColor, Offset(right, top), Offset(right, top + cornerLen), strokeW, StrokeCap.Round)
        drawLine(frameColor, Offset(left, bottom), Offset(left + cornerLen, bottom), strokeW, StrokeCap.Round)
        drawLine(frameColor, Offset(left, bottom), Offset(left, bottom - cornerLen), strokeW, StrokeCap.Round)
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
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(
                        color = when {
                            item.isByWeight -> Color(0xFFFEF3C7)
                            item.addedByCamera -> EmeraldLight
                            else -> Color(0xFFE2E8F0)
                        },
                        shape = RoundedCornerShape(10.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = when {
                        item.isByWeight -> Icons.Default.Scale
                        item.addedByCamera -> Icons.Default.CameraAlt
                        else -> Icons.Default.Edit
                    },
                    contentDescription = null,
                    tint = when {
                        item.isByWeight -> Color(0xFFD97706)
                        item.addedByCamera -> EmeraldPrimary
                        else -> SlateMuted
                    },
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
                    text = when {
                        item.isByWeight -> "${CurrencyFormatter.formatWeight(item.weightKg)} × ${CurrencyFormatter.formatTl(item.unitPrice)}/kg"
                        item.quantity > 1 -> "${item.quantity} × ${CurrencyFormatter.formatTl(item.unitPrice)}"
                        else -> CurrencyFormatter.formatTl(item.unitPrice)
                    },
                    fontSize = 13.sp,
                    color = SlateMuted
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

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
                        text = if (item.isByWeight) CurrencyFormatter.formatWeight(item.weightKg) else item.quantity.toString(),
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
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
