package io.github.ibexwaves.birrmeter.ui

import androidx.compose.ui.semantics.Role
import android.content.res.Configuration
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.ibexwaves.birrmeter.BirrMeterApp
import io.github.ibexwaves.birrmeter.R
import io.github.ibexwaves.birrmeter.data.SessionSummary
import io.github.ibexwaves.birrmeter.data.SessionTotals
import io.github.ibexwaves.birrmeter.data.TransactionEntity
import io.github.ibexwaves.birrmeter.session.stillDrivingDue
import io.github.ibexwaves.birrmeter.settings.Prefs
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

/**
 * The home screen. With no active session it shows a summary and the Start button; with one it
 * shows the totals, the balance and the payment list. Landscape uses two columns.
 */
@Composable
fun HomeScreen(
    app: BirrMeterApp, granted: Boolean, banner: TransactionEntity?, isDebuggable: Boolean, demoNote: String,
    onSettings: () -> Unit, onHistory: () -> Unit, onOpenSession: (Long, String?) -> Unit, onSetup: () -> Unit,
    onOpenPassenger: (String) -> Unit, onDemo: () -> Unit, onImportHistory: () -> Unit
) {
    val dao = app.db.dao()
    val prefs = app.prefs
    val active by remember { dao.activeSession() }.collectAsState(initial = null)
    val hist by remember { dao.historySummaries() }.collectAsState(initial = emptyList())
    val id = active?.id
    val demo = active?.isDemo == true
    val txs by remember(id) { if (id != null) dao.transactions(id) else flowOf(emptyList()) }.collectAsState(initial = emptyList())
    val zero = SessionTotals(0, 0, 0, 0)
    val totals by remember(id) { if (id != null) dao.totals(id) else flowOf(zero) }.collectAsState(initial = zero)
    var showBalance by remember { mutableStateOf(!prefs.hideBalance) }
    val scope = rememberCoroutineScope()
    var notice by remember { mutableStateOf("") }
    val msgNotSaved = stringResource(R.string.home_empty_not_saved)
    LaunchedEffect(notice) { if (notice.isNotEmpty()) { delay(5000); notice = "" } }
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val balance = txs.firstOrNull()?.balanceCents ?: active?.baselineCents
    val cutoff = System.currentTimeMillis() - 7L * 24 * 3600 * 1000
    val week = hist.filter { it.startedAt >= cutoff }
    // Re-read every minute so the "still driving?" prompt appears without any other event.
    val nowMs by produceState(System.currentTimeMillis()) {
        while (true) { delay(60_000L); value = System.currentTimeMillis() }
    }
    val askStillDriving = active != null && !demo && stillDrivingDue(active!!.startedAt, prefs.stillDrivingAnsweredAt, nowMs)
    val onStart = { if (!granted) onSetup() else { scope.launch { app.manager.start() }; Unit } }

    val topBar: @Composable () -> Unit = { HomeTopBar(granted, id, active?.startedAt, onHistory, onSettings) }
    val notices: @Composable () -> Unit = {
        if (!granted) ErrBanner(onSetup)
        if (askStillDriving) {
            StillDrivingCard(
                durationOf(active!!.startedAt, nowMs),
                onYes = { prefs.updateStillDrivingAnswered(System.currentTimeMillis()) },
                onEnd = { scope.launch { val saved = app.manager.finish(endAtLastPayment = true); if (!saved) notice = msgNotSaved } }
            )
        }
        if (notice.isNotEmpty()) Text(notice, color = Bm.am, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        if (demo) Text("DEMO REPLAY · messages already on this phone, not live", color = Bm.am, fontWeight = FontWeight.Bold, fontSize = 13.sp)
    }
    val toast: @Composable () -> Unit = { if (banner != null) PaymentToast(banner) { onOpenPassenger(banner.txId) } }
    val list: @Composable () -> Unit = {
        if (id != null) {
            if (txs.isEmpty()) BmCard { Text(stringResource(R.string.home_waiting_first), color = Bm.mu) }
            else PaymentList(txs, banner?.txId, prefs.maskRef, onOpenPassenger) { txId -> onOpenSession(id, txId) }
        }
    }
    val controls: @Composable () -> Unit = {
        ControlBar(demo, prefs) { scope.launch { val saved = app.manager.finish(); if (!saved && !demo) notice = msgNotSaved } }
    }
    val startArea: @Composable () -> Unit = {
        StartArea(isDebuggable, demoNote, granted, onStart, onSetup, onDemo, onImportHistory)
    }

    if (landscape) {
        Row(Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(Modifier.weight(1.1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    topBar(); notices()
                    if (id != null) {
                        ActiveHero(totals, 44)
                        BalanceChip(balance, showBalance) { showBalance = !showBalance }
                    } else IdleSummary(hist.firstOrNull(), week, 44)
                }
                if (id != null) controls()
            }
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = if (id != null) Arrangement.spacedBy(12.dp) else Arrangement.Center) {
                if (id != null) { toast(); Box(Modifier.weight(1f)) { list() } } else startArea()
            }
        }
    } else {
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            topBar(); notices(); toast()
            if (id == null) {
                Box(Modifier.weight(1f)) { Column(verticalArrangement = Arrangement.spacedBy(16.dp)) { IdleSummary(hist.firstOrNull(), week, 56) } }
                startArea()
            } else {
                ActiveHero(totals, 56)
                BalanceChip(balance, showBalance) { showBalance = !showBalance }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    SectionLabel(stringResource(R.string.home_payments))
                    if (txs.isNotEmpty()) Text(stringResource(R.string.home_hold_edit), color = Bm.mu, fontSize = 12.sp)
                }
                Box(Modifier.weight(1f)) { list() }
                controls()
            }
        }
    }
}

