package io.github.ibexwaves.birrmeter.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.ibexwaves.birrmeter.R

/** Opened from the "Not listening" banner. Lists what is missing and how to fix it. */
@Composable
fun SetupScreen(granted: Boolean, batteryOk: Boolean, onAllow: () -> Unit, onOpenAppSettings: () -> Unit, onAllowBackground: () -> Unit, onRecheck: () -> Unit, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        ScreenHeader(stringResource(R.string.setup_listening_check), onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            if (!granted) {
                val shape = RoundedCornerShape(18.dp)
                Column(Modifier.fillMaxWidth().clip(shape).background(Bm.ert).border(1.dp, Bm.er, shape).padding(16.dp)) {
                    Text(stringResource(R.string.common_not_listening_status), color = Bm.er, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text(stringResource(R.string.setup_two_steps), color = Bm.er, fontSize = 13.sp)
                }
            }
            Step(1, stringResource(R.string.setup_step1_title), stringResource(R.string.setup_step1_desc), granted, if (granted) null else stringResource(R.string.common_allow_sms_access) to onAllow)
            Step(2, stringResource(R.string.common_restricted_title), stringResource(R.string.common_restricted_body), if (granted) true else null, if (granted) null else stringResource(R.string.common_open_app_info) to onOpenAppSettings)
            Step(3, stringResource(R.string.common_background_title), stringResource(R.string.common_background_body), if (batteryOk) true else false, if (batteryOk) null else stringResource(R.string.common_allow) to onAllowBackground)
        }
        PrimaryButton(stringResource(R.string.setup_check_again), onRecheck)
    }
}

@Composable
private fun Step(n: Int, title: String, desc: String, ok: Boolean?, action: Pair<String, () -> Unit>?) {
    BmCard {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.setup_step_n, n, title), fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            if (ok == true) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                BmIcon(Ic.check, Bm.gn, 14.dp)
                Text(stringResource(R.string.setup_allowed), color = Bm.gn, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
            if (ok == false) Text(stringResource(R.string.setup_needs_action), color = Bm.am, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
        Text(desc, color = Bm.mu, fontSize = 13.sp, lineHeight = 19.sp, modifier = Modifier.padding(top = 6.dp))
        if (action != null) Box(Modifier.padding(top = 12.dp)) { SmallButton(action.first, action.second) }
    }
}
