package io.github.ibexwaves.birrmeter.sms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import io.github.ibexwaves.birrmeter.BirrMeterApp
import kotlinx.coroutines.launch

/** Receives incoming SMS, joins multipart messages and hands the text to the session manager. */
class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val parts = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (parts.isNullOrEmpty()) return
        val sender = parts[0].originatingAddress ?: return
        // Amharic text is often split into several SMS parts; join them before parsing.
        val body = parts.joinToString("") { it.messageBody ?: "" }
        // Phone arrival time; it decides which session the payment belongs to.
        val arrival = System.currentTimeMillis()
        val app = context.applicationContext as BirrMeterApp
        // Keeps the receiver alive until the payment is stored.
        val pending = goAsync()
        app.scope.launch {
            try {
                val tx = app.manager.ingest(sender, body, arrival)
                if (tx != null) {
                    app.newPayments.tryEmit(tx)
                    if (tx.direction == "CREDIT") app.alerts.paymentReceived()
                }
            } finally {
                pending.finish()
            }
        }
    }
}
