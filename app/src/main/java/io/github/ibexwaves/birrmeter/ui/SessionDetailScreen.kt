package io.github.ibexwaves.birrmeter.ui

import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.selectable
import androidx.activity.compose.BackHandler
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.ibexwaves.birrmeter.AppLinks
import io.github.ibexwaves.birrmeter.BirrMeterApp
import io.github.ibexwaves.birrmeter.R
import io.github.ibexwaves.birrmeter.data.SessionTotals
import io.github.ibexwaves.birrmeter.data.TransactionEntity
import io.github.ibexwaves.birrmeter.session.PendingUndo
import io.github.ibexwaves.birrmeter.session.Undo
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class Sheet { SPLIT, MOVE, MERGE, REMOVE, EARLIER, DETAILS }

/** One session: its totals and payments, and the tools to correct them. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SessionDetailScreen(app: BirrMeterApp, sessionId: Long, preselect: String?, onBack: () -> Unit) {
    val dao = app.db.dao()
    val ctx = LocalContext.current
    val session by remember(sessionId) { dao.session(sessionId) }.collectAsState(initial = null)
    // Newest first.
    val txs by remember(sessionId) { dao.transactions(sessionId) }.collectAsState(initial = emptyList())
    val zero = SessionTotals(0, 0, 0, 0)
    val totals by remember(sessionId) { dao.totals(sessionId) }.collectAsState(initial = zero)
    val finished by remember { dao.historySummaries() }.collectAsState(initial = emptyList())
    val active by remember { dao.activeSession() }.collectAsState(initial = null)
    var selected by remember { mutableStateOf(setOfNotNull(preselect)) }
    var anchor by remember { mutableStateOf(preselect) }
    var sheet by remember { mutableStateOf<Sheet?>(null) }
    val shareChooserTitle = stringResource(R.string.session_share_chooser)
    var detailId by remember { mutableStateOf<String?>(null) }
    var note by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val undo = app.pendingUndo
    val selecting = selected.isNotEmpty()

    val msgExcluded = stringResource(R.string.session_msg_excluded)
    val msgIncluded = stringResource(R.string.session_msg_included)
    val msgMovedNew = stringResource(R.string.session_msg_moved_new)
    val msgMovedActive = stringResource(R.string.session_msg_moved_active)
    val msgSplit = stringResource(R.string.session_msg_split)
    val msgMerged = stringResource(R.string.session_msg_merged)
    val msgRemoved = stringResource(R.string.session_msg_removed)
    val msgSessionRemoved = stringResource(R.string.common_undo_session_removed)

    BackHandler(enabled = selecting) { selected = emptySet(); anchor = null }
    LaunchedEffect(undo) {
        val p = undo ?: return@LaunchedEffect
        delay(6000)
        p.purgeSessionId?.let { app.manager.purgeSession(it) }
        app.pendingUndo = null
    }
    fun clearSelection() { selected = emptySet(); anchor = null }
    fun toggle(id: String) {
        selected = if (id in selected) selected - id else selected + id
        anchor = id
    }
    fun done(message: String, u: Undo) { app.pendingUndo = PendingUndo(message, u); clearSelection(); sheet = null }
    fun earlier(since: Long) {
        scope.launch {
            val (n, u) = app.manager.includeEarlier(since)
            if (n == 0 || u == null) { note = ctx.getString(R.string.session_msg_none); sheet = null }
            else done(ctx.resources.getQuantityString(R.plurals.session_added_payments, n, n), u)
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (selecting) {
                val sum = txs.filter { it.txId in selected && it.direction == "CREDIT" && !it.excluded }.sumOf { it.amountCents }
                Row(Modifier.fillMaxWidth().heightIn(min = 44.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBtn(Ic.close, stringResource(R.string.session_cancel), { clearSelection() }, Bm.tx)
                        Text(stringResource(R.string.session_selected, selected.size), fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    }
                    Text("+${money(sum)} ETB", color = Bm.gn, fontWeight = FontWeight.Bold)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip(stringResource(R.string.session_this_newer)) {
                        val i = txs.indexOfFirst { it.txId == anchor }
                        if (i >= 0) selected = txs.subList(0, i + 1).map { it.txId }.toSet()
                    }
                    Chip(stringResource(R.string.session_this_older)) {
                        val i = txs.indexOfFirst { it.txId == anchor }
                        if (i >= 0) selected = txs.subList(i, txs.size).map { it.txId }.toSet()
                    }
                    Chip(stringResource(R.string.session_all)) { selected = txs.map { it.txId }.toSet() }
                }
            } else {
                ScreenHeader(
                    session?.let { dateOf(it.startedAt) } ?: "", onBack,
                    onShare = session?.takeIf { txs.isNotEmpty() }?.let { s ->
                        { shareText(ctx, sessionSummaryText(ctx, s, totals), shareChooserTitle) }
                    }
                )
                session?.let {
                    Text(
                        "${timeOf(it.startedAt)} – ${it.endedAt?.let { e -> timeOf(e) } ?: "…"} · ${durationOf(it.startedAt, it.endedAt)}",
                        color = Bm.mu, fontSize = 13.sp, modifier = Modifier.padding(start = 4.dp)
                    )
                    if (it.state == "ACTIVE") Text(stringResource(R.string.session_active), color = Bm.am, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 4.dp))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Stat(Modifier.weight(1f), stringResource(R.string.common_received), "+${money(totals.receivedCents)}", Bm.gn, faresText(totals.fareCount))
                    Stat(Modifier.weight(1f), stringResource(R.string.session_paid_out), "−${money(totals.paidOutCents)}", Bm.am, pluralText(R.plurals.session_payments_n, totals.paymentCount))
                }
            }

            Box(Modifier.weight(1f)) {
                val shape = RoundedCornerShape(20.dp)
                LazyColumn(Modifier.clip(shape).background(Bm.sf).border(1.dp, Bm.ln, shape)) {
                    itemsIndexed(txs, key = { _, t -> t.txId }) { i, t ->
                        if (i > 0) Hairline()
                        SelectRow(t, selecting, t.txId in selected, app.prefs.maskRef, onClick = { if (selecting) toggle(t.txId) else { detailId = t.txId; sheet = Sheet.DETAILS } }, onLong = { toggle(t.txId) })
                    }
                }
            }
            if (!selecting && txs.isNotEmpty()) Text(stringResource(R.string.session_hint_select), color = Bm.mu, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            if (note.isNotEmpty()) Text(note, color = Bm.am, fontSize = 13.sp)
            if (undo != null) UndoBar(undo.message) { scope.launch { app.manager.undo(undo.undo); app.pendingUndo = null } }

            if (selecting) {
                val allExcluded = txs.filter { it.txId in selected }.all { it.excluded }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BigButton(stringResource(R.string.session_move_to), { sheet = Sheet.MOVE }, Modifier.weight(1f), filled = false)
                    BigButton(stringResource(R.string.session_split_here), { if (anchor != null) sheet = Sheet.SPLIT }, Modifier.weight(1f), filled = false)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BigButton(stringResource(if (allExcluded) R.string.session_include else R.string.session_exclude), {
                        scope.launch { done(if (allExcluded) msgIncluded else msgExcluded, app.manager.setExcluded(selected.toList(), !allExcluded)) }
                    }, Modifier.weight(1f), filled = false)
                    DangerButton(stringResource(R.string.session_remove), { sheet = Sheet.REMOVE }, Modifier.weight(1f))
                }
            } else if (session?.state == "ACTIVE") {
                BigButton(stringResource(R.string.session_include_earlier_btn), { sheet = Sheet.EARLIER }, Modifier.fillMaxWidth(), filled = false)
            } else {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BigButton(stringResource(R.string.session_merge), { sheet = Sheet.MERGE }, Modifier.weight(1f), filled = false)
                    DangerButton(stringResource(R.string.session_delete_session), {
                        scope.launch { app.pendingUndo = PendingUndo(msgSessionRemoved, app.manager.deleteSession(sessionId), sessionId); onBack() }
                    }, Modifier.weight(1f))
                }
            }
        }

        when (sheet) {
            Sheet.SPLIT -> {
                val anchorId = anchor ?: selected.firstOrNull()
                if (anchorId != null) SplitSheet(txs, anchorId, onCancel = { sheet = null }) { newer ->
                    scope.launch { app.manager.splitHere(sessionId, anchorId, newer)?.let { done(msgSplit, it) } }
                }
            }
            Sheet.MOVE -> BottomSheet(onDismiss = { sheet = null }) {
                Text(pluralText(R.plurals.session_move_title, selected.size), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                PickRow(stringResource(R.string.session_new_session), stringResource(R.string.session_new_session_sub)) {
                    scope.launch { done(msgMovedNew, app.manager.moveSelected(selected.toList(), null)) }
                }
                active?.takeIf { it.id != sessionId && !it.isDemo }?.let { a ->
                    PickRow(stringResource(R.string.session_active), stringResource(R.string.common_since_time, timeOf(a.startedAt))) {
                        scope.launch { done(msgMovedActive, app.manager.moveSelected(selected.toList(), a.id)) }
                    }
                }
                finished.filter { it.id != sessionId }.take(6).forEach { s ->
                    PickRow("${dateOf(s.startedAt)} · ${timeOf(s.startedAt)}", "+${money(s.receivedCents)} ETB · ${faresText(s.fareCount)}") {
                        scope.launch { done(ctx.getString(R.string.session_msg_moved_to, dateOf(s.startedAt)), app.manager.moveSelected(selected.toList(), s.id)) }
                    }
                }
            }
            Sheet.MERGE -> BottomSheet(onDismiss = { sheet = null }) {
                Text(stringResource(R.string.session_merge_title), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text(stringResource(R.string.session_merge_body), color = Bm.mu, fontSize = 14.sp)
                finished.filter { it.id != sessionId }.take(6).forEach { s ->
                    PickRow("${dateOf(s.startedAt)} · ${timeOf(s.startedAt)}", "+${money(s.receivedCents)} ETB · ${faresText(s.fareCount)}") {
                        scope.launch { app.pendingUndo = PendingUndo(msgMerged, app.manager.merge(sessionId, s.id)); sheet = null; onBack() }
                    }
                }
                if (finished.none { it.id != sessionId }) Text(stringResource(R.string.session_merge_none), color = Bm.mu)
            }
            Sheet.REMOVE -> BottomSheet(onDismiss = { sheet = null }) {
                Text(pluralText(R.plurals.session_remove_title, selected.size), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text(stringResource(R.string.session_remove_body), color = Bm.mu, fontSize = 15.sp, lineHeight = 22.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BigButton(stringResource(R.string.session_cancel), { sheet = null }, Modifier.weight(1f), filled = false)
                    Box(
                        Modifier.weight(1f).heightIn(min = 52.dp).clip(RoundedCornerShape(16.dp)).background(Bm.er)
                            .clickable(role = Role.Button) { scope.launch { done(msgRemoved, app.manager.removePayments(selected.toList())) } },
                        contentAlignment = Alignment.Center
                    ) { Text(stringResource(R.string.session_remove_btn), color = Bm.eron, fontWeight = FontWeight.Bold) }
                }
            }
            Sheet.EARLIER -> BottomSheet(onDismiss = { sheet = null }) {
                var hours by remember { mutableStateOf(2) }
                Text(stringResource(R.string.session_include_earlier_btn), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text(stringResource(R.string.session_earlier_body), color = Bm.mu, fontSize = 14.sp)
                PickRow(stringResource(R.string.session_start_today), stringResource(R.string.session_from, timeOf(startOfToday()))) { earlier(startOfToday()) }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Stepper("−", stringResource(R.string.session_fewer)) { if (hours > 1) hours-- }
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(stringResource(R.string.session_hours_ago, hours), fontWeight = FontWeight.Bold, fontSize = 20.sp)
                        Text(stringResource(R.string.session_from, timeOf(System.currentTimeMillis() - hours * 3600_000L)), color = Bm.mu, fontSize = 13.sp)
                    }
                    Stepper("+", stringResource(R.string.session_more)) { if (hours < 48) hours++ }
                }
                PrimaryButton(stringResource(R.string.session_include), { earlier(System.currentTimeMillis() - hours * 3600_000L) })
            }
            Sheet.DETAILS -> txs.firstOrNull { it.txId == detailId }?.let { t ->
                PaymentDetailsSheet(t, app.prefs.maskRef, onOpen = { openInBrowser(ctx, AppLinks.receipt(t.txId)) }, onClose = { sheet = null })
            }
            null -> {}
        }
    }
}

@Composable
private fun PaymentDetailsSheet(t: TransactionEntity, mask: Boolean, onOpen: () -> Unit, onClose: () -> Unit) {
    val credit = t.direction == "CREDIT"
    BottomSheet(onDismiss = onClose) {
        Text(stringResource(R.string.session_pay_details_title), fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text(stringResource(if (credit) R.string.common_tx_from else R.string.common_tx_to, t.party), fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Bm.sf2).padding(horizontal = 16.dp, vertical = 6.dp)) {
            DetailRow(stringResource(R.string.session_pay_amount), "${money(t.amountCents)} ETB")
            if (t.feeCents > 0) DetailRow(stringResource(R.string.session_pay_fee), "${money(t.feeCents)} ETB")
            if (t.vatCents > 0) DetailRow(stringResource(R.string.session_pay_vat), "${money(t.vatCents)} ETB")
            if (t.feeCents + t.vatCents > 0) DetailRow(stringResource(R.string.session_pay_total), "${money(t.amountCents + t.feeCents + t.vatCents)} ETB")
            DetailRow(stringResource(R.string.session_pay_balance), "${money(t.balanceCents)} ETB")
            DetailRow(stringResource(R.string.session_pay_time), "${dateOf(t.smsTime)} · ${timeOf(t.smsTime)}")
            DetailRow(stringResource(R.string.session_pay_ref), maskRef(t.txId, mask))
        }
        BigButton(stringResource(R.string.common_open_transaction), onOpen, Modifier.fillMaxWidth(), filled = false)
        Text(stringResource(R.string.session_open_transaction_sub), color = Bm.mu, fontSize = 13.sp)
        BigButton(stringResource(R.string.common_done), onClose, Modifier.fillMaxWidth())
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Bm.mu, fontSize = 14.sp)
        Text(value, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, textAlign = TextAlign.End, modifier = Modifier.padding(start = 12.dp))
    }
}

@Composable
private fun Chip(label: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(999.dp)
    Text(
        label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
        modifier = Modifier.clip(shape).background(Bm.sf).border(1.dp, Bm.ln, shape).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 14.dp, vertical = 9.dp)
    )
}

@Composable
private fun Stat(modifier: Modifier, label: String, amount: String, color: androidx.compose.ui.graphics.Color, sub: String) {
    val shape = RoundedCornerShape(18.dp)
    Column(modifier.clip(shape).background(Bm.sf).border(1.dp, Bm.ln, shape).padding(14.dp)) {
        Text(label, color = Bm.mu, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Text(amount, color = color, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.padding(top = 4.dp))
        Text(sub, color = Bm.mu, fontSize = 13.sp)
    }
}

@Composable
private fun PickRow(title: String, sub: String, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Bm.sf2).clickable(role = Role.Button, onClick = onClick).padding(16.dp)) {
        Text(title, fontWeight = FontWeight.Bold)
        Text(sub, color = Bm.mu, fontSize = 13.sp)
    }
}

@Composable
private fun Stepper(label: String, desc: String, onClick: () -> Unit) {
    Box(
        Modifier.size(60.dp).clip(RoundedCornerShape(18.dp)).background(Bm.sf2).clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = desc },
        contentAlignment = Alignment.Center
    ) { Text(label, fontSize = 26.sp, fontWeight = FontWeight.Bold) }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SelectRow(t: TransactionEntity, selecting: Boolean, checked: Boolean, mask: Boolean, onClick: () -> Unit, onLong: () -> Unit) {
    val credit = t.direction == "CREDIT"
    Row(
        Modifier.fillMaxWidth().background(if (checked) Bm.gnt else Bm.sf).combinedClickable(onClick = onClick, onLongClick = onLong)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically
    ) {
        if (selecting) {
            val box = RoundedCornerShape(8.dp)
            Box(
                Modifier.size(24.dp).clip(box).background(if (checked) Bm.gn else Bm.sf).border(2.dp, if (checked) Bm.gn else Bm.mu, box),
                contentAlignment = Alignment.Center
            ) { if (checked) BmIcon(Ic.check, Bm.on, 14.dp) }
        }
        Box(Modifier.size(40.dp).clip(CircleShape).background(if (credit) Bm.gnt else Bm.amt), contentAlignment = Alignment.Center) {
            BmIcon(if (credit) Ic.inn else Ic.out, if (credit) Bm.gn else Bm.am, 20.dp)
        }
        Column(Modifier.weight(1f)) {
            Text(stringResource(if (credit) R.string.common_tx_from else R.string.common_tx_to, t.party), fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(stringResource(R.string.common_tx_meta, timeOf(t.smsTime), maskRef(t.txId, mask)), color = Bm.mu, fontSize = 13.sp, maxLines = 1)
            if (t.excluded) Text(stringResource(R.string.session_msg_excluded), color = Bm.am, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        val amount = if (credit) t.amountCents else t.amountCents + t.feeCents + t.vatCents
        Text(
            (if (credit) "+" else "−") + money(amount), fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1,
            color = if (t.excluded) Bm.mu else if (credit) Bm.gn else Bm.am,
            textDecoration = if (t.excluded) TextDecoration.LineThrough else null
        )
    }
}

@Composable
private fun SplitSheet(txs: List<TransactionEntity>, anchorId: String, onCancel: () -> Unit, onConfirm: (Boolean) -> Unit) {
    var newer by remember { mutableStateOf(true) }
    val idx = txs.indexOfFirst { it.txId == anchorId }.coerceAtLeast(0)    // The payments are newest first.
    val newerPart = txs.subList(0, idx + 1)
    val olderPart = txs.subList(idx, txs.size)
    val moved = if (newer) newerPart else olderPart
    val stays = if (newer) txs.subList(idx + 1, txs.size) else txs.subList(0, idx)
    fun fares(l: List<TransactionEntity>) = l.count { it.direction == "CREDIT" && !it.excluded }
    fun sum(l: List<TransactionEntity>) = l.filter { it.direction == "CREDIT" && !it.excluded }.sumOf { it.amountCents }
    fun range(l: List<TransactionEntity>) = if (l.isEmpty()) "–" else "${timeOf(l.last().smsTime)} – ${timeOf(l.first().smsTime)}"

    BottomSheet(onDismiss = onCancel) {
        Text(stringResource(R.string.session_split_title), fontSize = 20.sp, fontWeight = FontWeight.Bold)
        OptionRow(newer, stringResource(R.string.session_opt_newer), pluralText(R.plurals.session_payments_n, newerPart.size)) { newer = true }
        OptionRow(!newer, stringResource(R.string.session_opt_older), pluralText(R.plurals.session_payments_n, olderPart.size)) { newer = false }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Preview(Modifier.weight(1f), stringResource(R.string.session_new_session), sum(moved), fares(moved), range(moved))
            Preview(Modifier.weight(1f), stringResource(R.string.session_stays), sum(stays), fares(stays), range(stays))
        }
        Text(stringResource(R.string.session_undo_hint), color = Bm.mu, fontSize = 13.sp)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BigButton(stringResource(R.string.session_cancel), onCancel, Modifier.weight(0.8f), filled = false)
            BigButton(stringResource(R.string.session_split), { onConfirm(newer) }, Modifier.weight(1f))
        }
    }
}

@Composable
private fun OptionRow(on: Boolean, title: String, sub: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(if (on) Bm.gnt else Bm.sf).border(if (on) 2.dp else 1.dp, if (on) Bm.gn else Bm.ln, shape).selectable(selected = on, role = Role.RadioButton, onClick = onClick).padding(16.dp),
        horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) { Text(title, fontWeight = FontWeight.Bold); Text(sub, color = Bm.mu, fontSize = 13.sp) }
        Box(Modifier.size(24.dp).clip(CircleShape).background(if (on) Bm.gn else Bm.sf).border(2.dp, if (on) Bm.gn else Bm.mu, CircleShape), contentAlignment = Alignment.Center) {
            if (on) BmIcon(Ic.check, Bm.on, 14.dp)
        }
    }
}

@Composable
private fun Preview(modifier: Modifier, title: String, sum: Long, fares: Int, range: String) {
    Column(modifier.clip(RoundedCornerShape(16.dp)).background(Bm.sf2).padding(12.dp)) {
        Text(title, color = Bm.mu, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Text("+${money(sum)}", color = Bm.gn, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(faresText(fares), color = Bm.mu, fontSize = 12.sp)
        Text(range, color = Bm.mu, fontSize = 12.sp)
    }
}
