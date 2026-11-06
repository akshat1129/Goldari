package com.akshat.staffregister.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class WageCreditPlannerTest {
    @Test fun firstCompletionInsertsOnce() =
        assertEquals(WageCreditAction.Insert(50_000), WageCreditPlanner.plan(null, 50_000))

    @Test fun repeatedSaveDoesNothing() =
        assertEquals(WageCreditAction.None, WageCreditPlanner.plan(50_000, 50_000))

    @Test fun correctionUpdatesInsteadOfDuplicating() =
        assertEquals(WageCreditAction.Update(25_000), WageCreditPlanner.plan(50_000, 25_000))

    @Test fun clearingAHalfRemovesCredit() =
        assertEquals(WageCreditAction.Delete, WageCreditPlanner.plan(50_000, null))

    @Test fun fullAbsenceRemovesExistingCredit() =
        assertEquals(WageCreditAction.Delete, WageCreditPlanner.plan(25_000, 0))

    @Test fun absenceWithNoCreditDoesNothing() =
        assertEquals(WageCreditAction.None, WageCreditPlanner.plan(null, 0))

    @Test fun incompleteWithNoCreditDoesNothing() =
        assertEquals(WageCreditAction.None, WageCreditPlanner.plan(null, null))
}
