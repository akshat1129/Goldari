package com.akshat.staffregister.domain.model

/**
 * What an item's price is for (scope 8.1). Loose items are weighed or measured, so a bill may sell
 * a fraction of the unit; packed items are counted in whole pieces or packs.
 */
enum class PricingUnit {
    KG,
    HUNDRED_GRAM,
    LITRE,
    PIECE,
    PACK;

    /** Weighed or measured (kg, 100 g, litre), so quantities may be fractional. */
    val isLoose: Boolean get() = this == KG || this == HUNDRED_GRAM || this == LITRE

    /** Only a pack needs a label (bag, tin, box, packet …). */
    val needsPackLabel: Boolean get() = this == PACK
}

/** How a bill was paid (scope 9.3). Credit and Part paid arrive with the register link in Phase B4. */
enum class PaymentMode { CASH, UPI }

/** A bill is never edited; a wrong one is cancelled and kept, struck through (scope 9.4). */
enum class BillStatus { ACTIVE, CANCELLED }
