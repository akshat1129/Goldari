package com.akshat.staffregister.data.billing

import android.content.Context
import com.akshat.staffregister.domain.Cart

/** Keeps the cart in progress in app preferences, never in the database (scope 13.1). */
class CartStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("billing", Context.MODE_PRIVATE)

    fun load(): Cart = CartCodec.decode(prefs.getString(KEY, null)) ?: Cart()

    fun save(cart: Cart) {
        prefs.edit().apply { if (cart.isEmpty) remove(KEY) else putString(KEY, CartCodec.encode(cart)) }.apply()
    }

    private companion object {
        const val KEY = "cart"
    }
}