/** Status pill with the History and Settings buttons. */
@Composable
private fun HomeTopBar(granted: Boolean, id: Long?, startedAt: Long?, onHistory: () -> Unit, onSettings: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 44.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        val since = if (id != null && granted && startedAt != null) stringResource(R.string.common_since_time, timeOf(startedAt)) else null
        StatusPill(
            stringResource(if (!granted) R.string.common_not_listening_status else if (id != null) R.string.home_listening else R.string.home_ready),
            since, if (!granted) Status.ERR else if (id != null) Status.ON else Status.OFF
        )
        Row {
            IconBtn(Ic.clock, stringResource(R.string.home_history), onHistory)
            IconBtn(Ic.sliders, stringResource(R.string.home_settings), onSettings)
        }
    }
}

/**
 * Asks whether the driver is still driving, for a session that has run a long time. Ending the
 * session sets its end to the last payment.
 */
@Composable
private fun StillDrivingCard(running: String, onYes: () -> Unit, onEnd: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape).background(Bm.amt).border(1.dp, Bm.am, shape).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(stringResource(R.string.home_still_title), color = Bm.am, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Text(stringResource(R.string.home_still_body, running), color = Bm.tx, fontSize = 14.sp, lineHeight = 20.sp)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BigButton(stringResource(R.string.home_still_yes), onYes, Modifier.weight(1f))
            HoldButton(stringResource(R.string.home_still_end), onConfirm = onEnd, modifier = Modifier.weight(1f))
        }
    }
}

/** Shown when SMS access is missing. Opens the setup screen. */
@Composable
private fun ErrBanner(onSetup: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Column(Modifier.fillMaxWidth().clip(shape).background(Bm.ert).border(1.dp, Bm.er, shape).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.common_not_listening_status), color = Bm.er, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Text(stringResource(R.string.home_err_body), color = Bm.er, fontSize = 13.sp)
        Box(Modifier.clip(RoundedCornerShape(12.dp)).background(Bm.er).clickable(role = Role.Button, onClick = onSetup).padding(horizontal = 16.dp, vertical = 10.dp)) {
            Text(stringResource(R.string.home_fix_now), color = Bm.eron, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        }
    }
}

