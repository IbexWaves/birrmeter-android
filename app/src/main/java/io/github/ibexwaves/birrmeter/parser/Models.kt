package io.github.ibexwaves.birrmeter.parser

enum class Direction { CREDIT, DEBIT }

/**
 * A parsed payment. Money is integer cents (1,500.00 ETB is 150000) to avoid floating-point errors.
 */
data class ParsedTransaction(
    val txId: String,
    val direction: Direction,
    val type: String,            // Such as P2P_RECEIVED, MERCHANT_PAID or AIRTIME.
    val language: String,        // The language block that matched: "en", "am" or "om".
    val amountCents: Long,
    val feeCents: Long,
    val vatCents: Long,
    val balanceCents: Long,      // Wallet balance after this payment.
    val party: String,           // Payer, payee, merchant or bank, as written in the message.
    val messageTimeMillis: Long? // Time printed in the message. Only displayed.
) {
    /** What left or entered the wallet: amount plus service fee plus VAT. */
    val totalCents: Long get() = amountCents + feeCents + vatCents
}

/** Outcome of parsing: a payment, or the reason the message was rejected. */
sealed interface ParseResult {
    data class Ok(val tx: ParsedTransaction) : ParseResult
    data class Rejected(val reason: String) : ParseResult   // "sender" or "no match".
}
