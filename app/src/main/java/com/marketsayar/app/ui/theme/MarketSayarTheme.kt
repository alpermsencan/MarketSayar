package com.marketsayar.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val EmeraldPrimary = Color(0xFF059669)
val EmeraldLight = Color(0xFFD1FAE5)
val EmeraldBright = Color(0xFF10B981)
val SlateDark = Color(0xFF0F172A)
val SlateCard = Color(0xFF1E293B)
val SlateMuted = Color(0xFF64748B)
val SurfaceBg = Color(0xFFF8FAFC)
val AmberScan = Color(0xFFF59E0B)
val DangerRed = Color(0xFFDC2626)

private val LightColors = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = Color.White,
    primaryContainer = EmeraldLight,
    onPrimaryContainer = Color(0xFF064E3B),
    secondary = SlateDark,
    onSecondary = Color.White,
    background = SurfaceBg,
    onBackground = SlateDark,
    surface = Color.White,
    onSurface = SlateDark,
    surfaceVariant = Color(0xFFF1F5F9),
    onSurfaceVariant = SlateMuted,
    error = DangerRed,
    onError = Color.White
)

@Composable
fun MarketSayarTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightColors,
        content = content
    )
}
