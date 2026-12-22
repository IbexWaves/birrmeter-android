package io.github.ibexwaves.birrmeter.ui

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.ibexwaves.birrmeter.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

/** Formats cents as 1,500.00. */
fun money(cents: Long): String = String.format(Locale.US, "%,d.%02d", cents / 100, cents % 100)
private var formatContext: android.content.Context? = null

/** Gives [timeOf] access to the phone's 12 or 24-hour setting. Call once at start. */
fun initFormats(context: android.content.Context) { formatContext = context.applicationContext }

/** Formats a time with the best pattern the phone's locale has for [skeleton]. */
private fun localFormat(ms: Long, skeleton: String): String {
    val locale = Locale.getDefault()
    val pattern = android.text.format.DateFormat.getBestDateTimePattern(locale, skeleton)
    return SimpleDateFormat(pattern, locale).format(Date(ms))
}

/** Time of day in the phone's locale and its 12 or 24-hour setting, such as 4:16 PM or 16:16. */
fun timeOf(ms: Long): String {
    val use24 = formatContext?.let { android.text.format.DateFormat.is24HourFormat(it) } ?: false
    return localFormat(ms, if (use24) "Hm" else "hm")
}
/** Short date with the weekday, in the phone's locale: Mon, 23 Nov or Mon, Nov 23. */
fun dateOf(ms: Long): String = localFormat(ms, "EEEdMMM")
/** Length of a session such as 2h 05m. A session without an end counts up to now. */
fun durationOf(start: Long, end: Long?): String {
    val m = ((end ?: System.currentTimeMillis()) - start) / 60000
    return "${m / 60}h ${"%02d".format(m % 60)}m"
}
fun startOfToday(): Long = java.util.Calendar.getInstance().apply {
    set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0)
    set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0)
}.timeInMillis

@Composable fun faresText(n: Int): String = LocalContext.current.resources.getQuantityString(R.plurals.common_fares, n, n)
@Composable fun sessionsText(n: Int): String = LocalContext.current.resources.getQuantityString(R.plurals.common_sessions, n, n)

/** Shows the whole part large and the decimals small and muted. */
@Composable
fun Amount(cents: Long, sign: String, size: Int, modifier: Modifier = Modifier, signColor: Color = Bm.gn, color: Color = Bm.tx, decColor: Color = Bm.mu) {
    val s = money(cents)
    val i = s.lastIndexOf('.')
    Text(
        buildAnnotatedString {
            withStyle(SpanStyle(color = signColor)) { append(sign) }
            append(s.substring(0, i))
            withStyle(SpanStyle(fontSize = (size / 2).sp, color = decColor, fontWeight = FontWeight.Medium)) { append(s.substring(i)) }
        },
        modifier = modifier, color = color, fontSize = size.sp, fontWeight = FontWeight.Bold, letterSpacing = (-1).sp, maxLines = 1, softWrap = false
    )
}

@Composable
fun BmIcon(icon: ImageVector, tint: Color, size: Dp = 22.dp, desc: String? = null) {
    Icon(imageVector = icon, contentDescription = desc, tint = tint, modifier = Modifier.size(size))
}

@Composable
fun IconBtn(icon: ImageVector, desc: String, onClick: () -> Unit, tint: Color = Bm.mu, size: Dp = 48.dp) {
    Box(Modifier.size(size).clip(RoundedCornerShape(14.dp)).clickable(role = Role.Button, onClick = onClick), contentAlignment = Alignment.Center) {
        BmIcon(icon, tint, 24.dp, desc)
    }
}

/** Colour of the status dot: listening, idle, or a problem. */
enum class Status { ON, OFF, ERR }

/** Pill with a coloured dot, a status word and an optional time. */
@Composable
fun StatusPill(text: String, since: String?, status: Status) {
    val dot = when (status) { Status.ON -> Bm.gn; Status.OFF -> Bm.mu; Status.ERR -> Bm.er }
    val shape = RoundedCornerShape(999.dp)
    Row(
        Modifier.clip(shape).background(Bm.sf).border(1.dp, Bm.ln, shape).padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(dot))
        Text(text, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Bm.tx)
        if (since != null) Text(since, fontSize = 14.sp, color = Bm.mu)
    }
}

@Composable
fun BmCard(modifier: Modifier = Modifier, padding: Dp = 16.dp, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Column(modifier.fillMaxWidth().clip(shape).background(Bm.sf).border(1.dp, Bm.ln, shape).padding(padding), content = content)
}

@Composable
fun Hairline() { Box(Modifier.fillMaxWidth().height(1.dp).background(Bm.ln)) }

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(text, color = Bm.mu, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, modifier = modifier.padding(start = 4.dp))
}

@Composable
fun PrimaryButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    val shape = RoundedCornerShape(20.dp)
    Row(
        modifier.fillMaxWidth().heightIn(min = 64.dp).clip(shape).background(Bm.gn).clickable(role = Role.Button, onClick = onClick),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) BmIcon(icon, Bm.on, 22.dp)
        Text(label, color = Bm.on, fontSize = 18.sp, fontWeight = FontWeight.Bold)
    }
}

/** Button with two styles: filled for the main action, bordered for a secondary action. */
@Composable
fun BigButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, filled: Boolean = true) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier.heightIn(min = 52.dp).clip(shape).background(if (filled) Bm.gn else Bm.sf).border(1.dp, if (filled) Bm.gn else Bm.ln, shape).clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Text(label, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = if (filled) Bm.on else Bm.tx, maxLines = 2, textAlign = TextAlign.Center) }
}

@Composable
fun DangerButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(16.dp)
    Box(modifier.heightIn(min = 52.dp).clip(shape).border(1.dp, Bm.er, shape).clickable(role = Role.Button, onClick = onClick), contentAlignment = Alignment.Center) {
        Text(label, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Bm.er, maxLines = 2, textAlign = TextAlign.Center)
    }
}

