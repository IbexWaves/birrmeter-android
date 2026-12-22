package io.github.ibexwaves.birrmeter.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

/** A finished session with its totals, for the History list. Amounts are in cents. */
data class SessionSummary(
    val id: Long, val startedAt: Long, val endedAt: Long?, val state: String,
    val receivedCents: Long, val paidOutCents: Long, val fareCount: Int, val paymentCount: Int
)

/** Totals of one session. [fareCount] counts payments received and [paymentCount] payments made. */
data class SessionTotals(val receivedCents: Long, val paidOutCents: Long, val fareCount: Int, val paymentCount: Int)

/**
 * Queries for sessions and payments. Flows feed the screens;
 * suspend functions are one-off reads and writes.
 */
@Dao
interface SessionDao {
    @Insert suspend fun insertSession(s: SessionEntity): Long
    @Update suspend fun updateSession(s: SessionEntity)
    /** Restores a deleted session under its old id, so its payments stay attached. */
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertSessionKeepId(s: SessionEntity): Long

    @Query("SELECT * FROM sessions WHERE state = 'ACTIVE' AND deletedAt IS NULL LIMIT 1")
    fun activeSession(): Flow<SessionEntity?>

    @Query("SELECT * FROM sessions WHERE state = 'FINISHED' AND deletedAt IS NULL AND isDemo = 0 ORDER BY startedAt DESC")
    fun history(): Flow<List<SessionEntity>>

    /** Skips a payment whose txId is already stored. Returns -1 when skipped. */
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertTx(t: TransactionEntity): Long

    @Query("SELECT EXISTS(SELECT 1 FROM tombstones WHERE txId = :txId)") suspend fun isDeleted(txId: String): Boolean

    @Query("SELECT * FROM transactions WHERE sessionId = :id ORDER BY smsTime DESC")
    fun transactions(id: Long): Flow<List<TransactionEntity>>

    /**
     * Totals are calculated from the payments and never
     * stored. Paid out includes service fee and VAT.
     */
    @Query("""
        SELECT
          COALESCE(SUM(CASE WHEN direction='CREDIT' THEN amountCents END), 0) AS receivedCents,
          COALESCE(SUM(CASE WHEN direction='DEBIT' THEN amountCents + feeCents + vatCents END), 0) AS paidOutCents,
          COALESCE(SUM(CASE WHEN direction='CREDIT' THEN 1 END), 0) AS fareCount,
          COALESCE(SUM(CASE WHEN direction='DEBIT' THEN 1 END), 0) AS paymentCount
        FROM transactions WHERE sessionId = :id AND excluded = 0
    """)
    fun totals(id: Long): Flow<SessionTotals>

    /** Moves payments to another session. Split, move and merge all use it. */
    @Query("UPDATE transactions SET sessionId = :to WHERE txId IN (:txIds)")
    suspend fun moveTransactions(txIds: List<String>, to: Long)

    @Query("UPDATE transactions SET excluded = :excluded WHERE txId IN (:txIds)")
    suspend fun setExcluded(txIds: List<String>, excluded: Boolean)

    @Query("SELECT * FROM sessions WHERE state = 'ACTIVE' AND deletedAt IS NULL LIMIT 1")
    suspend fun activeOnce(): SessionEntity?

    @Query("SELECT * FROM sessions WHERE id = :id")
    suspend fun sessionById(id: Long): SessionEntity?

    @Query("SELECT * FROM transactions WHERE sessionId = :id ORDER BY smsTime ASC")
    suspend fun txOnce(id: Long): List<TransactionEntity>

    /**
     * Balance after the most recent payment before [t], in any session. The balance check uses it.
     */
    @Query("SELECT balanceCents FROM transactions WHERE smsTime < :t ORDER BY smsTime DESC LIMIT 1")
    suspend fun previousBalance(t: Long): Long?

    @Query("SELECT DISTINCT sessionId FROM transactions WHERE txId IN (:txIds)")
    suspend fun sessionIdsOf(txIds: List<String>): List<Long>

    /** Deletes demo sessions. Their payments go with them through the foreign-key cascade. */
    @Query("DELETE FROM sessions WHERE isDemo = 1")
    suspend fun deleteDemoSessions()

    @Query("SELECT * FROM transactions WHERE txId = :txId")
    fun tx(txId: String): Flow<TransactionEntity?>

    /** Finished sessions that have at least one payment, newest first. */
    @Query("""
        SELECT s.id AS id, s.startedAt AS startedAt, s.endedAt AS endedAt, s.state AS state,
          COALESCE(SUM(CASE WHEN t.direction='CREDIT' AND t.excluded=0 THEN t.amountCents END), 0) AS receivedCents,
          COALESCE(SUM(CASE WHEN t.direction='DEBIT' AND t.excluded=0 THEN t.amountCents + t.feeCents + t.vatCents END), 0) AS paidOutCents,
          COALESCE(SUM(CASE WHEN t.direction='CREDIT' AND t.excluded=0 THEN 1 END), 0) AS fareCount,
          COALESCE(SUM(CASE WHEN t.direction='DEBIT' AND t.excluded=0 THEN 1 END), 0) AS paymentCount
        FROM sessions s LEFT JOIN transactions t ON t.sessionId = s.id
        WHERE s.state = 'FINISHED' AND s.deletedAt IS NULL AND s.isDemo = 0
        GROUP BY s.id HAVING COUNT(t.txId) > 0 ORDER BY s.startedAt DESC
    """)
    fun historySummaries(): Flow<List<SessionSummary>>

    @Query("SELECT * FROM sessions WHERE id = :id")
    fun session(id: Long): Flow<SessionEntity?>

    @Query("SELECT * FROM transactions WHERE txId IN (:ids)")
    suspend fun txByIds(ids: List<String>): List<TransactionEntity>

    @Query("DELETE FROM sessions WHERE id = :id AND NOT EXISTS (SELECT 1 FROM transactions WHERE sessionId = :id)")
    suspend fun deleteSessionIfEmpty(id: Long)

    /** Records ids of removed payments so a later catch-up does not store them again. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTombstones(t: List<TombstoneEntity>)

    /** Permanently removes a session that was soft-deleted. */
    @Query("DELETE FROM sessions WHERE id = :id AND deletedAt IS NOT NULL")
    suspend fun purgeIfDeleted(id: Long)

    @Query("SELECT id FROM sessions WHERE deletedAt IS NOT NULL")
    suspend fun deletedSessionIds(): List<Long>

    @Query("DELETE FROM transactions WHERE txId IN (:ids)")
    suspend fun deleteTx(ids: List<String>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTxs(t: List<TransactionEntity>)

    /** Forgets removed-payment ids, so that an undo can bring the payments back. */
    @Query("DELETE FROM tombstones WHERE txId IN (:ids)")
    suspend fun deleteTombstones(ids: List<String>)
}
