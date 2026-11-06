package com.akshat.staffregister.domain

/** What to do with the single wage-credit ledger row linked to an attendance record. */
sealed interface WageCreditAction {
    data object None : WageCreditAction
    data class Insert(val amountPaise: Long) : WageCreditAction
    data class Update(val amountPaise: Long) : WageCreditAction
    data object Delete : WageCreditAction
}

/**
 * Makes attendance -> wage generation idempotent.
 * [existingPaise] is the amount of the current linked credit (null if none).
 * [earnedPaise] is the result of WageCalculator.earnedPaise (null if incomplete).
 */
object WageCreditPlanner {
    fun plan(existingPaise: Long?, earnedPaise: Long?): WageCreditAction {
        val target = earnedPaise?.takeIf { it > 0 }
        return when {
            target == null && existingPaise == null -> WageCreditAction.None
            target == null -> WageCreditAction.Delete
            existingPaise == null -> WageCreditAction.Insert(target)
            existingPaise != target -> WageCreditAction.Update(target)
            else -> WageCreditAction.None
        }
    }
}
