package com.marketsayar.app.model

import java.util.UUID

data class CartItem(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val unitPrice: Double,
    val quantity: Int = 1,
    val addedByCamera: Boolean = true,
    val timestampMs: Long = System.currentTimeMillis()
) {
    val lineTotal: Double
        get() = unitPrice * quantity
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
    val price: Double
)
