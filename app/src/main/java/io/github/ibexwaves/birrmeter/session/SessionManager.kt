package io.github.ibexwaves.birrmeter.session

import io.github.ibexwaves.birrmeter.data.*
import io.github.ibexwaves.birrmeter.parser.Direction
import io.github.ibexwaves.birrmeter.parser.ParseResult
import io.github.ibexwaves.birrmeter.parser.TelebirrSmsParser
import io.github.ibexwaves.birrmeter.sms.InboxMessage
import io.github.ibexwaves.birrmeter.sms.InboxReader

/**
 * Everything needed to reverse one adjustment (split, move, merge, exclude, remove, delete).
 * [sessions] are the sessions as they were; [txSession] and [txExcluded] hold each affected
 * payment's session and excluded flag. [createdSessionId] is a session the adjustment made,
 * [removed] are payments it deleted and [added] are ids of payments it stored.
 */
data class Undo(
    val sessions: List<SessionEntity>,
    val txSession: Map<String, Long>,
    val txExcluded: Map<String, Boolean>,
    val createdSessionId: Long? = null,
    val removed: List<TransactionEntity> = emptyList(),
    val added: List<String> = emptyList()
)

/** What the undo bar shows. A deleted session is removed permanently when the bar times out. */
data class PendingUndo(val message: String, val undo: Undo, val purgeSessionId: Long? = null)

/**
 * All session rules live here; the screens and the SMS receiver only call these functions.
 * [now] supplies the current time in milliseconds so tests can control it.
 */
