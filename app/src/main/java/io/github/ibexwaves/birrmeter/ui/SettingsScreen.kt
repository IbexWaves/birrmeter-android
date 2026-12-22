package io.github.ibexwaves.birrmeter.ui

import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.ibexwaves.birrmeter.R
import io.github.ibexwaves.birrmeter.alert.Chimes
import io.github.ibexwaves.birrmeter.settings.Prefs

/** Alert and display options, theme, language, the update check and the problem report. */
@Composable
fun SettingsScreen(prefs: Prefs, versionName: String, onLanguage: (String) -> Unit, onTheme: (String) -> Unit, onPreview: (String) -> Unit, onCheckUpdate: () -> Unit, onReport: () -> Unit, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        ScreenHeader(stringResource(R.string.settings_title), onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            BmCard(padding = 0.dp) {
                ToggleRow(stringResource(R.string.settings_sound), stringResource(R.string.settings_sound_sub), prefs.soundVibration, prefs::updateSound)
                Hairline()
                ToggleRow(stringResource(R.string.settings_awake), stringResource(R.string.settings_awake_sub), prefs.keepScreenOn, prefs::updateAwake)
                Hairline()
                ToggleRow(stringResource(R.string.settings_hide), stringResource(R.string.settings_hide_sub), prefs.hideBalance, prefs::updateHideBalance)
                Hairline()
                ToggleRow(stringResource(R.string.settings_mask), stringResource(R.string.settings_mask_sub), prefs.maskRef, prefs::updateMaskRef)
                Hairline()
                ToggleRow(stringResource(R.string.settings_auto), stringResource(R.string.settings_auto_sub), prefs.autoPassenger, prefs::updateAutoPassenger)
            }
            if (prefs.soundVibration) {
                BmCard(padding = 0.dp) {
                    Column(Modifier.padding(start = 16.dp, top = 14.dp, end = 16.dp, bottom = 8.dp)) {
                        Text(stringResource(R.string.settings_chime), fontWeight = FontWeight.Bold)
                        Text(stringResource(R.string.settings_chime_hint), color = Bm.mu, fontSize = 13.sp, lineHeight = 18.sp)
                    }
                    Column(Modifier.padding(start = 8.dp, end = 8.dp, bottom = 8.dp)) {
                        for (c in Chimes.all) {
                            ChimeRow(
                                stringResource(c.label), prefs.chime == c.id,
                                onSelect = { prefs.updateChime(c.id); onPreview(c.id) },
                                onPlay = { onPreview(c.id) }
                            )
                        }
                    }
                }
            }
            BmCard {
                Text(stringResource(R.string.settings_theme), fontWeight = FontWeight.Bold)
                Box(Modifier.padding(top = 10.dp)) {
                    Segmented(
                        listOf("auto" to stringResource(R.string.settings_theme_auto), "dark" to stringResource(R.string.settings_theme_dark), "light" to stringResource(R.string.settings_theme_light)),
                        prefs.theme, onTheme
                    )
                }
                Text(stringResource(R.string.settings_theme_hint), color = Bm.mu, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
            }
            BmCard {
                Text(stringResource(R.string.settings_language), fontWeight = FontWeight.Bold)
                Box(Modifier.padding(top = 10.dp)) {
                    Segmented(
                        listOf("" to stringResource(R.string.settings_lang_auto), "en" to "English", "am" to "አማርኛ", "om" to "Oromoo"),
                        prefs.language, onLanguage
                    )
                }
            }
            BmCard(padding = 0.dp) {
                LinkRow(stringResource(R.string.settings_update), stringResource(R.string.settings_update_sub), onCheckUpdate)
                Hairline()
                LinkRow(stringResource(R.string.settings_report), stringResource(R.string.settings_report_sub), onReport)
            }
            Text(stringResource(R.string.settings_about_text, versionName), color = Bm.mu, fontSize = 12.sp, lineHeight = 17.sp)
        }
    }
}

@Composable
private fun ToggleRow(title: String, sub: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
            Text(sub, color = Bm.mu, fontSize = 13.sp)
        }
        Switch(
            checked = checked, onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Bm.on, checkedTrackColor = Bm.gn, checkedBorderColor = Bm.gn,
                uncheckedThumbColor = Bm.mu, uncheckedTrackColor = Bm.sf2, uncheckedBorderColor = Bm.ln
            )
        )
    }
}

/**
 * One sound in the list. The radio mark and the name choose it and play it; the play button only
 * plays it. The chosen sound has a tinted background.
 */
@Composable
private fun ChimeRow(name: String, selected: Boolean, onSelect: () -> Unit, onPlay: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(if (selected) Bm.gnt else Color.Transparent),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            Modifier.weight(1f).selectable(selected = selected, role = Role.RadioButton, onClick = onSelect)
                .padding(start = 12.dp, top = 14.dp, bottom = 14.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            RadioMark(selected)
            Text(name, fontSize = 16.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
        }
        IconBtn(Ic.play, stringResource(R.string.settings_cd_play_sound, name), onPlay, if (selected) Bm.gn else Bm.mu)
    }
}

/** A circle that is ringed when off and has a dot when on. */
@Composable
private fun RadioMark(selected: Boolean) {
    Box(
        Modifier.size(22.dp).clip(CircleShape).border(2.dp, if (selected) Bm.gn else Bm.ln, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (selected) Box(Modifier.size(10.dp).clip(CircleShape).background(Bm.gn))
    }
}

@Composable
private fun LinkRow(title: String, sub: String, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp)) {
        Text(title, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
        Text(sub, color = Bm.mu, fontSize = 13.sp)
    }
}
