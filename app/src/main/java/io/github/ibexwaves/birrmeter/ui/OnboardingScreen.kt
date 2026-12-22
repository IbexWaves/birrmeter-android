package io.github.ibexwaves.birrmeter.ui

import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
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
import java.util.Locale

/** First run: 0 = language, 1 = SMS access, 2 = keep running. */
@Composable
fun OnboardingScreen(
    step: Int, language: String, onLanguage: (String) -> Unit, onContinue: () -> Unit,
    onAllowSms: () -> Unit, onSkipSms: () -> Unit,
    showRestricted: Boolean, showBackground: Boolean,
    onOpenAppInfo: () -> Unit, onAllowBackground: () -> Unit, onFinish: () -> Unit
) {
    // The content scrolls (small screens, large text,
    // landscape); the buttons stay pinned at the bottom.
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            when (step) {
                0 -> {
                    val cur = language.ifEmpty { Locale.getDefault().language }
                    Spacer(Modifier.height(8.dp))
                    Logo(64.dp)
                    Column {
                        Text("Choose your language", fontSize = 28.sp, fontWeight = FontWeight.Bold)
                        Text("ቋንቋ ይምረጡ", fontSize = 28.sp, fontWeight = FontWeight.Medium, color = Bm.mu)
                        Text("Afaan filadhu", fontSize = 28.sp, fontWeight = FontWeight.Medium, color = Bm.mu)
                    }
                    LangOption("English", "English", cur == "en") { onLanguage("en") }
                    LangOption("አማርኛ", "Amharic", cur == "am") { onLanguage("am") }
                    LangOption("Afaan Oromoo", "Oromo", cur == "om") { onLanguage("om") }
                }
                1 -> {
                    StepBars(2)
                    IconTile(Ic.msg)
                    Text(stringResource(R.string.firstrun_sms_title), fontSize = 28.sp, fontWeight = FontWeight.Bold, lineHeight = 32.sp)
                    Text(stringResource(R.string.firstrun_sms_body), color = Bm.mu, fontSize = 16.sp, lineHeight = 24.sp)
                    BmCard { Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        AssureRow(Ic.lock, stringResource(R.string.firstrun_assure1_t), stringResource(R.string.firstrun_assure1_b))
                        AssureRow(Ic.shield, stringResource(R.string.firstrun_assure2_t), stringResource(R.string.firstrun_assure2_b))
                        AssureRow(Ic.code, stringResource(R.string.firstrun_assure3_t), stringResource(R.string.firstrun_assure3_b))
                    } }
                }
                else -> {
                    StepBars(3)
                    IconTile(Ic.shield)
                    Text(stringResource(R.string.firstrun_keep_running_title), fontSize = 28.sp, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.firstrun_keep_running_body), color = Bm.mu, fontSize = 16.sp, lineHeight = 24.sp)
                    if (showRestricted) BmCard {
                        Text(stringResource(R.string.common_restricted_title), fontWeight = FontWeight.Bold)
                        Text(stringResource(R.string.common_restricted_body), color = Bm.mu, fontSize = 13.sp, lineHeight = 19.sp, modifier = Modifier.padding(top = 4.dp, bottom = 12.dp))
                        SmallButton(stringResource(R.string.common_open_app_info), onOpenAppInfo)
                    }
                    if (showBackground) BmCard {
                        Text(stringResource(R.string.common_background_title), fontWeight = FontWeight.Bold)
                        Text(stringResource(R.string.common_background_body), color = Bm.mu, fontSize = 13.sp, lineHeight = 19.sp, modifier = Modifier.padding(top = 4.dp, bottom = 12.dp))
                        SmallButton(stringResource(R.string.common_allow), onAllowBackground)
                    }
                }
            }
        }
        when (step) {
            0 -> PrimaryButton(stringResource(R.string.firstrun_continue_label), onContinue)
            1 -> { PrimaryButton(stringResource(R.string.common_allow_sms_access), onAllowSms); GhostButton(stringResource(R.string.firstrun_not_now), onSkipSms) }
            else -> PrimaryButton(stringResource(R.string.firstrun_finish_setup), onFinish)
        }
    }
}

@Composable
private fun LangOption(name: String, sub: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(if (selected) Bm.gnt else Bm.sf)
            .border(if (selected) 2.dp else 1.dp, if (selected) Bm.gn else Bm.ln, shape).selectable(selected = selected, role = Role.RadioButton, onClick = onClick).padding(18.dp),
        horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(name, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text(sub, color = Bm.mu, fontSize = 13.sp)
        }
        Box(
            Modifier.size(24.dp).clip(CircleShape).background(if (selected) Bm.gn else Bm.sf).border(2.dp, if (selected) Bm.gn else Bm.mu, CircleShape),
            contentAlignment = Alignment.Center
        ) { if (selected) BmIcon(Ic.check, Bm.on, 14.dp) }
    }
}