class SessionManager(
    private val dao: SessionDao,
    private val parser: TelebirrSmsParser,
    private val inbox: InboxReader,
    private val now: () -> Long = { System.currentTimeMillis() }
) {
    // Lifecycle

    /**
     * Starts a session, or returns the id of the active one: only one session is active at a time.
     * The baseline is the balance in the latest allowed-sender message from before the start.
     */
    suspend fun start(): Long {
        dao.activeOnce()?.let { return it.id }
        val t = now()
        val baseline = inbox.readBefore(t, 20).firstNotNullOfOrNull { m ->
            (parser.parse(m.sender, m.body) as? ParseResult.Ok)?.tx?.balanceCents
        }
        return dao.insertSession(SessionEntity(startedAt = t, state = "ACTIVE", baselineCents = baseline))
    }

    /**
     * Runs a final catch-up and ends the session. Returns false when nothing
     * was kept (a demo, or no payments). With [endAtLastPayment] the session
     * ends at its last payment, not at the current time.
     */
    suspend fun finish(endAtLastPayment: Boolean = false): Boolean {
        catchUp()
        val s = dao.activeOnce() ?: return false
        if (s.isDemo) { clearDemo(); return false }
        val all = dao.txOnce(s.id)
        if (all.isEmpty()) { dao.deleteSessionIfEmpty(s.id); return false }
        val end = if (endAtLastPayment) all.last().smsTime else now()
        dao.updateSession(s.copy(state = "FINISHED", endedAt = end))
        return true
    }

    /**
     * Reads the inbox from the session start. A payment seen
     * twice is stored once, so it is safe to repeat.
     */
    suspend fun catchUp() {
        val s = dao.activeOnce() ?: return
        // A demo session is fed by the replay, message by message.
        if (s.isDemo) return
        for (m in inbox.readSince(s.startedAt)) ingest(m.sender, m.body, m.date)
    }

    /**
     * Returns the stored payment, or null when the message is ignored: no active session, sent
     * before the session started, not a payment, already stored, or removed earlier. [replay] marks
     * a message from the demo replay.
     */
    suspend fun ingest(sender: String, body: String, smsTime: Long, replay: Boolean = false): TransactionEntity? {
        val s = dao.activeOnce() ?: return null
        // Live messages never go into a demo session.
        if (s.isDemo && !replay) return null
        if (smsTime < s.startedAt) return null
        // A replay may store a payment whose id was removed earlier.
        return store(s, sender, body, smsTime, ignoreTombstones = replay)
    }

    /**
     * Parses a message and stores the payment. A message that no template matches is not stored.
     */
    private suspend fun store(
        s: SessionEntity, sender: String, body: String, smsTime: Long, ignoreTombstones: Boolean = false
    ): TransactionEntity? {
        when (val r = parser.parse(sender, body)) {
            is ParseResult.Rejected -> return null
            is ParseResult.Ok -> {
                val tx = r.tx
                if (!ignoreTombstones && dao.isDeleted(tx.txId)) return null
                val entity = TransactionEntity(
                    txId = tx.txId, sessionId = s.id, direction = tx.direction.name, type = tx.type,
                    amountCents = tx.amountCents, feeCents = tx.feeCents, vatCents = tx.vatCents,
                    balanceCents = tx.balanceCents, party = tx.party, smsTime = smsTime,
                    messageTime = tx.messageTimeMillis,
                    verification = verify(tx.direction, tx.amountCents + tx.feeCents + tx.vatCents, tx.balanceCents, smsTime, s)
                )
                return if (dao.insertTx(entity) != -1L) entity else null
            }
        }
    }

    /**
     * Compares the previous balance, plus or minus this payment, with the balance printed
     * in the message. Returns NOT_CHECKED when there is no previous balance.
     */
    private suspend fun verify(dir: Direction, totalCents: Long, balanceCents: Long, smsTime: Long, s: SessionEntity): String {
        val prev = dao.previousBalance(smsTime) ?: s.baselineCents ?: return "NOT_CHECKED"
        val expected = if (dir == Direction.CREDIT) prev + totalCents else prev - totalCents
        return if (expected == balanceCents) "VERIFIED" else "UNVERIFIED"
    }

    // Debug helpers

    /**
     * Creates a demo session and returns the last [count] allowed-sender messages, oldest first.
     */
    suspend fun startReplay(count: Int): List<InboxMessage> {
        clearDemo()
        // An active session is left untouched.
        if (dao.activeOnce() != null) return emptyList()
        val msgs = inbox.readBefore(now(), count).reversed()
        if (msgs.isEmpty()) return emptyList()
        dao.insertSession(SessionEntity(startedAt = msgs.first().date, state = "ACTIVE", isDemo = true))
        return msgs
    }

    /** Feeds one stored message through the normal path, as if it had just arrived. */
    suspend fun replayStep(m: InboxMessage): TransactionEntity? = ingest(m.sender, m.body, m.date, replay = true)

    /** Deletes demo sessions. */
    suspend fun clearDemo() = dao.deleteDemoSessions()

    /**
     * Saves the last [count] messages as one finished
     * session. Returns the number of payments stored.
     */
    suspend fun importAsHistory(count: Int): Int {
        val msgs = inbox.readBefore(now(), count).reversed()
        if (msgs.isEmpty()) return 0
        val sid = dao.insertSession(SessionEntity(startedAt = msgs.first().date, endedAt = msgs.last().date, state = "FINISHED"))
        val s = dao.sessionById(sid) ?: return 0
        var n = 0
        for (m in msgs) if (store(s, m.sender, m.body, m.date, ignoreTombstones = true) != null) n++
        if (n == 0) dao.deleteSessionIfEmpty(sid)
        return n
    }

    // Adjustments; each returns an [Undo]

    // The id lists are processed in chunks of 500 to stay under SQLite's limit on query variables.
    private suspend fun txs(ids: List<String>): List<TransactionEntity> = ids.chunked(500).flatMap { dao.txByIds(it) }
    private suspend fun move(ids: List<String>, to: Long) { ids.chunked(500).forEach { dao.moveTransactions(it, to) } }

    /** Records the sessions and the payments' session and excluded flag before an adjustment. */
    private suspend fun snapshot(sessionIds: Collection<Long>, txIds: List<String>): Undo {
        val t = txs(txIds)
        return Undo(
            sessionIds.distinct().mapNotNull { dao.sessionById(it) },
            t.associate { it.txId to it.sessionId },
            t.associate { it.txId to it.excluded }
        )
    }

    /** Reverses the adjustment that produced [u]. */
    suspend fun undo(u: Undo) {
        u.added.chunked(500).forEach { dao.deleteTx(it) }
        u.sessions.forEach { if (dao.sessionById(it.id) == null) dao.insertSessionKeepId(it) else dao.updateSession(it) }
        if (u.removed.isNotEmpty()) {
            dao.insertTxs(u.removed)
            u.removed.map { it.txId }.chunked(500).forEach { dao.deleteTombstones(it) }
        }
        u.txSession.entries.groupBy({ it.value }, { it.key }).forEach { (sid, ids) -> move(ids, sid) }
        u.txExcluded.entries.groupBy({ it.value }, { it.key }).forEach { (ex, ids) -> ids.chunked(500).forEach { dao.setExcluded(it, ex) } }
        u.createdSessionId?.let { dao.deleteSessionIfEmpty(it) }
    }

    /**
     * Splits [sessionId] at [txId]. With [newer] true, this payment and the newer ones move to a
     * new session; otherwise this payment and the older ones do.
     */
    suspend fun splitHere(sessionId: Long, txId: String, newer: Boolean): Undo? {
        val s = dao.sessionById(sessionId) ?: return null
        // Oldest first.
        val all = dao.txOnce(sessionId)
        val idx = all.indexOfFirst { it.txId == txId }
        if (idx < 0) return null
        val undo = snapshot(listOf(sessionId), all.map { it.txId })
        val moved = if (newer) all.drop(idx) else all.take(idx + 1)
        val keep = all.filter { it !in moved }
        // The newer part carries on as the active session.
        val movedActive = s.state == "ACTIVE" && newer
        val newId = dao.insertSession(
            SessionEntity(
                startedAt = moved.first().smsTime,
                endedAt = if (movedActive) null else moved.last().smsTime,
                state = if (movedActive) "ACTIVE" else "FINISHED"
            )
        )
        move(moved.map { it.txId }, newId)
        val origActive = s.state == "ACTIVE" && !newer
        dao.updateSession(
            s.copy(
                state = if (origActive) "ACTIVE" else "FINISHED",
                startedAt = keep.firstOrNull()?.smsTime ?: s.startedAt,
                endedAt = if (origActive) null else (keep.lastOrNull()?.smsTime ?: s.endedAt ?: now())
            )
        )
        pruneEmpty(listOf(sessionId))
        return undo.copy(createdSessionId = newId)
    }

    /** Moves payments into [toSessionId], or into a new session when it is null. */
    suspend fun moveSelected(txIds: List<String>, toSessionId: Long?): Undo {
        val moved = txs(txIds)
        if (moved.isEmpty()) return Undo(emptyList(), emptyMap(), emptyMap())
        val fromIds = moved.map { it.sessionId }.distinct()
        val undo = snapshot(fromIds + listOfNotNull(toSessionId), txIds)
        val target = toSessionId ?: dao.insertSession(
            SessionEntity(startedAt = moved.minOf { it.smsTime }, endedAt = moved.maxOf { it.smsTime }, state = "FINISHED")
        )
        move(txIds, target)
        (fromIds + target).distinct().forEach { recalc(it) }
        pruneEmpty(fromIds)
        return if (toSessionId == null) undo.copy(createdSessionId = target) else undo
    }

    /** Moves all payments of [fromId] into [intoId] and soft-deletes [fromId]. */
    suspend fun merge(fromId: Long, intoId: Long): Undo {
        val ids = dao.txOnce(fromId).map { it.txId }
        val undo = snapshot(listOf(fromId, intoId), ids)
        move(ids, intoId)
        dao.sessionById(fromId)?.let { dao.updateSession(it.copy(deletedAt = now())) }
        recalc(intoId)
        return undo
    }

    /** Sets whether payments count towards the totals. */
    suspend fun setExcluded(txIds: List<String>, excluded: Boolean): Undo {
        val undo = snapshot(emptyList(), txIds)
        txIds.chunked(500).forEach { dao.setExcluded(it, excluded) }
        return undo
    }

    /**
     * Deletes payments. Their ids are recorded, so catch-up
     * does not bring them back from the inbox.
     */
    suspend fun removePayments(txIds: List<String>): Undo {
        val removed = txs(txIds)
        val sessions = removed.map { it.sessionId }.distinct().mapNotNull { dao.sessionById(it) }
        removed.map { it.txId }.chunked(500).forEach { dao.deleteTx(it) }
        dao.insertTombstones(removed.map { TombstoneEntity(it.txId) })
        pruneEmpty(sessions.map { it.id })
        return Undo(sessions, emptyMap(), emptyMap(), removed = removed)
    }

    /** Deletes finished sessions that have no payments. Active sessions are left alone. */
    private suspend fun pruneEmpty(ids: Collection<Long>) {
        for (id in ids.distinct()) {
            val s = dao.sessionById(id) ?: continue
            if (s.state == "FINISHED" && dao.txOnce(id).isEmpty()) dao.deleteSessionIfEmpty(id)
        }
    }

    /**
     * Moves the start of the active session earlier and stores the
     * messages since then. Returns the count and an undo.
     */
    suspend fun includeEarlier(sinceMillis: Long): Pair<Int, Undo?> {
        val s = dao.activeOnce() ?: return 0 to null
        if (s.isDemo || sinceMillis >= s.startedAt) return 0 to null
        val added = ArrayList<String>()
        for (m in inbox.readSince(sinceMillis)) store(s, m.sender, m.body, m.date)?.let { added += it.txId }
        dao.updateSession(s.copy(startedAt = sinceMillis))
        return added.size to Undo(listOf(s), emptyMap(), emptyMap(), added = added)
    }

    /**
     * Hides a session at once. [purgeSession] removes it permanently when the undo bar times out.
     */
    suspend fun deleteSession(id: Long): Undo {
        val undo = snapshot(listOf(id), emptyList())
        dao.sessionById(id)?.let { dao.updateSession(it.copy(deletedAt = now())) }
        return undo
    }

    /**
     * Permanently removes a soft-deleted session. Its payment ids
     * are recorded so catch-up does not restore them.
     */
    suspend fun purgeSession(id: Long) {
        dao.insertTombstones(dao.txOnce(id).map { TombstoneEntity(it.txId) })
        dao.purgeIfDeleted(id)
    }

    /** Permanently removes every soft-deleted session. */
    suspend fun purgeAllDeleted() { dao.deletedSessionIds().forEach { purgeSession(it) } }

    /**
     * Fits a session's start and end to its first and last payment. An active session keeps no end.
     */
    private suspend fun recalc(sessionId: Long) {
        val s = dao.sessionById(sessionId) ?: return
        val tx = dao.txOnce(sessionId)
        if (tx.isEmpty()) return
        dao.updateSession(
            if (s.state == "ACTIVE") s.copy(startedAt = minOf(s.startedAt, tx.first().smsTime))
            else s.copy(startedAt = tx.first().smsTime, endedAt = tx.last().smsTime)
        )
    }
}
