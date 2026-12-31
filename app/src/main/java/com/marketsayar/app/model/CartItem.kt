package com.marketsayar.app.model

import java.util.UUID

data class CartItem(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val unitPrice: Double,
    val quantity: Int = 1,
    val isByWeight: Boolean = false,
    val weightKg: Double = 1.0,
    val addedByCamera: Boolean = true,
    val timestampMs: Long = System.currentTimeMillis()
) {
    val lineTotal: Double
        get() = if (isByWeight) {
            Math.round(unitPrice * weightKg * 100.0) / 100.0
        } else {
            Math.round(unitPrice * quantity * 100.0) / 100.0
        }
}

data class ShoppingBasket(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val items: List<CartItem> = emptyList(),
    val createdAtMs: Long = System.currentTimeMillis()
) {
    val totalAmount: Double
        get() = items.sumOf { it.lineTotal }

    val totalCount: Int
        get() = items.sumOf { if (it.isByWeight) 1 else it.quantity }
}

data class OcrLine(
    val text: String,
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int
) {
    val width: Int get() = (right - left).coerceAtLeast(1)
    val height: Int get() = (bottom - top).coerceAtLeast(1)
    val centerX: Float get() = (left + right) / 2f
    val centerY: Float get() = (top + bottom) / 2f
}

data class ParsedTag(
    val productName: String?,
    val price: Double,
    val isPerKg: Boolean = false
)
