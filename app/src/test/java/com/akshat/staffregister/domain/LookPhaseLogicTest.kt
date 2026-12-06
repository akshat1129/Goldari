package com.akshat.staffregister.domain

import com.akshat.staffregister.domain.model.AttendanceStatus
import com.akshat.staffregister.domain.model.PaymentMode
import com.akshat.staffregister.domain.model.RegisterEntryType
import com.akshat.staffregister.ui.attendance.AttendanceRow
import com.akshat.staffregister.ui.attendance.AttendanceUiState
import org.junit.Assert.assertEquals
import org.junit.Test

/** Phase U1: the line under a party's name, the stamp on a new bill, and the attendance day counts. */
class LookPhaseLogicTest {
    private val today = "2026-12-06"

    private fun line(type: RegisterEntryType, paise: Long, date: String = today, bill: Int? = null) =
        LastActivity.describe(type, paise, date, bill, today)

    @Test fun creditBillsAreNamedByNumber() {
        assertEquals("Bill #7 on credit today", line(RegisterEntryType.CREDIT_SALE, 230_000, bill = 7))
        assertEquals("paid ₹1,000 on Bill #7 today", line(RegisterEntryType.PAYMENT_RECEIVED, -100_000, bill = 7))
    }

    @Test fun everyKindOfEntryReadsPlainly() {
        assertEquals("credit sale ₹2,000 today", line(RegisterEntryType.CREDIT_SALE, 200_000))
        assertEquals("paid ₹500 today", line(RegisterEntryType.PAYMENT_RECEIVED, -50_000))
        assertEquals("bought ₹5,000 on credit today", line(RegisterEntryType.PURCHASE_ON_CREDIT, 500_000))
        assertEquals("you paid ₹3,000 today", line(RegisterEntryType.PAYMENT_MADE, -300_000))
        assertEquals("discount ₹50 today", line(RegisterEntryType.DISCOUNT, -5_000))
        assertEquals("opening balance ₹1,200 today", line(RegisterEntryType.OPENING_BALANCE, 120_000))
        assertEquals("set-off ₹400 today", line(RegisterEntryType.SET_OFF, -40_000))
    }

    @Test fun whenSaysTodayYesterdayOrTheDate() {
        assertEquals("today", LastActivity.whenText(today, today))
        assertEquals("yesterday", LastActivity.whenText("2026-12-05", today))
        assertEquals("on 3 Dec", LastActivity.whenText("2026-12-03", today))
        // Another year gets the year too.
        assertEquals("on 28 Dec 2025", LastActivity.whenText("2025-12-28", today))
        assertEquals("paid ₹500 yesterday", line(RegisterEntryType.PAYMENT_RECEIVED, -50_000, date = "2026-12-05"))
    }

    @Test fun theStampSaysHowTheBillWasPaid() {
        assertEquals("PAID · CASH", BillLabels.stamp(PaymentMode.CASH, 115_000, 0))
        assertEquals("PAID · UPI", BillLabels.stamp(PaymentMode.UPI, 115_000, 0))
        assertEquals("ON CREDIT", BillLabels.stamp(null, 0, 115_000))
        assertEquals("PART PAID", BillLabels.stamp(PaymentMode.CASH, 50_000, 65_000))
    }

    @Test fun dayCountsTellPresentAbsentAndNotMarked() {
        val p = AttendanceStatus.PRESENT
        val a = AttendanceStatus.ABSENT
        val state = AttendanceUiState(
            date = today,
            rows = listOf(
                AttendanceRow("1", "Ravi", p, p, true),
                AttendanceRow("2", "Sunita", a, p, true), // half day: present
                AttendanceRow("3", "Mohan", a, a, true),  // absent all day
                AttendanceRow("4", "Imran", null, null, true),
                AttendanceRow("5", "Asha", a, null, true)  // still to mark
            ),
            isLoading = false
        )
        assertEquals(2, state.presentCount)
        assertEquals(1, state.absentCount)
        assertEquals(2, state.unmarkedCount)
    }
}
