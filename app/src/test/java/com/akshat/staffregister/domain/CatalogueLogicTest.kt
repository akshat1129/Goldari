package com.akshat.staffregister.domain

import com.akshat.staffregister.domain.model.PricingUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogueLogicTest {
    private fun item(
        id: String, name: String, category: String? = null, unit: PricingUnit = PricingUnit.KG,
        pack: String? = null, price: Long = 4_800, archived: Boolean = false
    ) = CatalogueItem(id, name, category, unit, pack, price, archived)

    private val items = listOf(
        item("1", "Rice (loose)", "grains"),
        item("2", "Rice 25 kg bag", "grains", PricingUnit.PACK, "bag", 115_000),
        item("3", "Basmati rice", "grains"),
        item("4", "Sugar (loose)", "grains"),
        item("5", "Mustard oil", "oil", PricingUnit.LITRE, price = 18_000),
        item("6", "Matchbox", null, PricingUnit.PIECE, price = 200),
        item("7", "Jeera", "spices", PricingUnit.HUNDRED_GRAM, price = 6_000)
    )

    private fun names(list: List<CatalogueItem>) = list.map { it.name }

    // ----- units -----

    @Test fun looseAndPackedUnits() {
        assertTrue(PricingUnit.KG.isLoose)
        assertTrue(PricingUnit.HUNDRED_GRAM.isLoose)
        assertTrue(PricingUnit.LITRE.isLoose)
        assertFalse(PricingUnit.PIECE.isLoose)
        assertFalse(PricingUnit.PACK.isLoose)
        assertTrue(PricingUnit.PACK.needsPackLabel)
        assertFalse(PricingUnit.PIECE.needsPackLabel)
    }

    @Test fun priceLabelsReadNaturally() {
        assertEquals("₹48 per kg", CatalogueRules.priceLabel(items[0]))
        assertEquals("₹1,150 per bag", CatalogueRules.priceLabel(items[1]))
        assertEquals("₹180 per litre", CatalogueRules.priceLabel(items[4]))
        assertEquals("₹2 per piece", CatalogueRules.priceLabel(items[5]))
        assertEquals("₹60 per 100 g", CatalogueRules.priceLabel(items[6]))
        assertEquals("₹12.50 per kg", CatalogueRules.priceLabel(item("x", "Salt", price = 1_250)))
        assertEquals("per pack", CatalogueRules.perLabel(PricingUnit.PACK, null))
    }

    // ----- the item form -----

    @Test fun draftNeedsNamePriceAndPackLabel() {
        val ok = ItemDraft("Rice", null, PricingUnit.KG, null, 4_800)
        assertNull(CatalogueRules.draftError(ok))
        assertEquals(ItemDraftError.NAME_MISSING, CatalogueRules.draftError(ok.copy(name = "  ")))
        assertEquals(ItemDraftError.PRICE_MISSING, CatalogueRules.draftError(ok.copy(pricePaise = null)))
        assertEquals(ItemDraftError.PRICE_MISSING, CatalogueRules.draftError(ok.copy(pricePaise = 0)))
        assertEquals(ItemDraftError.PRICE_MISSING, CatalogueRules.draftError(ok.copy(pricePaise = -100)))
        assertEquals(ItemDraftError.PACK_LABEL_MISSING, CatalogueRules.draftError(ok.copy(pricingUnit = PricingUnit.PACK)))
        assertEquals(ItemDraftError.PACK_LABEL_MISSING, CatalogueRules.draftError(ok.copy(pricingUnit = PricingUnit.PACK, packLabel = " ")))
        assertNull(CatalogueRules.draftError(ok.copy(pricingUnit = PricingUnit.PACK, packLabel = "bag")))
    }

    @Test fun cleanedDraftTidiesNameAndKeepsPackLabelOnlyForPacks() {
        val packed = CatalogueRules.cleaned(ItemDraft("  Rice   25 kg  bag ", "c", PricingUnit.PACK, " Bag ", 115_000))!!
        assertEquals("Rice 25 kg bag", packed.name)
        assertEquals("bag", packed.packLabel)
        val loose = CatalogueRules.cleaned(ItemDraft("Rice", null, PricingUnit.KG, "bag", 4_800))!!
        assertNull(loose.packLabel)
        assertNull(CatalogueRules.cleaned(ItemDraft("", null, PricingUnit.KG, null, 4_800)))
    }

    @Test fun sameNameIgnoresCaseSpacesAndPunctuationAndIncludesArchived() {
        val list = items + item("8", "Old soap", archived = true)
        assertEquals(listOf("1"), CatalogueRules.sameName("rice LOOSE", list).map { it.id })
        assertEquals(listOf("8"), CatalogueRules.sameName("old-soap", list).map { it.id })
        assertTrue(CatalogueRules.sameName("Rice (loose)", list, excludeId = "1").isEmpty())
        assertTrue(CatalogueRules.sameName("  ", list).isEmpty())
        // The loose and bagged versions are different items (owner decision 11), so no warning.
        assertTrue(CatalogueRules.sameName("Rice", list).isEmpty())
    }

    // ----- categories -----

    @Test fun categoryNamesMustBeFilledAndDifferent() {
        val cats = listOf(CatalogueCategory("a", "Grains", 0), CatalogueCategory("b", "Oil", 1))
        assertEquals(CategoryNameError.BLANK, CatalogueRules.categoryNameError(" ", cats))
        assertEquals(CategoryNameError.BLANK, CatalogueRules.categoryNameError("--", cats))
        assertEquals(CategoryNameError.DUPLICATE, CatalogueRules.categoryNameError("grains", cats))
        assertNull(CatalogueRules.categoryNameError("Grains", cats, excludeId = "a"))
        assertNull(CatalogueRules.categoryNameError("Spices", cats))
    }

    @Test fun categoriesOrderBySortOrderThenName() {
        val cats = listOf(CatalogueCategory("c", "Spices", 2), CatalogueCategory("b", "oil", 0), CatalogueCategory("a", "Grains", 0))
        assertEquals(listOf("a", "b", "c"), CatalogueRules.ordered(cats).map { it.id })
        assertEquals(3, CatalogueRules.nextSortOrder(cats))
        assertEquals(0, CatalogueRules.nextSortOrder(emptyList()))
    }

    @Test fun movingACategoryUpOrDown() {
        val ids = listOf("a", "b", "c")
        assertEquals(listOf("b", "a", "c"), CatalogueRules.move(ids, "b", -1))
        assertEquals(listOf("a", "c", "b"), CatalogueRules.move(ids, "b", +1))
        assertEquals(ids, CatalogueRules.move(ids, "a", -1))
        assertEquals(ids, CatalogueRules.move(ids, "c", +1))
        assertEquals(ids, CatalogueRules.move(ids, "zz", +1))
    }

    // ----- search and chips -----

    @Test fun emptySearchListsEverythingAlphabetically() {
        assertEquals(
            listOf("Basmati rice", "Jeera", "Matchbox", "Mustard oil", "Rice (loose)", "Rice 25 kg bag", "Sugar (loose)"),
            names(CatalogueSearch.apply(items, "  ", CategoryFilter.All))
        )
    }

    @Test fun searchPutsNamesStartingWithTheQueryFirst() {
        assertEquals(
            listOf("Rice (loose)", "Rice 25 kg bag", "Basmati rice"),
            names(CatalogueSearch.apply(items, "ric", CategoryFilter.All))
        )
    }

    @Test fun searchWordsMatchInAnyOrderIgnoringPunctuation() {
        assertEquals(listOf("Rice (loose)"), names(CatalogueSearch.apply(items, "loose rice", CategoryFilter.All)))
        assertEquals(listOf("Rice 25 kg bag"), names(CatalogueSearch.apply(items, "rice bag", CategoryFilter.All)))
        assertEquals(listOf("Rice 25 kg bag"), names(CatalogueSearch.apply(items, "25kg", CategoryFilter.All)))
        assertTrue(CatalogueSearch.apply(items, "ghee", CategoryFilter.All).isEmpty())
    }

    @Test fun aWordStartMatchRanksAboveAMatchInsideAWord() {
        val list = listOf(item("a", "Groundnut oil"), item("b", "Oil can"), item("c", "Boiled rice"))
        assertEquals(listOf("Oil can", "Groundnut oil", "Boiled rice"), names(CatalogueSearch.apply(list, "oil", CategoryFilter.All)))
    }

    @Test fun categoryChipsFilterAndCombineWithSearch() {
        assertEquals(listOf("Mustard oil"), names(CatalogueSearch.apply(items, "", CategoryFilter.Only("oil"))))
        assertEquals(listOf("Matchbox"), names(CatalogueSearch.apply(items, "", CategoryFilter.None)))
        assertEquals(
            listOf("Sugar (loose)", "Rice (loose)"),
            names(CatalogueSearch.apply(items, "loose", CategoryFilter.Only("grains"))).sortedDescending()
        )
        assertTrue(CatalogueSearch.apply(items, "oil", CategoryFilter.Only("grains")).isEmpty())
    }
}
