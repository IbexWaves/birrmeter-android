package io.github.ibexwaves.birrmeter.settings

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Settings kept on the device. Compose observes them and SharedPreferences stores them. */
class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("birrmeter", Context.MODE_PRIVATE)

    /** Sound and vibration when a payment is received. */
    var soundVibration by mutableStateOf(sp.getBoolean("sound", true))
        private set
    /** Keeps the screen on while the app is open. */
    var keepScreenOn by mutableStateOf(sp.getBoolean("awake", true))
        private set
    /** Id of the payment sound; see [io.github.ibexwaves.birrmeter.alert.Chimes]. */
    var chime by mutableStateOf(sp.getString("chime", "marimba_bell") ?: "marimba_bell")
        private set

    /** Hides the wallet balance on the home screen. */
    var hideBalance by mutableStateOf(sp.getBoolean("hideBalance", true))
        private set
    /** Opens the passenger screen when a payment is received on the home screen. */
    var autoPassenger by mutableStateOf(sp.getBoolean("autoPassenger", false))
        private set

    /**
     * "auto" follows the time of day, because Android before 10 has no system dark mode. The other
     * values are "dark" and "light".
     */
    var theme by mutableStateOf(sp.getString("theme", "auto") ?: "auto")
        private set
    /** Time of the last answer to the "still driving?" prompt, in milliseconds. 0 means never. */
    var stillDrivingAnsweredAt by mutableStateOf(sp.getLong("stillDriving", 0L))
        private set
    /** First-run progress: 0 language, 1 SMS access, 2 keep running, 3 done. */
    var onboardStep by mutableStateOf(sp.getInt("onboardStep", 0))
        private set

    fun updateStillDrivingAnswered(v: Long) { stillDrivingAnsweredAt = v; sp.edit().putLong("stillDriving", v).apply() }
    fun updateTheme(v: String) { theme = v; sp.edit().putString("theme", v).apply() }
    fun updateOnboardStep(v: Int) { onboardStep = v; sp.edit().putInt("onboardStep", v).apply() }

    /** Language code chosen in Settings. Empty follows the phone. */
    var language by mutableStateOf(sp.getString("lang", "") ?: "")
        private set

    fun updateLanguage(v: String) { language = v; sp.edit().putString("lang", v).apply() }
    /** Hides the middle of reference numbers in lists. */
    var maskRef by mutableStateOf(sp.getBoolean("maskRef", true))
        private set

    fun updateMaskRef(v: Boolean) { maskRef = v; sp.edit().putBoolean("maskRef", v).apply() }
    fun updateChime(v: String) { chime = v; sp.edit().putString("chime", v).apply() }
    fun updateSound(v: Boolean) { soundVibration = v; sp.edit().putBoolean("sound", v).apply() }
    fun updateAwake(v: Boolean) { keepScreenOn = v; sp.edit().putBoolean("awake", v).apply() }
    fun updateHideBalance(v: Boolean) { hideBalance = v; sp.edit().putBoolean("hideBalance", v).apply() }
    fun updateAutoPassenger(v: Boolean) { autoPassenger = v; sp.edit().putBoolean("autoPassenger", v).apply() }
}
