package com.marketsayar.app.data

import android.content.Context
import com.marketsayar.app.model.CartItem
import org.json.JSONArray
import org.json.JSONObject

/**
 * Lightweight local persistence for the shopping basket so items are preserved
 * if the user locks their phone or switches apps while shopping.
 */
class CartStore(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadItems(): List<CartItem> {
        val raw = prefs.getString(KEY_ITEMS, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    add(
                        CartItem(
                            id = obj.getString("id"),
                            name = obj.getString("name"),
                            unitPrice = obj.getDouble("unitPrice"),
                            quantity = obj.optInt("quantity", 1).coerceAtLeast(1),
                            addedByCamera = obj.optBoolean("addedByCamera", true),
                            timestampMs = obj.optLong("timestampMs", System.currentTimeMillis())
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveItems(items: List<CartItem>) {
        val array = JSONArray()
        items.forEach { item ->
            val obj = JSONObject().apply {
                put("id", item.id)
                put("name", item.name)
                put("unitPrice", item.unitPrice)
                put("quantity", item.quantity)
                put("addedByCamera", item.addedByCamera)
                put("timestampMs", item.timestampMs)
            }
            array.put(obj)
        }
        prefs.edit().putString(KEY_ITEMS, array.toString()).apply()
    }

    companion object {
        private const val PREFS_NAME = "marketsayar_cart_prefs"
        private const val KEY_ITEMS = "cart_items_json"
    }
}
