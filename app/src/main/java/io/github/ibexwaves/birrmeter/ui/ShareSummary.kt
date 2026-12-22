package io.github.ibexwaves.birrmeter.ui

import android.content.Context
import io.github.ibexwaves.birrmeter.R
import io.github.ibexwaves.birrmeter.data.SessionEntity
import io.github.ibexwaves.birrmeter.data.SessionTotals

/**
 * Plain-text summary of a session for sharing: the date, the time range and the totals. It holds
 * no names and no reference numbers.
 */
fun sessionSummaryText(context: Context, s: SessionEntity, t: SessionTotals): String {
    val res = context.resources
    val end = s.endedAt?.let { timeOf(it) } ?: "…"
    val fares = res.getQuantityString(R.plurals.common_fares, t.fareCount, t.fareCount)
    val payments = res.getQuantityString(R.plurals.session_payments_n, t.paymentCount, t.paymentCount)
    return listOf(
        context.getString(R.string.session_share_title, dateOf(s.startedAt)),
        "${timeOf(s.startedAt)} – $end · ${durationOf(s.startedAt, s.endedAt)}",
        "${context.getString(R.string.common_received)}: +${money(t.receivedCents)} ETB ($fares)",
        "${context.getString(R.string.session_paid_out)}: −${money(t.paidOutCents)} ETB ($payments)"
    ).joinToString("\n")
}
