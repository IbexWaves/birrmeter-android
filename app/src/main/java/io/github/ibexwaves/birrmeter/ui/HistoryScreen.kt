package io.github.ibexwaves.birrmeter.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.ibexwaves.birrmeter.BirrMeterApp
import io.github.ibexwaves.birrmeter.R
import io.github.ibexwaves.birrmeter.session.PendingUndo
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class)
/** Finished sessions grouped by day, with the total for the past seven days. */
@Composable
fun HistoryScreen(app: BirrMeterApp, onOpen: (Long) -> Unit, onBack: () -> Unit) {
    val sessions by remember { app.db.dao().historySummaries() }.collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    val msgRemoved = stringResource(R.string.common_undo_session_removed)
    val undo = app.pendingUndo
    LaunchedEffect(undo) {
        val p = undo ?: return@LaunchedEffect
        delay(6000)
        p.purgeSessionId?.let { app.manager.purgeSession(it) }
        app.pendingUndo = null
    }
    val cutoff = System.currentTimeMillis() - 7L * 24 * 3600 * 1000
    val week = sessions.filter { it.startedAt >= cutoff }
    // The query returns the newest session first, and grouping keeps that order.
    val grouped = sessions.groupBy { dateOf(it.startedAt) }

    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        ScreenHeader(stringResource(R.string.history_title), onBack)
        if (sessions.isEmpty()) {
            Column(
                Modifier.weight(1f).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically)
            ) {
                Logo(72.dp)
                Text(stringResource(R.string.common_no_sessions_title), fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text(stringResource(R.string.common_no_sessions_body), color = Bm.mu, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 32.dp))
            }
            PrimaryButton(stringResource(R.string.common_start_session), onBack, icon = Ic.play)
        } else {
            BmCard {
                Text(stringResource(R.string.common_last7), color = Bm.mu, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Amount(week.sumOf { it.receivedCents }, "+", 40, Modifier.padding(top = 4.dp))
                Text(faresText(week.sumOf { it.fareCount }) + " · " + sessionsText(week.size), color = Bm.mu, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
            }
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                grouped.forEach { (day, list) ->
                    item(key = "h$day") { SectionLabel(day) }
                    item(key = "g$day") {
                        val shape = RoundedCornerShape(20.dp)
                        Column(Modifier.fillMaxWidth().clip(shape).background(Bm.sf).border(1.dp, Bm.ln, shape)) {
                            list.forEachIndexed { i, s ->
                                if (i > 0) Hairline()
                                Row(
                                    Modifier.fillMaxWidth().combinedClickable(
                                        onClick = { onOpen(s.id) },
                                        onLongClick = { scope.launch { app.pendingUndo = PendingUndo(msgRemoved, app.manager.deleteSession(s.id), s.id) } }
                                    ).padding(horizontal = 14.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(Modifier.size(40.dp).clip(CircleShape).background(Bm.sf2), contentAlignment = Alignment.Center) { BmIcon(Ic.clock, Bm.mu, 20.dp) }
                                    Column(Modifier.weight(1f)) {
                                        Text("${timeOf(s.startedAt)} – ${s.endedAt?.let { timeOf(it) } ?: "…"}", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                                        Text(durationOf(s.startedAt, s.endedAt) + " · " + faresText(s.fareCount), color = Bm.mu, fontSize = 13.sp)
                                    }
                                    Text("+${money(s.receivedCents)}", color = Bm.gn, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                                }
                            }
                        }
                    }
                }
            }
            if (undo != null) UndoBar(undo.message) { scope.launch { app.manager.undo(undo.undo); app.pendingUndo = null } }
        }
    }
}
