package com.marketsayar.app.data

import android.content.Context
import com.marketsayar.app.model.CartItem
import com.marketsayar.app.model.ShoppingBasket
import org.json.JSONArray
import org.json.JSONObject

data class SavedBasketsState(
    val baskets: List<ShoppingBasket>,
    val activeBasketId: String
)

/**
 * Lightweight local persistence for multiple shopping baskets and active selection.
 * Automatically migrates v1.0.0 single-basket data into "Sepet 1".
 */
class CartStore(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadState(): SavedBasketsState {
        val rawBaskets = prefs.getString(KEY_BASKETS, null)
        if (rawBaskets != null) {
            try {
                val array = JSONArray(rawBaskets)
                val baskets = buildList {
                    for (i in 0 until array.length()) {
                        val bObj = array.getJSONObject(i)
                        val itemsArr = bObj.optJSONArray("items") ?: JSONArray()
                        add(
                            ShoppingBasket(
                                id = bObj.getString("id"),
                                name = bObj.getString("name"),
                                items = parseItemsArray(itemsArr),
                                createdAtMs = bObj.optLong("createdAtMs", System.currentTimeMillis())
                            )
                        )
                    }
                }
                if (baskets.isNotEmpty()) {
                    val savedActiveId = prefs.getString(KEY_ACTIVE_BASKET_ID, null)
                    val validActiveId = if (baskets.any { it.id == savedActiveId }) {
                        savedActiveId!!
                    } else {
                        baskets.first().id
                    }
                    return SavedBasketsState(baskets, validActiveId)
                }
            } catch (_: Exception) {
                // Fall through to default state
            }
        }

        // Migrate v1.0.0 single-list items if present
        val legacyRaw = prefs.getString(KEY_LEGACY_ITEMS, null)
        val migratedItems = if (legacyRaw != null) {
            try {
                parseItemsArray(JSONArray(legacyRaw))
            } catch (_: Exception) {
                emptyList()
            }
        } else {
            emptyList()
        }

        val initialBasket = ShoppingBasket(name = "Sepet 1", items = migratedItems)
        val state = SavedBasketsState(listOf(initialBasket), initialBasket.id)
        saveState(state)
        return state
    }

    fun saveState(state: SavedBasketsState) {
        val basketsArray = JSONArray()
        state.baskets.forEach { basket ->
            val itemsArray = JSONArray()
            basket.items.forEach { item ->
                itemsArray.put(
                    JSONObject().apply {
                        put("id", item.id)
                        put("name", item.name)
                        put("unitPrice", item.unitPrice)
                        put("quantity", item.quantity)
                        put("isByWeight", item.isByWeight)
                        put("weightKg", item.weightKg)
                        put("addedByCamera", item.addedByCamera)
                        put("timestampMs", item.timestampMs)
                    }
                )
            }
            basketsArray.put(
                JSONObject().apply {
                    put("id", basket.id)
                    put("name", basket.name)
                    put("items", itemsArray)
                    put("createdAtMs", basket.createdAtMs)
                }
            )
        }
        prefs.edit()
            .putString(KEY_BASKETS, basketsArray.toString())
            .putString(KEY_ACTIVE_BASKET_ID, state.activeBasketId)
            .apply()
    }

    private fun parseItemsArray(array: JSONArray): List<CartItem> = buildList {
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            add(
                CartItem(
                    id = obj.getString("id"),
                    name = obj.getString("name"),
                    unitPrice = obj.getDouble("unitPrice"),
                    quantity = obj.optInt("quantity", 1).coerceAtLeast(1),
                    isByWeight = obj.optBoolean("isByWeight", false),
                    weightKg = obj.optDouble("weightKg", 1.0).coerceAtLeast(0.01),
                    addedByCamera = obj.optBoolean("addedByCamera", true),
                    timestampMs = obj.optLong("timestampMs", System.currentTimeMillis())
                )
            )
        }
    }

    companion object {
        private const val PREFS_NAME = "marketsayar_cart_prefs"
        private const val KEY_LEGACY_ITEMS = "cart_items_json"
        private const val KEY_BASKETS = "baskets_json"
        private const val KEY_ACTIVE_BASKET_ID = "active_basket_id"
    }
}
