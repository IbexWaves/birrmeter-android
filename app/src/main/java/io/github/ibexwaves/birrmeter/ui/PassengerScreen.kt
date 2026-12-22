package io.github.ibexwaves.birrmeter.ui

import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.ibexwaves.birrmeter.AppLinks
import io.github.ibexwaves.birrmeter.BirrMeterApp
import io.github.ibexwaves.birrmeter.R

/**
 * Full-screen proof for the passenger: amount, payer, time,
 * reference, and whether the balance maths matches.
 */
@Composable
fun PassengerScreen(app: BirrMeterApp, txId: String, onDone: () -> Unit) {
    val ctx = LocalContext.current
    val tx by remember(txId) { app.db.dao().tx(txId) }.collectAsState(initial = null)
    Column(Modifier.fillMaxSize().background(Bm.gn).safeDrawingPadding().padding(20.dp)) {
      Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(40.dp))
        Box(Modifier.size(104.dp).clip(CircleShape).background(Bm.on), contentAlignment = Alignment.Center) { BmIcon(Ic.check, Bm.gn, 60.dp) }
        Spacer(Modifier.height(28.dp))
        Text(stringResource(R.string.passenger_payment_received), color = Bm.on, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        tx?.let { t ->
            Amount(t.amountCents, "", if (money(t.amountCents).length > 8) 60 else 84, Modifier.padding(top = 10.dp), signColor = Bm.on, color = Bm.on, decColor = Bm.on)
            Text("ETB", color = Bm.on, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(24.dp))
            Text(stringResource(R.string.common_tx_from, t.party), color = Bm.on, fontSize = 20.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Text(stringResource(R.string.common_tx_meta, timeOf(t.smsTime), t.txId), color = Bm.on, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 4.dp))
            Spacer(Modifier.height(20.dp))
            when (t.verification) {
                "VERIFIED" -> Row(
                    Modifier.clip(RoundedCornerShape(999.dp)).background(Bm.on).padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BmIcon(Ic.check, Bm.gn, 16.dp)
                    Text(stringResource(R.string.passenger_balance_matches), color = Bm.gn, fontWeight = FontWeight.Bold)
                }
                "UNVERIFIED" -> Text(
                    stringResource(R.string.common_check_balance), color = Bm.am, fontWeight = FontWeight.Bold,
                    modifier = Modifier.clip(RoundedCornerShape(999.dp)).background(Bm.on).padding(horizontal = 18.dp, vertical = 10.dp)
                )
            }
            Text(
                stringResource(R.string.common_open_transaction), color = Bm.on, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                textDecoration = TextDecoration.Underline,
                modifier = Modifier.padding(top = 12.dp).clip(RoundedCornerShape(12.dp))
                    .clickable(role = Role.Button) { openInBrowser(ctx, AppLinks.receipt(t.txId)) }.padding(horizontal = 16.dp, vertical = 12.dp)
            )
        }
      }
        Spacer(Modifier.height(12.dp))
        Box(Modifier.fillMaxWidth().heightIn(min = 64.dp).clip(RoundedCornerShape(20.dp)).background(Bm.on).clickable(role = Role.Button, onClick = onDone), contentAlignment = Alignment.Center) {
            Text(stringResource(R.string.common_done), color = Bm.tx, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
    }
}
