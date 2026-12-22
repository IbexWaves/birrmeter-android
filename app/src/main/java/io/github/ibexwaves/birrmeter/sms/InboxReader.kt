package io.github.ibexwaves.birrmeter.sms

import android.content.Context
import android.provider.Telephony

/** One message stored in the phone's SMS inbox. [date] is the arrival time in milliseconds. */
data class InboxMessage(val id: Long, val sender: String, val body: String, val date: Long)

/** Read access to stored SMS messages from the allowed senders. */
interface InboxReader {
    /** Messages from allowed senders with date >= [sinceMillis], oldest first. */
    suspend fun readSince(sinceMillis: Long): List<InboxMessage>
    /** Up to [max] messages with date < [beforeMillis], newest first. */
    suspend fun readBefore(beforeMillis: Long, max: Int): List<InboxMessage>
}

/** Reads the phone's SMS inbox (needs READ_SMS). Returns an empty list if permission is missing. */
class ContentResolverInbox(private val context: Context, private val senders: Set<String>) : InboxReader {
    private val projection = arrayOf("_id", "address", "body", "date")
    private val senderClause get() = "address IN (" + senders.joinToString(",") { "?" } + ")"

    override suspend fun readSince(sinceMillis: Long): List<InboxMessage> =
        query("$senderClause AND date >= ?", senders.toTypedArray() + sinceMillis.toString(), "date ASC", Int.MAX_VALUE)

    override suspend fun readBefore(beforeMillis: Long, max: Int): List<InboxMessage> =
        query("$senderClause AND date < ?", senders.toTypedArray() + beforeMillis.toString(), "date DESC", max)

    private fun query(selection: String, args: Array<String>, order: String, max: Int): List<InboxMessage> {
        val out = ArrayList<InboxMessage>()
        try {
            context.contentResolver.query(Telephony.Sms.Inbox.CONTENT_URI, projection, selection, args, order)?.use { c ->
                while (c.moveToNext() && out.size < max) {
                    out.add(InboxMessage(c.getLong(0), c.getString(1) ?: "", c.getString(2) ?: "", c.getLong(3)))
                }
            }
        } catch (e: SecurityException) {
            // READ_SMS is not granted: act as an empty inbox.
            // The UI shows the "not listening" state.
        }
        return out
    }
}
