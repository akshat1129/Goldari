package com.akshat.staffregister.data.backup

import com.akshat.staffregister.data.local.AttendanceEntity
import com.akshat.staffregister.data.local.AuditLogEntity
import com.akshat.staffregister.data.local.EmployeeEntity
import com.akshat.staffregister.data.local.ItemCategoryEntity
import com.akshat.staffregister.data.local.ItemEntity
import com.akshat.staffregister.data.local.LedgerTransactionEntity
import com.akshat.staffregister.data.local.PartyEntity
import com.akshat.staffregister.data.local.RegisterEntryEntity
import com.akshat.staffregister.data.local.WageRateEntity
import com.akshat.staffregister.domain.model.AttendanceStatus
import com.akshat.staffregister.domain.model.LedgerType
import com.akshat.staffregister.domain.model.PartyType
import com.akshat.staffregister.domain.model.PricingUnit
import com.akshat.staffregister.domain.model.RegisterBook
import com.akshat.staffregister.domain.model.RegisterEntryType

/** One employee with a full day (credit), a half day (credit), an unmarked day and a payment. */
fun sampleSnapshot(): BackupSnapshot {
    val emp = EmployeeEntity("e1", "Ravi", true, "driver", 1L, 2L)
    val rate = WageRateEntity("r1", "e1", "2000-01-01", 50_000)
    val a1 = AttendanceEntity("a1", "e1", "2026-11-01", AttendanceStatus.PRESENT, AttendanceStatus.PRESENT, 50_000, 3L, 4L)
    val a2 = AttendanceEntity("a2", "e1", "2026-11-02", AttendanceStatus.PRESENT, AttendanceStatus.ABSENT, 50_000, 3L, 4L)
    val a3 = AttendanceEntity("a3", "e1", "2026-11-03", AttendanceStatus.PRESENT, null, 50_000, 3L, 4L)
    val c1 = LedgerTransactionEntity("t1", "e1", "2026-11-01", LedgerType.WAGE_EARNED, 50_000, null, "a1", 5L, 6L)
    val c2 = LedgerTransactionEntity("t2", "e1", "2026-11-02", LedgerType.WAGE_EARNED, 25_000, null, "a2", 5L, 6L)
    val pay = LedgerTransactionEntity("t3", "e1", "2026-11-05", LedgerType.WAGE_PAYMENT, -30_000, "part payment", null, 7L, 8L)
    val log = AuditLogEntity(1, "attendance", "a1", "SET_FIRST", "UNMARKED", "PRESENT", 9L)
    return BackupSnapshot(100L, listOf(emp), listOf(rate), listOf(a1, a2, a3), listOf(c1, c2, pay), listOf(log))
}

/**
 * The attendance sample plus a register: a main-book customer with an opening balance, a credit
 * sale and a payment; an archived local supplier with an advance (negative opening balance); and a
 * walk-in cash sale settled the same day under a one-off name.
 */
fun sampleSnapshotWithRegister(): BackupSnapshot {
    val customer = PartyEntity("p1", "Sharma Stores", PartyType.CUSTOMER, RegisterBook.MAIN, "98450 00000", "near bus stand", false, 10L, 11L)
    val supplier = PartyEntity("p2", "Gupta Oils", PartyType.SUPPLIER, RegisterBook.LOCAL, null, null, true, 12L, 13L)
    val entries = listOf(
        RegisterEntryEntity("re1", "p1", null, "2026-11-01", RegisterEntryType.OPENING_BALANCE, 1_000_000, false, "from paper register", 14L, 15L),
        RegisterEntryEntity("re2", "p1", null, "2026-11-03", RegisterEntryType.CREDIT_SALE, 2_700_000, false, null, 16L, 17L),
        RegisterEntryEntity("re3", "p1", null, "2026-11-04", RegisterEntryType.PAYMENT_RECEIVED, -1_500_000, false, null, 18L, 19L),
        RegisterEntryEntity("re4", "p2", null, "2026-11-02", RegisterEntryType.OPENING_BALANCE, -50_000, false, null, 20L, 21L),
        RegisterEntryEntity("re5", null, "Walk-in", "2026-11-04", RegisterEntryType.CREDIT_SALE, 120_000, true, null, 22L, 23L)
    )
    return sampleSnapshot().copy(parties = listOf(customer, supplier), registerEntries = entries)
}

/**
 * The register sample plus an item list: two categories; loose rice and a bag of rice in Grains;
 * an archived oil priced per litre; and a matchbox with no category.
 */
fun sampleSnapshotWithCatalogue(): BackupSnapshot {
    val grains = ItemCategoryEntity("c1", "Grains", 0)
    val oil = ItemCategoryEntity("c2", "Oil", 1)
    val items = listOf(
        ItemEntity("i1", "Rice (loose)", "c1", PricingUnit.KG, null, 4_800, false, 30L, 31L),
        ItemEntity("i2", "Rice 25 kg bag", "c1", PricingUnit.PACK, "bag", 115_000, false, 32L, 33L),
        ItemEntity("i3", "Mustard oil", "c2", PricingUnit.LITRE, null, 18_000, true, 34L, 35L),
        ItemEntity("i4", "Matchbox", null, PricingUnit.PIECE, null, 200, false, 36L, 37L)
    )
    return sampleSnapshotWithRegister().copy(itemCategories = listOf(grains, oil), items = items)
}
