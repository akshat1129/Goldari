package com.akshat.staffregister.data

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.akshat.staffregister.data.local.StaffDatabase
import com.akshat.staffregister.data.repository.CatalogueRepository
import com.akshat.staffregister.domain.CatalogueSearch
import com.akshat.staffregister.domain.CategoryFilter
import com.akshat.staffregister.domain.ItemDraft
import com.akshat.staffregister.domain.model.PricingUnit
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** The item list (Phase B1) against a real Room database. */
@RunWith(AndroidJUnit4::class)
class CatalogueRepositoryTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var db: StaffDatabase
    private lateinit var repo: CatalogueRepository

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(context, StaffDatabase::class.java).build()
        repo = CatalogueRepository(db)
    }

    @After fun tearDown() = db.close()

    private suspend fun items() = repo.observeItems().first()
    private suspend fun audit(type: String) = db.backupDao().audit().filter { it.entityType == type }

    @Test fun commonItemsAreEnteredAndSearchable() = runBlocking {
        val grains = repo.addCategory("Grains")!!
        val oil = repo.addCategory("Oil")!!
        repo.addItem(ItemDraft("Rice (loose)", grains, PricingUnit.KG, null, 4_800))!!
        repo.addItem(ItemDraft(" Rice  25 kg bag", grains, PricingUnit.PACK, "Bag", 115_000))!!
        repo.addItem(ItemDraft("Mustard oil", oil, PricingUnit.LITRE, null, 18_000))!!
        repo.addItem(ItemDraft("Jeera", null, PricingUnit.HUNDRED_GRAM, null, 6_000))!!

        val all = items()
        assertEquals(listOf("Jeera", "Mustard oil", "Rice (loose)", "Rice 25 kg bag"), all.map { it.name })
        val bag = all.single { it.name == "Rice 25 kg bag" }
        assertEquals("bag", bag.packLabel)
        assertEquals(grains, bag.categoryId)
        assertEquals(listOf("Rice (loose)", "Rice 25 kg bag"), CatalogueSearch.apply(all, "rice", CategoryFilter.All).map { it.name })
        assertEquals(listOf("Mustard oil"), CatalogueSearch.apply(all, "", CategoryFilter.Only(oil)).map { it.name })
        assertEquals(listOf("Grains", "Oil"), repo.observeCategories().first().map { it.name })
        assertEquals(4, audit("item").count { it.action == "ADDED" })
        assertEquals(2, audit("item_category").count { it.action == "ADDED" })
    }

    @Test fun invalidItemsAreRefused() = runBlocking {
        assertNull(repo.addItem(ItemDraft(" ", null, PricingUnit.KG, null, 4_800)))
        assertNull(repo.addItem(ItemDraft("Rice", null, PricingUnit.KG, null, 0)))
        assertNull(repo.addItem(ItemDraft("Rice bag", null, PricingUnit.PACK, null, 4_800)))
        assertNull(repo.addItem(ItemDraft("Rice", "no-such-category", PricingUnit.KG, null, 4_800)))
        assertTrue(items().isEmpty())
    }

    @Test fun editingChangesThePriceAndIsAudited() = runBlocking {
        val id = repo.addItem(ItemDraft("Sugar (loose)", null, PricingUnit.KG, null, 4_200))!!
        assertTrue(repo.updateItem(id, ItemDraft("Sugar (loose)", null, PricingUnit.KG, null, 4_400)))
        assertEquals(4_400L, repo.getItem(id)!!.pricePaise)
        val edit = audit("item").single { it.action == "EDITED" }
        assertTrue(edit.beforeValue!!.contains("₹42"))
        assertTrue(edit.afterValue!!.contains("₹44"))
        // Saving the same details again writes nothing.
        assertTrue(repo.updateItem(id, ItemDraft("Sugar (loose)", null, PricingUnit.KG, null, 4_400)))
        assertEquals(1, audit("item").count { it.action == "EDITED" })
        // Switching to a loose unit drops the pack label.
        assertTrue(repo.updateItem(id, ItemDraft("Sugar 50 kg bag", null, PricingUnit.PACK, "bag", 210_000)))
        assertTrue(repo.updateItem(id, ItemDraft("Sugar", null, PricingUnit.KG, "bag", 4_400)))
        assertNull(repo.getItem(id)!!.packLabel)
        assertFalse(repo.updateItem("missing", ItemDraft("X", null, PricingUnit.KG, null, 100)))
    }

    @Test fun archiveHidesAndRestoreBringsBack() = runBlocking {
        val id = repo.addItem(ItemDraft("Old soap", null, PricingUnit.PIECE, null, 1_500))!!
        assertTrue(repo.setArchived(id, true))
        assertTrue(items().single().isArchived)
        assertTrue(repo.setArchived(id, false))
        assertFalse(items().single().isArchived)
        assertEquals(listOf("ADDED", "ARCHIVED", "UNARCHIVED"), audit("item").map { it.action })
    }

    @Test fun deleteAndUndo() = runBlocking {
        val cat = repo.addCategory("Spices")!!
        val id = repo.addItem(ItemDraft("Jeera", cat, PricingUnit.HUNDRED_GRAM, null, 6_000))!!
        val deleted = repo.deleteItem(id)
        assertNotNull(deleted)
        assertTrue(items().isEmpty())
        repo.restoreItem(deleted!!)
        assertEquals(deleted, repo.getItem(id))
        // Restoring twice does nothing.
        repo.restoreItem(deleted)
        assertEquals(1, items().size)
        // If the category went away meanwhile, the item comes back without one.
        repo.deleteItem(id)
        repo.deleteCategory(cat)
        repo.restoreItem(deleted)
        assertNull(repo.getItem(id)!!.categoryId)
        assertEquals(listOf("ADDED", "DELETED", "RESTORED", "DELETED", "RESTORED"), audit("item").map { it.action })
    }

    @Test fun categoriesRenameMoveAndRefuseDuplicates() = runBlocking {
        val a = repo.addCategory("Grains")!!
        val b = repo.addCategory("Oil")!!
        val c = repo.addCategory("Spices")!!
        assertNull(repo.addCategory("grains"))
        assertNull(repo.addCategory("  "))
        assertFalse(repo.renameCategory(b, "GRAINS"))
        assertTrue(repo.renameCategory(b, "Oil & ghee"))

        repo.moveCategory(c, -1)
        assertEquals(listOf(a, c, b), repo.observeCategories().first().map { it.id })
        repo.moveCategory(a, -1) // already first
        assertEquals(listOf(a, c, b), repo.observeCategories().first().map { it.id })
        assertEquals(listOf(0, 1, 2), repo.observeCategories().first().map { it.sortOrder })
        // A new category goes to the end.
        val d = repo.addCategory("Soap")!!
        assertEquals(d, repo.observeCategories().first().last().id)
        assertEquals(listOf("ADDED", "ADDED", "ADDED", "RENAMED", "MOVED", "ADDED"), audit("item_category").map { it.action })
    }

    @Test fun deletingACategoryKeepsItsItems() = runBlocking {
        val grains = repo.addCategory("Grains")!!
        val rice = repo.addItem(ItemDraft("Rice", grains, PricingUnit.KG, null, 4_800))!!
        val dal = repo.addItem(ItemDraft("Toor dal", grains, PricingUnit.KG, null, 14_000))!!
        repo.setArchived(dal, true)
        assertEquals(2, repo.itemCount(grains))
        assertTrue(repo.deleteCategory(grains))
        assertTrue(repo.observeCategories().first().isEmpty())
        assertNull(repo.getItem(rice)!!.categoryId)
        assertNull(repo.getItem(dal)!!.categoryId)
        assertTrue(repo.getItem(dal)!!.isArchived)
        assertEquals("2 items left without a category", audit("item_category").single { it.action == "DELETED" }.afterValue)
        assertFalse(repo.deleteCategory(grains))
    }
}