/**
 * Press and hold to confirm, so a stray tap cannot trigger it. The fill shows progress and a
 * vibration marks completion.
 */
@Composable
fun HoldButton(label: String, onConfirm: () -> Unit, modifier: Modifier = Modifier, holdMillis: Long = 1000L) {
    var progress by remember { mutableFloatStateOf(0f) }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(20.dp)
    val fill = Bm.ert
    Box(
        modifier.heightIn(min = 60.dp).clip(shape).background(Bm.sf)
            // Drawn behind the content, so the fill never takes part in the layout.
            .drawBehind { drawRect(fill, size = Size(size.width * progress, size.height)) }
            .border(1.dp, Bm.ln, shape)
            .semantics(mergeDescendants = true) {
                role = Role.Button
                // A screen reader cannot hold the button, so its activate action confirms at once.
                onClick(label = label) { onConfirm(); true }
            }
            .pointerInput(Unit) {
                detectTapGestures(onPress = {
                    val job = scope.launch {
                        val t0 = System.currentTimeMillis()
                        while (true) {
                            progress = ((System.currentTimeMillis() - t0).toFloat() / holdMillis).coerceAtMost(1f)
                            if (progress >= 1f) { haptic.performHapticFeedback(HapticFeedbackType.LongPress); onConfirm(); break }
                            delay(16)
                        }
                    }
                    tryAwaitRelease()
                    job.cancel()
                    progress = 0f
                })
            },
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BmIcon(Ic.stop, Bm.tx, 20.dp)
            Text(label, color = Bm.tx, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 2, textAlign = TextAlign.Center)
        }
    }
}

/** Square icon toggle. The description for screen readers follows the state. */
@Composable
fun ToggleIcon(on: Boolean, iconOn: ImageVector, iconOff: ImageVector, descOn: String, descOff: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Box(
        Modifier.size(60.dp).clip(shape).background(if (on) Bm.gnt else Bm.sf2).clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = if (on) descOn else descOff },
        contentAlignment = Alignment.Center
    ) { BmIcon(if (on) iconOn else iconOff, if (on) Bm.gn else Bm.mu, 26.dp) }
}

/** Row of exclusive options. Each option is a pair of code and label. */
@Composable
fun Segmented(options: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Row(Modifier.fillMaxWidth().clip(shape).background(Bm.sf2).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        options.forEach { (code, label) ->
            val on = code == selected
            Box(
                Modifier.weight(1f).clip(RoundedCornerShape(11.dp)).background(if (on) Bm.sf else Bm.sf2).selectable(selected = on, role = Role.RadioButton, onClick = { onSelect(code) }).padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) { Text(label, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = if (on) Bm.tx else Bm.mu, maxLines = 2, textAlign = TextAlign.Center) }
        }
    }
}

@Composable
fun UndoBar(message: String, onUndo: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Bm.sf2).padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically
    ) {
        Text(message, fontWeight = FontWeight.SemiBold)
        Text(stringResource(R.string.common_undo), color = Bm.gn, fontWeight = FontWeight.Bold, modifier = Modifier.clickable(role = Role.Button, onClick = onUndo).padding(8.dp))
    }
}

/** Dimmed backdrop plus a sheet pinned to the bottom. Tapping the backdrop dismisses it. */
@Composable
fun BottomSheet(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val top = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().background(Color(0x99000000)).pointerInput(Unit) { detectTapGestures { onDismiss() } })
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().clip(top).background(Bm.sf).border(1.dp, Bm.ln, top)
                .safeDrawingPadding().padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp), content = content
        )
    }
}

/** The app icon, drawn in code for empty states and onboarding. */
@Composable
fun Logo(size: Dp) {
    androidx.compose.foundation.Canvas(Modifier.size(size)) {
        val s = this.size.minDimension
        drawRoundRect(Color(0xFF12402A), cornerRadius = CornerRadius(s * 0.24f))
        val r = s * 0.24f
        val c = Offset(s / 2, s * 0.556f)
        drawArc(Color(0xFF3DDC84), 150f, 240f, false, topLeft = Offset(c.x - r, c.y - r), size = Size(2 * r, 2 * r), style = Stroke(width = s * 0.065f, cap = StrokeCap.Round))
        val a = Math.toRadians(300.0)
        drawLine(Color(0xFFF2F7F3), c, Offset(c.x + r * 0.8f * cos(a).toFloat(), c.y + r * 0.8f * sin(a).toFloat()), strokeWidth = s * 0.065f, cap = StrokeCap.Round)
        drawCircle(Color(0xFFF2F7F3), s * 0.037f, c)
    }
}

@Composable fun pluralText(id: Int, n: Int): String = LocalContext.current.resources.getQuantityString(id, n, n)

/** Opens [url] in the default browser. Does nothing when no browser is installed. */
fun openInBrowser(context: android.content.Context, url: String) {
    runCatching {
        context.startActivity(
            android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))
                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}

/** Opens the share sheet with [text]. [title] is the heading of the sheet. */
fun shareText(context: android.content.Context, text: String, title: String) {
    val send = android.content.Intent(android.content.Intent.ACTION_SEND)
        .setType("text/plain")
        .putExtra(android.content.Intent.EXTRA_TEXT, text)
    runCatching {
        context.startActivity(
            android.content.Intent.createChooser(send, title).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}

/** DAB1C2D3E4 -> DAB••••3E4: keeps the first and last three characters. */
fun maskRef(id: String, hide: Boolean): String =
    if (!hide || id.length <= 6) id else id.take(3) + "•".repeat(id.length - 6) + id.takeLast(3)
