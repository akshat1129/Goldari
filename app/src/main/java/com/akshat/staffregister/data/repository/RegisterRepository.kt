package com.akshat.staffregister.data.repository

import androidx.room.withTransaction
import com.akshat.staffregister.core.Dates
import com.akshat.staffregister.core.formatInr
import com.akshat.staffregister.data.local.AuditLogEntity
import com.akshat.staffregister.data.local.PartyEntity
import com.akshat.staffregister.data.local.RegisterEntryEntity
import com.akshat.staffregister.data.local.StaffDatabase
import com.akshat.staffregister.domain.PartySummary
import com.akshat.staffregister.domain.RegisterRules
import com.akshat.staffregister.domain.model.PartyType
import com.akshat.staffregister.domain.model.RegisterBook
import com.akshat.staffregister.domain.model.RegisterEntryType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.util.UUID

/** The editable details of a party (the form's fields). */
data class PartyDraft(
    val name: String,
    val type: PartyType,
    val book: RegisterBook,
    val phone: String?,
    val note: String?
)

/** What deleting a party would remove, shown before the owner confirms. */
data class PartyDeletePreview(val entries: Int, val balancePaise: Long)

/**
 * Customers, suppliers and their register entries. Every change is written to the audit log
 * (entity types "party" and "register_entry"), and entry changes return what an Undo needs.
 * Business rules come from [RegisterRules]; nothing here is ever blocked because of a balance.
 */
class RegisterRepository(private val db: StaffDatabase, private val today: () -> String = { Dates.today() }) {
    private val dao get() = db.registerDao()

    /** Every party with its derived balance, archived ones included. */
    fun observeParties(): Flow<List<PartySummary>> =
        combine(dao.observeAllParties(), dao.observePartyBalances()) { parties, balances ->
            val byParty = balances.associate { it.partyId to it.balancePaise }
            parties.map { it.toSummary(byParty[it.id] ?: 0L) }
        }

    fun observeParty(id: String): Flow<PartyEntity?> = dao.observeParty(id)

    /** A party's entries in date order (then the order they were written). */
    fun observeEntries(partyId: String): Flow<List<RegisterEntryEntity>> = dao.observeEntriesFor(partyId)

    // ----- parties -----

    /**
     * Adds a party, and its opening balance as an entry when [openingPaise] is above zero.
     * [openingOutstanding] = true means money is owed (to or by the shop); false = paid in advance.
     * Returns the new party's id, or null if the details are not valid.
     */
    suspend fun addParty(
        draft: PartyDraft,
        openingPaise: Long? = null,
        openingOutstanding: Boolean = true,
        openingDate: String = today()
    ): String? {
        val clean = draft.cleaned() ?: return null
        if (openingPaise != null && RegisterRules.entryError(
                clean.type, RegisterEntryType.OPENING_BALANCE, openingPaise, openingDate, today()
            ) != null
        ) return null
        val id = UUID.randomUUID().toString()
        db.withTransaction {
            val now = System.currentTimeMillis()
            dao.insertParty(
                PartyEntity(id, clean.name, clean.type, clean.book, clean.phone, clean.note, createdAt = now, updatedAt = now)
            )
            audit("party", id, "ADDED", null, describe(clean), now)
            if (openingPaise != null) {
                val entry = RegisterEntryEntity(
                    id = UUID.randomUUID().toString(), partyId = id, entryDate = openingDate,
                    type = RegisterEntryType.OPENING_BALANCE,
                    signedAmountPaise = RegisterRules.signedAmount(RegisterEntryType.OPENING_BALANCE, openingPaise, openingOutstanding),
                    createdAt = now, updatedAt = now
                )
                dao.insertEntry(entry)
                audit("register_entry", entry.id, "ADDED", null, describe(entry, clean.name), now)
            }
        }
        return id
    }

    /**
     * Saves edited details. Changing the book moves the party with its whole history. The type can
     * only change while the party has nothing but an opening balance. Returns false if refused.
     */
    suspend fun updateParty(id: String, draft: PartyDraft): Boolean {
        val clean = draft.cleaned() ?: return false
        return db.withTransaction {
            val current = dao.getParty(id) ?: return@withTransaction false
            if (clean.type != current.type && !RegisterRules.canChangeType(dao.entryTypesFor(id))) {
                return@withTransaction false
            }
            val now = System.currentTimeMillis()
            val updated = current.copy(
                name = clean.name, type = clean.type, book = clean.book,
                phone = clean.phone, note = clean.note, updatedAt = now
            )
            if (updated != current.copy(updatedAt = now)) {
                dao.updateParty(updated)
                audit("party", id, "EDITED", describe(current.toDraft()), describe(clean), now)
            }
            true
        }
    }

    /** True when the party's type may still be changed (only an opening balance, or nothing, recorded). */
    suspend fun canChangeType(id: String): Boolean = RegisterRules.canChangeType(dao.entryTypesFor(id))

    suspend fun setArchived(id: String, archived: Boolean) {
        db.withTransaction {
            val current = dao.getParty(id) ?: return@withTransaction
            if (current.isArchived == archived) return@withTransaction
            val now = System.currentTimeMillis()
            dao.updateParty(current.copy(isArchived = archived, updatedAt = now))
            audit("party", id, if (archived) "ARCHIVED" else "UNARCHIVED", null, current.name, now)
        }
    }

    suspend fun deletePreview(id: String): PartyDeletePreview =
        PartyDeletePreview(entries = dao.entryTypesFor(id).size, balancePaise = dao.partyBalance(id))