/** Banner for a payment that has just arrived. Opens the passenger screen. */
@Composable
private fun PaymentToast(banner: TransactionEntity, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Bm.gn).clickable(role = Role.Button, onClick = onClick).padding(16.dp),
        horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text("+${money(banner.amountCents)} ETB", color = Bm.on, fontWeight = FontWeight.Bold, fontSize = 20.sp)
            Text(stringResource(R.string.home_toast_sub, banner.party), color = Bm.on, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(stringResource(R.string.home_show), color = Bm.on, fontWeight = FontWeight.Bold)
    }
}

/** The last finished session and the total for the past seven days. */
@Composable
private fun IdleSummary(last: SessionSummary?, week: List<SessionSummary>, size: Int) {
    if (last == null) {
        Column(
            Modifier.fillMaxWidth().padding(vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Logo(72.dp)
            Text(stringResource(R.string.common_no_sessions_title), fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.common_no_sessions_body), color = Bm.mu, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 32.dp))
        }
        return
    }
    BmCard(padding = 20.dp) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(stringResource(R.string.home_last_session, dateOf(last.startedAt)), color = Bm.mu, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text(durationOf(last.startedAt, last.endedAt), color = Bm.mu, fontSize = 13.sp)
        }
        Amount(last.receivedCents, "+", if (money(last.receivedCents).length > 9) size - 12 else size, Modifier.padding(top = 8.dp))
        Text(faresText(last.fareCount), color = Bm.mu, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
    }
    BmCard {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(stringResource(R.string.common_last7), color = Bm.mu, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text(sessionsText(week.size), color = Bm.mu, fontSize = 13.sp)
        }
        Amount(week.sumOf { it.receivedCents }, "+", 32, Modifier.padding(top = 6.dp))
    }
}

/** Totals received and paid out in the active session. */
@Composable
private fun ActiveHero(totals: SessionTotals, size: Int) {
    BmCard(padding = 20.dp) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(Bm.gn))
                Text(stringResource(R.string.common_received), color = Bm.mu, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            }
            Text(faresText(totals.fareCount), color = Bm.mu, fontSize = 13.sp)
        }
        Amount(totals.receivedCents, "+", if (money(totals.receivedCents).length > 9) size - 12 else size, Modifier.padding(top = 8.dp))
        Box(Modifier.padding(vertical = 14.dp)) { Hairline() }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BmIcon(Ic.out, Bm.am, 18.dp)
                Text(stringResource(R.string.home_paid_out_count, totals.paymentCount), color = Bm.am, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            }
            Text("−${money(totals.paidOutCents)} ETB", color = Bm.am, fontWeight = FontWeight.Bold, fontSize = 20.sp)
        }
    }
}

/** Wallet balance with a button to show or hide it. */
@Composable
private fun BalanceChip(balance: Long?, show: Boolean, onToggle: () -> Unit) {
    val chip = RoundedCornerShape(999.dp)
    Row(
        Modifier.clip(chip).background(Bm.sf).border(1.dp, Bm.ln, chip).padding(start = 14.dp, top = 2.dp, bottom = 2.dp, end = 2.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            if (balance == null) stringResource(R.string.home_balance_unknown) else if (show) stringResource(R.string.home_balance_value, money(balance)) else stringResource(R.string.home_balance_hidden),
            color = Bm.mu, fontSize = 14.sp
        )
        if (balance != null) {
            IconBtn(if (show) Ic.eyeOff else Ic.eye, stringResource(if (show) R.string.home_cd_hide_balance else R.string.home_cd_show_balance), onToggle, size = 40.dp)
        }
    }
}

/**
 * Payments of the active session. A tap opens a received
 * payment; a long press opens the session with it selected.
 */
