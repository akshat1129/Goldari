package com.akshat.staffregister.data.backup

/** The owner-facing wording of the restore dialogs. Pure, so it is unit tested. */
object BackupMessages {

    /** What the backup holds and what restoring it will do (shown below the backup's date). */
    fun confirmBody(s: BackupSnapshot): String {
        val payments = s.ledger.count { it.attendanceRecordId == null }
        val lines = buildList {
            add("• ${s.employees.size} employees")
            add("• ${s.attendance.size} attendance days")
            add("• $payments staff payments and advances")
            if (!s.isAttendanceOnly) {
                add("• ${s.parties.size} customers and suppliers")
                add("• ${s.registerEntries.size} register entries")
            }
            if (s.hasCatalogue) add("• ${s.items.size} items in the price list")
        }
        val effect = when {
            s.isAttendanceOnly ->
                "This is an older backup with attendance data only. Restoring replaces the attendance and staff " +
                    "ledger on this phone. The Register and the item list are not changed."
            !s.hasCatalogue ->
                "This backup was made before the item list existed. Restoring replaces the attendance, staff " +
                    "ledger and Register on this phone. The item list is not changed."
            else -> "Restoring replaces ALL data currently on this phone."
        }
        return lines.joinToString("\n") + "\n\n" + effect +
            " If you are unsure, tap Cancel and use \"Back up now\" first."
    }

    /** Shown after a successful restore. */
    fun resultText(r: RestoreSummary): String {
        val main = buildString {
            append("Restored ${r.employees} employees, ${r.attendanceDays} attendance days and ${r.entries} staff payments")
            when {
                r.attendanceOnly -> append(". The Register and the item list were left as they were.")
                r.catalogueKept -> append(
                    ", plus ${r.parties} customers and suppliers with ${r.registerEntries} register entries. " +
                        "The item list was left as it was."
                )
                else -> append(
                    ", plus ${r.parties} customers and suppliers with ${r.registerEntries} register entries, " +
                        "and ${r.items} items."
                )
            }
        }
        val warning = if (r.wageLinkWarnings > 0) {
            "\n\nNote: ${r.wageLinkWarnings} days have a wage entry that doesn't match their attendance. " +
                "Open those days on the Today page to review."
        } else {
            ""
        }
        return main + warning
    }
}
