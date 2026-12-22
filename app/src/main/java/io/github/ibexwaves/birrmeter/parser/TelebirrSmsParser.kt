package io.github.ibexwaves.birrmeter.parser

import java.math.BigDecimal
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * Turns the text of a message into a [ParsedTransaction].
 * A message is accepted only when the sender is allowed, the text has a transaction number and a
 * balance, and a template matches. Anything else is rejected; nothing is guessed.
 * Plain Kotlin with no Android classes, so it runs in JVM tests.
 */
class TelebirrSmsParser(private val pack: TemplatePack) {

    fun parse(sender: String, body: String): ParseResult {
        if (sender !in pack.allowedSenders) return ParseResult.Rejected("sender")
        val text = normalize(body)
        for (lang in pack.languages) {
            val txId = lang.txId.find(text)?.groupValues?.get(1) ?: continue
            val balance = lang.balance.find(text)?.groupValues?.get(1) ?: continue
            for (tpl in lang.templates) {
                val m = tpl.regex.find(text) ?: continue
                val fee = lang.fee.find(text)?.groupValues?.get(1)?.let(::cents) ?: 0L
                val vat = lang.vat.find(text)?.groupValues?.get(1)?.let(::cents) ?: 0L
                return ParseResult.Ok(
                    ParsedTransaction(
                        txId = txId, direction = tpl.direction, type = tpl.type, language = lang.id,
                        amountCents = cents(m.groupValues[tpl.amountGroup]), feeCents = fee, vatCents = vat,
                        balanceCents = cents(balance), party = m.groupValues[tpl.partyGroup].trim(),
                        messageTimeMillis = messageTime(text)
                    )
                )
            }
        }
        return ParseResult.Rejected("no match")
    }

    /** Removes the greeting, applies the replacements and collapses whitespace. */
    internal fun normalize(raw: String): String {
        var t = raw.replace('\u00a0', ' ')
        // The greeting line can hold the account holder's name, so it is removed first.
        pack.greeting?.let { t = it.replaceFirst(t, "") }
        for ((from, to) in pack.replacements) t = t.replace(from, to)
        return t.replace(Regex("\\s+"), " ").trim()
    }

    /** Converts decimal text such as "1,500.00" to cents. */
    private fun cents(s: String): Long = BigDecimal(s.replace(",", "")).movePointRight(2).longValueExact()

    // Messages print the time as 23/11/2026 16:16:42 or as 2026-06-22 16:46:16.
    private val dmy = Regex("(\\d{2})/(\\d{2})/(\\d{4}),? ?(\\d{2}:\\d{2}:\\d{2})")
    private val iso = Regex("(\\d{4})-(\\d{2})-(\\d{2}),? ?(\\d{2}:\\d{2}:\\d{2})")

    private fun messageTime(t: String): Long? {
        val s = dmy.find(t)?.destructured?.let { (d, m, y, hms) -> "$y-$m-$d $hms" }
            ?: iso.find(t)?.destructured?.let { (y, m, d, hms) -> "$y-$m-$d $hms" }
            ?: return null
        return runCatching { SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).parse(s)?.time }.getOrNull()
    }
}
