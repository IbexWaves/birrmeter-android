package io.github.ibexwaves.birrmeter.data

import androidx.room.*

/** One driving session. Times are in milliseconds. */
@Entity(tableName = "sessions")
data class SessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startedAt: Long,                 // Phone time. Catch-up reads the inbox from here.
    val endedAt: Long? = null,           // Null while the session is ACTIVE.
    val state: String,                   // ACTIVE or FINISHED.
    val baselineCents: Long? = null,     // Last known balance before the start, for the balance check.
    val deletedAt: Long? = null,         // Set by a soft delete; removed when the undo bar times out.
    val isDemo: Boolean = false          // A replay session built from inbox messages. Never shown in History.
)

/** One payment. Amounts are in cents. */
@Entity(
    tableName = "transactions",
    foreignKeys = [ForeignKey(entity = SessionEntity::class, parentColumns = ["id"], childColumns = ["sessionId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("sessionId")]
)
data class TransactionEntity(
    @PrimaryKey val txId: String,        // Unique across all sessions, so a payment is never counted twice.
    val sessionId: Long,
    val direction: String,               // CREDIT or DEBIT.
    val type: String,                    // Template type, such as P2P_RECEIVED.
    val amountCents: Long, val feeCents: Long, val vatCents: Long, val balanceCents: Long,
    val party: String,
    val smsTime: Long,                   // Phone arrival time. Decides which session the payment is in.
    val messageTime: Long?,              // Time printed in the message. Only displayed.
    val excluded: Boolean = false,
    val verification: String = "NOT_CHECKED"   // VERIFIED, UNVERIFIED or NOT_CHECKED (balance check).
)

/** Id of a removed payment, so a later catch-up does not store it again. Nothing else is kept. */
@Entity(tableName = "tombstones")
data class TombstoneEntity(@PrimaryKey val txId: String)
