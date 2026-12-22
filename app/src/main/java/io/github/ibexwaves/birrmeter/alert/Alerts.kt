package io.github.ibexwaves.birrmeter.alert

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import io.github.ibexwaves.birrmeter.R
import io.github.ibexwaves.birrmeter.settings.Prefs

/** A payment sound chosen in Settings. [sound] is its raw resource and [label] its name. */
class Chime(val id: String, val sound: Int, val label: Int)

/** The available payment sounds. */
object Chimes {
    /** Id of the sound used until another is chosen. */
    const val DEFAULT = "marimba_bell"

    val all = listOf(
        Chime("marimba_bell", R.raw.chime_marimba_bell, R.string.sound_marimba_bell),
        Chime("bells", R.raw.chime_bells, R.string.sound_bells),
        Chime("marimba", R.raw.chime_marimba, R.string.sound_marimba),
        Chime("marimba_high", R.raw.chime_marimba_high, R.string.sound_marimba_high),
        Chime("shimmer", R.raw.chime_shimmer, R.string.sound_shimmer),
        Chime("kalimba", R.raw.chime_kalimba, R.string.sound_kalimba),
    )

    /** The sound with this id, or the default when the id is unknown. */
    fun byId(id: String): Chime = all.firstOrNull { it.id == id } ?: all.first()
}

/** Plays the chosen sound and vibrates when a payment is received, if enabled in Settings. */
class Alerts(private val context: Context, private val prefs: Prefs) {
    fun paymentReceived() {
        if (!prefs.soundVibration) return
        play(prefs.chime)
        vibrate()
    }

    /** Plays a sound for the list in Settings. It does not vibrate. */
    fun preview(id: String) = play(id)

    /** Plays the sound, or the default notification sound when it cannot be played. */
    private fun play(id: String) {
        if (playChime(id)) return
        runCatching {
            RingtoneManager.getRingtone(context, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION))?.play()
        }
    }

    private fun vibrate() {
        runCatching {
            // The service constant is deprecated from API 31 in favour of VibratorManager,
            // which needs API 31 or later.
            @Suppress("DEPRECATION")
            val v = context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            // Two pulses; the values are pause and pulse lengths in milliseconds.
            val pattern = longArrayOf(0, 200, 100, 200)
            if (Build.VERSION.SDK_INT >= 26) v.vibrate(VibrationEffect.createWaveform(pattern, -1))
            // The pattern overload is deprecated from API 26 and is the only one on API 24 and 25.
            else @Suppress("DEPRECATION") v.vibrate(pattern, -1)
        }
    }

    /** Plays the sound at the notification volume. Returns false when it cannot be played. */
    private fun playChime(id: String): Boolean = runCatching {
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val player = MediaPlayer.create(context, Chimes.byId(id).sound, attributes, AudioManager.AUDIO_SESSION_ID_GENERATE)
            ?: return@runCatching false
        player.setOnCompletionListener { it.release() }
        player.start()
        true
    }.getOrDefault(false)
}
