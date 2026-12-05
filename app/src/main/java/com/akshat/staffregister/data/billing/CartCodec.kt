package com.akshat.staffregister.data.billing

import com.akshat.staffregister.domain.BillCustomer
import com.akshat.staffregister.domain.Cart
import com.akshat.staffregister.domain.CartLine
import com.akshat.staffregister.domain.model.PricingUnit
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** The unfinished cart as JSON, so it survives the app being closed (scope 9.1). */
object CartCodec {
    private const val VERSION = 1

    fun encode(cart: Cart): String {
        val root = JSONObject().put("v", VERSION)
        val customer = JSONObject()
        when (val c = cart.customer) {
            BillCustomer.WalkIn -> customer.put("kind", "walkin")
            is BillCustomer.Party -> customer.put("kind", "party").put("partyId", c.partyId).put("name", c.name)
            is BillCustomer.OneOff -> customer.put("kind", "oneoff").put("name", c.name)
        }
        root.put("customer", customer).put("discountPaise", cart.discountPaise)
        val lines = JSONArray()
        cart.lines.forEach { l ->
            lines.put(
                JSONObject()
                    .put("itemId", l.itemId ?: JSONObject.NULL)
                    .put("itemName", l.itemName)
                    .put("pricingUnit", l.pricingUnit.name)
                    .put("packLabel", l.packLabel ?: JSONObject.NULL)
                    .put("ratePaise", l.ratePaise)
                    .put("quantityMilli", l.quantityMilli)
                    .put("amountPaise", l.amountPaise)
                    .put("byAmount", l.byAmount)
            )
        }
        return root.put("lines", lines).toString()
    }

    /** The saved cart, or null when there is none or it cannot be read (it is then dropped). */
    fun decode(text: String?): Cart? {
        if (text.isNullOrBlank()) return null
        return try {
            val root = JSONObject(text)
            if (root.getInt("v") != VERSION) return null
            val c = root.getJSONObject("customer")
            val customer = when (c.getString("kind")) {
                "party" -> BillCustomer.Party(c.getString("partyId"), c.getString("name"))
                "oneoff" -> BillCustomer.OneOff(c.getString("name"))
                else -> BillCustomer.WalkIn
            }
            val arr = root.getJSONArray("lines")
            val lines = (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                CartLine(
                    itemId = o.optStringOrNull("itemId"),
                    itemName = o.getString("itemName"),
                    pricingUnit = PricingUnit.valueOf(o.getString("pricingUnit")),
                    packLabel = o.optStringOrNull("packLabel"),
                    ratePaise = o.getLong("ratePaise"),
                    quantityMilli = o.getLong("quantityMilli"),
                    amountPaise = o.getLong("amountPaise"),
                    byAmount = o.optBoolean("byAmount", false)
                )
            }
            Cart(customer, lines, root.optLong("discountPaise", 0))
        } catch (e: JSONException) {
            null
        } catch (e: IllegalArgumentException) {
            null
        }
    }

    private fun JSONObject.optStringOrNull(key: String): String? = if (isNull(key)) null else getString(key)
}
