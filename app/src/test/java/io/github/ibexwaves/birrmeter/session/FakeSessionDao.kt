package io.github.ibexwaves.birrmeter.session

import io.github.ibexwaves.birrmeter.data.SessionDao
import io.github.ibexwaves.birrmeter.data.SessionEntity
import io.github.ibexwaves.birrmeter.data.SessionSummary
import io.github.ibexwaves.birrmeter.data.SessionTotals
import io.github.ibexwaves.birrmeter.data.TombstoneEntity
import io.github.ibexwaves.birrmeter.data.TransactionEntity
import io.github.ibexwaves.birrmeter.sms.InboxMessage
import io.github.ibexwaves.birrmeter.sms.InboxReader
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/**
 * In-memory [SessionDao] that follows the queries of the real one, so [SessionManager] can be
 * tested on the JVM. Deleting a session also deletes its payments, like the foreign-key cascade.
 */
class FakeSessionDao : SessionDao {
    val sessionRows = linkedMapOf<Long, SessionEntity>()
    val txRows = linkedMapOf<String, TransactionEntity>()
    val tombstones = linkedSetOf<String>()
    private var nextId = 1L

    private fun active() = sessionRows.values.firstOrNull { it.state == "ACTIVE" && it.deletedAt == null }

    private fun totalsOf(list: List<TransactionEntity>): SessionTotals {
        val counted = list.filter { !it.excluded }
        val credits = counted.filter { it.direction == "CREDIT" }
        val debits = counted.filter { it.direction == "DEBIT" }
        return SessionTotals(
            credits.sumOf { it.amountCents },
            debits.sumOf { it.amountCents + it.feeCents + it.vatCents },
            credits.size,
            debits.size
        )
    }

    private fun removeSession(id: Long) {
        sessionRows.remove(id)
        txRows.values.removeAll { it.sessionId == id }
    }

    override suspend fun insertSession(s: SessionEntity): Long {
        val id = if (s.id == 0L) nextId++ else s.id
        sessionRows[id] = s.copy(id = id)
        return id
    }

    override suspend fun updateSession(s: SessionEntity) {
        if (s.id in sessionRows) sessionRows[s.id] = s
    }

    override suspend fun insertSessionKeepId(s: SessionEntity): Long {
        if (s.id in sessionRows) return -1
        sessionRows[s.id] = s
        nextId = maxOf(nextId, s.id + 1)
        return s.id
    }

    override fun activeSession(): Flow<SessionEntity?> = flowOf(active())

    override fun history(): Flow<List<SessionEntity>> = flowOf(
        sessionRows.values.filter { it.state == "FINISHED" && it.deletedAt == null && !it.isDemo }
            .sortedByDescending { it.startedAt }
    )

    override suspend fun insertTx(t: TransactionEntity): Long {
        if (t.txId in txRows) return -1
        txRows[t.txId] = t
        return 1
    }

    override suspend fun isDeleted(txId: String): Boolean = txId in tombstones

    override fun transactions(id: Long): Flow<List<TransactionEntity>> =
        flowOf(txRows.values.filter { it.sessionId == id }.sortedByDescending { it.smsTime })

    override fun totals(id: Long): Flow<SessionTotals> = flowOf(totalsOf(txRows.values.filter { it.sessionId == id }))

    override suspend fun moveTransactions(txIds: List<String>, to: Long) {
        for (id in txIds) txRows[id]?.let { txRows[id] = it.copy(sessionId = to) }
    }

    override suspend fun setExcluded(txIds: List<String>, excluded: Boolean) {
        for (id in txIds) txRows[id]?.let { txRows[id] = it.copy(excluded = excluded) }
    }

    override suspend fun activeOnce(): SessionEntity? = active()

    override suspend fun sessionById(id: Long): SessionEntity? = sessionRows[id]

    override suspend fun txOnce(id: Long): List<TransactionEntity> =
        txRows.values.filter { it.sessionId == id }.sortedBy { it.smsTime }

    override suspend fun previousBalance(t: Long): Long? =
        txRows.values.filter { it.smsTime < t }.maxByOrNull { it.smsTime }?.balanceCents

    override suspend fun sessionIdsOf(txIds: List<String>): List<Long> =
        txRows.values.filter { it.txId in txIds }.map { it.sessionId }.distinct()

    override suspend fun deleteDemoSessions() {
        sessionRows.values.filter { it.isDemo }.map { it.id }.forEach { removeSession(it) }
    }

    override fun tx(txId: String): Flow<TransactionEntity?> = flowOf(txRows[txId])

    override fun historySummaries(): Flow<List<SessionSummary>> = flowOf(
        sessionRows.values
            .filter { it.state == "FINISHED" && it.deletedAt == null && !it.isDemo }
            .filter { s -> txRows.values.any { it.sessionId == s.id } }
            .sortedByDescending { it.startedAt }
            .map { s ->
                val t = totalsOf(txRows.values.filter { it.sessionId == s.id })
                SessionSummary(s.id, s.startedAt, s.endedAt, s.state, t.receivedCents, t.paidOutCents, t.fareCount, t.paymentCount)
            }
    )

    override fun session(id: Long): Flow<SessionEntity?> = flowOf(sessionRows[id])

    override suspend fun txByIds(ids: List<String>): List<TransactionEntity> =
        txRows.values.filter { it.txId in ids }

    override suspend fun deleteSessionIfEmpty(id: Long) {
        if (txRows.values.none { it.sessionId == id }) sessionRows.remove(id)
    }

    override suspend fun insertTombstones(t: List<TombstoneEntity>) {
        tombstones.addAll(t.map { it.txId })
    }

    override suspend fun purgeIfDeleted(id: Long) {
        if (sessionRows[id]?.deletedAt != null) removeSession(id)
    }

    override suspend fun deletedSessionIds(): List<Long> =
        sessionRows.values.filter { it.deletedAt != null }.map { it.id }

    override suspend fun deleteTx(ids: List<String>) {
        txRows.keys.removeAll(ids.toSet())
    }

    override suspend fun insertTxs(t: List<TransactionEntity>) {
        t.forEach { insertTx(it) }
    }

    override suspend fun deleteTombstones(ids: List<String>) {
        tombstones.removeAll(ids.toSet())
    }
}

/** An inbox that holds the messages a test puts in [messages]. */
class FakeInbox(var messages: List<InboxMessage> = emptyList()) : InboxReader {
    override suspend fun readSince(sinceMillis: Long): List<InboxMessage> =
        messages.filter { it.date >= sinceMillis }.sortedBy { it.date }

    override suspend fun readBefore(beforeMillis: Long, max: Int): List<InboxMessage> =
        messages.filter { it.date < beforeMillis }.sortedByDescending { it.date }.take(max)
}