@Composable
private fun PaymentList(txs: List<TransactionEntity>, highlightId: String?, mask: Boolean, onOpenPassenger: (String) -> Unit, onLong: (String) -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    LazyColumn(Modifier.clip(shape).background(Bm.sf).border(1.dp, Bm.ln, shape)) {
        itemsIndexed(txs, key = { _, t -> t.txId }) { i, t ->
            if (i > 0) Hairline()
            TxRow(t, highlight = highlightId == t.txId, mask = mask, onClick = { if (t.direction == "CREDIT") onOpenPassenger(t.txId) }, onLong = { onLong(t.txId) })
        }
    }
}

/** Hold-to-finish button and the sound and screen-on toggles. */
@Composable
private fun ControlBar(demo: Boolean, prefs: Prefs, onFinish: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        HoldButton(if (demo) "Hold to stop demo" else stringResource(R.string.home_hold_finish), onConfirm = onFinish, modifier = Modifier.weight(1f))
        ToggleIcon(prefs.soundVibration, Ic.speaker, Ic.speakerOff, stringResource(R.string.home_cd_sound_on), stringResource(R.string.home_cd_sound_off)) { prefs.updateSound(!prefs.soundVibration) }
        ToggleIcon(prefs.keepScreenOn, Ic.sun, Ic.sunOff, stringResource(R.string.home_cd_awake_on), stringResource(R.string.home_cd_awake_off)) { prefs.updateAwake(!prefs.keepScreenOn) }
    }
}

/** The Start button. Debug builds add the two demo actions. */
@Composable
private fun StartArea(isDebuggable: Boolean, demoNote: String, granted: Boolean, onStart: () -> Unit, onSetup: () -> Unit, onDemo: () -> Unit, onImport: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (isDebuggable) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                Text("Demo · replay", color = Bm.mu, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable { if (!granted) onSetup() else onDemo() }.padding(10.dp))
                Text("Demo · load into History", color = Bm.mu, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable { if (!granted) onSetup() else onImport() }.padding(10.dp))
            }
            if (demoNote.isNotEmpty()) Text(demoNote, color = Bm.am, fontSize = 13.sp)
        }
        Text(stringResource(R.string.home_press_start), color = Bm.mu, fontSize = 13.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        PrimaryButton(stringResource(R.string.common_start_session), onClick = onStart, icon = Ic.play)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TxRow(t: TransactionEntity, highlight: Boolean, mask: Boolean, onClick: () -> Unit, onLong: () -> Unit) {
    val credit = t.direction == "CREDIT"
    val unverified = t.verification == "UNVERIFIED"
    Row(
        Modifier.fillMaxWidth().background(if (highlight) Bm.gnt else Bm.sf).combinedClickable(onClick = onClick, onLongClick = onLong).padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(if (credit) Bm.gnt else Bm.amt), contentAlignment = Alignment.Center) {
            BmIcon(if (credit) Ic.inn else Ic.out, if (credit) Bm.gn else Bm.am, 20.dp)
        }
        Column(Modifier.weight(1f)) {
            Text(stringResource(if (credit) R.string.common_tx_from else R.string.common_tx_to, t.party), fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(stringResource(R.string.common_tx_meta, timeOf(t.smsTime), maskRef(t.txId, mask)), color = Bm.mu, fontSize = 13.sp, maxLines = 1)
            if (unverified) {
                Text(
                    stringResource(R.string.common_check_balance), color = Bm.am, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 4.dp).clip(RoundedCornerShape(999.dp)).background(Bm.amt).padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
        val amount = if (credit) t.amountCents else t.amountCents + t.feeCents + t.vatCents
        Text((if (credit) "+" else "−") + money(amount), fontSize = 17.sp, fontWeight = FontWeight.Bold, color = if (credit) Bm.gn else Bm.am, maxLines = 1)
    }
}
