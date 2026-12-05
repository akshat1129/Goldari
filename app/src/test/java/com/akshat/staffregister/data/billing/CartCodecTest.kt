package com.akshat.staffregister.data.billing

import com.akshat.staffregister.domain.BillCustomer
import com.akshat.staffregister.domain.Cart
import com.akshat.staffregister.domain.CartLine
import com.akshat.staffregister.domain.model.PricingUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CartCodecTest {
    private val lines = listOf(
        CartLine("i1", "Sugar (loose)", PricingUnit.KG, null, 4_400, 417, 1_835, byAmount = true),
        CartLine(null, "Rice 25 kg bag", PricingUnit.PACK, "bag", 115_000, 2_000, 230_000)
    )

    @Test fun everyKindOfCartComesBackTheSame() {
        listOf(
            Cart(),
            Cart(BillCustomer.WalkIn, lines, 1_000),
            Cart(BillCustomer.Party("p1", "Ramesh Kumar"), lines),
            Cart(BillCustomer.OneOff("Mohan"), lines.take(1))
        ).forEach { cart -> assertEquals(cart, CartCodec.decode(CartCodec.encode(cart))) }
    }

    @Test fun damagedOrMissingTextGivesNoCart() {
        assertNull(CartCodec.decode(null))
        assertNull(CartCodec.decode(""))
        assertNull(CartCodec.decode("{not json"))
        assertNull(CartCodec.decode(CartCodec.encode(Cart(lines = lines)).replace("PACK", "CRATE")))
        assertNull(CartCodec.decode(CartCodec.encode(Cart()).replace("\"v\":1", "\"v\":9")))
    }
}
