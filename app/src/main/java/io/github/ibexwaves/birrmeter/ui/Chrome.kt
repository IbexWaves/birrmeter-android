package io.github.ibexwaves.birrmeter.ui

import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.ibexwaves.birrmeter.R

/** Back button and screen title, with a share button at the end when [onShare] is set. */
@Composable
fun ScreenHeader(title: String, onBack: () -> Unit, onShare: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically) {
        IconBtn(Ic.chevron, stringResource(R.string.common_back), onBack, Bm.tx)
        Text(title, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        if (onShare != null) IconBtn(Ic.share, stringResource(R.string.common_cd_share), onShare)
    }
}

/** Three progress bars; the first [filled] are lit. */
@Composable
fun StepBars(filled: Int) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (i in 1..3) Box(Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(2.dp)).background(if (i <= filled) Bm.gn else Bm.ln))
    }
}

@Composable
fun IconTile(icon: ImageVector) {
    Box(Modifier.size(72.dp).clip(RoundedCornerShape(24.dp)).background(Bm.gnt), contentAlignment = Alignment.Center) { BmIcon(icon, Bm.gn, 34.dp) }
}

/** An icon next to a bold title followed by a sentence. */
@Composable
fun AssureRow(icon: ImageVector, title: String, body: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
        Box(Modifier.size(28.dp).clip(CircleShape).background(Bm.gnt), contentAlignment = Alignment.Center) { BmIcon(icon, Bm.gn, 16.dp) }
        Text(
            buildAnnotatedString { withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(title) }; append(" "); append(body) },
            fontSize = 15.sp, lineHeight = 21.sp
        )
    }
}

@Composable
fun SmallButton(label: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Box(Modifier.clip(shape).background(Bm.sf2).border(1.dp, Bm.ln, shape).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text(label, fontWeight = FontWeight.Bold, fontSize = 14.sp)
    }
}

/** Full-width text-only button for a skip or secondary action. */
@Composable
fun GhostButton(label: String, onClick: () -> Unit) {
    Box(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onClick), contentAlignment = Alignment.Center) {
        Text(label, color = Bm.mu, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
    }
}