    /**
     * Permanently removes a party and all its entries (the foreign key cascades). One audit line
     * records who was deleted and their final balance. The caller saves a safety copy first.
     */
    suspend fun deleteParty(id: String) {
        db.withTransaction {
            val party = dao.getParty(id) ?: return@withTransaction
            val balance = dao.partyBalance(id)
            val entries = dao.entryTypesFor(id).size
            audit(
                "party", id, "DELETED", describe(party.toDraft()),
                "final balance ${formatInr(balance)}, $entries entries", System.currentTimeMillis()
            )
            dao.deleteParty(id)
        }
    }

    // ----- entries -----

    /** Returns the new entry's id (so it can be undone), or null if the entry is not valid. */
    suspend fun addEntry(
        partyId: String,
        type: RegisterEntryType,
        date: String,
        amountPaise: Long,
        note: String?,
        outstanding: Boolean = true
    ): String? = db.withTransaction {
        val party = dao.getParty(partyId) ?: return@withTransaction null
        if (RegisterRules.entryError(party.type, type, amountPaise, date, today()) != null) return@withTransaction null
        val now = System.currentTimeMillis()
        val entry = RegisterEntryEntity(
            id = UUID.randomUUID().toString(), partyId = partyId, entryDate = date, type = type,
            signedAmountPaise = RegisterRules.signedAmount(type, amountPaise, outstanding),
            note = note?.trim()?.ifEmpty { null }, createdAt = now, updatedAt = now
        )
        dao.insertEntry(entry)
        audit("register_entry", entry.id, "ADDED", null, describe(entry, party.name), now)
        entry.id
    }

    /** Returns the entry as it was before (so it can be undone), or null if nothing changed. */
    suspend fun updateEntry(
        id: String,
        type: RegisterEntryType,
        date: String,
        amountPaise: Long,
        note: String?,
        outstanding: Boolean = true
    ): RegisterEntryEntity? = db.withTransaction {
        val old = dao.getEntry(id) ?: return@withTransaction null
        val party = old.partyId?.let { dao.getParty(it) } ?: return@withTransaction null
        if (RegisterRules.entryError(party.type, type, amountPaise, date, today()) != null) return@withTransaction null
        val now = System.currentTimeMillis()
        val updated = old.copy(
            type = type, entryDate = date,
            signedAmountPaise = RegisterRules.signedAmount(type, amountPaise, outstanding),
            note = note?.trim()?.ifEmpty { null }, updatedAt = now
        )
        dao.updateEntry(updated)
        audit("register_entry", id, "EDITED", describe(old, party.name), describe(updated, party.name), now)
        old
    }

    /** Undo of an edit: puts the entry back exactly as it was. */
    suspend fun revertEntry(previous: RegisterEntryEntity) {
        db.withTransaction {
            val current = dao.getEntry(previous.id) ?: return@withTransaction
            val now = System.currentTimeMillis()
            dao.updateEntry(previous.copy(updatedAt = now))
            audit("register_entry", previous.id, "REVERTED", describe(current, null), describe(previous, null), now)
        }
    }

    /** Returns the deleted entry (so it can be restored), or null if nothing was deleted. */
    suspend fun deleteEntry(id: String): RegisterEntryEntity? = db.withTransaction {
        val old = dao.getEntry(id) ?: return@withTransaction null
        val name = old.partyId?.let { dao.getParty(it)?.name } ?: old.oneOffName
        dao.deleteEntry(id)
        audit("register_entry", id, "DELETED", describe(old, name), null, System.currentTimeMillis())
        old
    }

    /** Undo of a delete: puts the exact entry back, unless it exists already or its party is gone. */
    suspend fun restoreEntry(entry: RegisterEntryEntity) {
        db.withTransaction {
            if (dao.getEntry(entry.id) != null) return@withTransaction
            val partyId = entry.partyId
            if (partyId != null && dao.getParty(partyId) == null) return@withTransaction
            val now = System.currentTimeMillis()
            dao.insertEntry(entry.copy(updatedAt = now))
            audit("register_entry", entry.id, "RESTORED", null, describe(entry, null), now)
        }
    }

    // ----- helpers -----

    private fun PartyDraft.cleaned(): PartyDraft? {
        val n = name.trim().replace(Regex("\\s+"), " ")
        if (n.isEmpty()) return null
        return copy(name = n, phone = phone?.trim()?.ifEmpty { null }, note = note?.trim()?.ifEmpty { null })
    }

    private fun PartyEntity.toDraft() = PartyDraft(name, type, book, phone, note)

    private fun PartyEntity.toSummary(balance: Long) =
        PartySummary(id, name, type, book, phone, note, isArchived, balance)

    private fun describe(d: PartyDraft): String =
        "${d.name} ${d.type.name} ${d.book.name}" + (d.phone?.let { " phone=$it" } ?: "") + (d.note?.let { " note=$it" } ?: "")

    private fun describe(e: RegisterEntryEntity, partyName: String?): String =
        "${e.type.name} ${e.entryDate} ${formatInr(e.signedAmountPaise)}" +
            (if (e.settledToday) " settled-today" else "") +
            (e.note?.let { " note=$it" } ?: "") +
            " party=${partyName ?: e.oneOffName ?: e.partyId}"

    private suspend fun audit(type: String, id: String, action: String, before: String?, after: String?, now: Long) {
        db.auditDao().insert(
            AuditLogEntity(entityType = type, entityId = id, action = action, beforeValue = before, afterValue = after, changedAt = now)
        )
    }
}
