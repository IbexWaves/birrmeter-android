package io.github.ibexwaves.birrmeter

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.core.content.ContextCompat
import androidx.core.content.pm.PackageInfoCompat
import io.github.ibexwaves.birrmeter.data.TransactionEntity
import io.github.ibexwaves.birrmeter.ui.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale

/** The screens the activity switches between. */
sealed interface Screen {
    data object Home : Screen
    data class Passenger(val txId: String) : Screen
    data object Settings : Screen
    data object Setup : Screen
    data object History : Screen
    data class SessionDetail(val id: Long, val preselect: String? = null, val fromHome: Boolean = false) : Screen
}

/** The only activity. It owns the permission state, opens links and switches between screens. */
class MainActivity : ComponentActivity() {
    private val app get() = application as BirrMeterApp
    private val perms = arrayOf(Manifest.permission.RECEIVE_SMS, Manifest.permission.READ_SMS)
    private var granted by mutableStateOf(false)
    private var batteryExempt by mutableStateOf(true)
    private var demoNote by mutableStateOf("")
    private val isDebuggable get() = (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
    private val permLauncher = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { refreshGranted() }

    /** Applies the language chosen in Settings (empty = follow the phone). */
    override fun attachBaseContext(newBase: Context) {
        val lang = newBase.getSharedPreferences("birrmeter", Context.MODE_PRIVATE).getString("lang", "") ?: ""
        if (lang.isEmpty()) { super.attachBaseContext(newBase); return }
        val locale = Locale(lang)
        Locale.setDefault(locale)
        val cfg = Configuration(newBase.resources.configuration)
        cfg.setLocale(locale)
        super.attachBaseContext(newBase.createConfigurationContext(cfg))
    }

    private fun refreshGranted() {
        granted = perms.all { ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED }
    }

    private fun refreshBattery() {
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        batteryExempt = pm.isIgnoringBatteryOptimizations(packageName)
    }

    private fun openUrl(url: String) { runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } }

    /** Opens the website's update page in the browser; the app itself stays offline. */
    private fun checkForUpdates() {
        val info = packageManager.getPackageInfo(packageName, 0)
        openUrl("${AppLinks.SITE}/update.html?v=${Uri.encode(info.versionName ?: "")}&code=${PackageInfoCompat.getLongVersionCode(info)}")
    }

    /** Opens the GitHub issue form with version and phone details already filled in. */
    private fun reportProblem() {
        val info = packageManager.getPackageInfo(packageName, 0)
        val q = listOf(
            "template" to "bug_report.yml",
            "version" to "${info.versionName} (${PackageInfoCompat.getLongVersionCode(info)})",
            "android" to "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            "device" to "${Build.MANUFACTURER} ${Build.MODEL}"
        ).joinToString("&") { (k, v) -> "$k=${Uri.encode(v)}" }
        openUrl("${AppLinks.REPO}/issues/new?$q")
    }

    private fun isNight(): Boolean = Calendar.getInstance().get(Calendar.HOUR_OF_DAY).let { it < 6 || it >= 18 }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        refreshGranted()
        refreshBattery()
        setContent {
            val night by produceState(initialValue = isNight()) { while (true) { delay(60_000L); value = isNight() } }
            val dark = when (app.prefs.theme) { "dark" -> true; "light" -> false; else -> night }
            BirrMeterTheme(dark) { Root() }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshGranted()
        refreshBattery()
        // Stores messages that arrived while the app was closed.
        app.scope.launch { app.manager.catchUp() }
    }

    /** Debug builds only: replay the latest messages from 127 one by one, like live arrivals. */
    private fun runDemo() {
        app.scope.launch {
            demoNote = ""
            val msgs = app.manager.startReplay(25)
            if (msgs.isEmpty()) { demoNote = "No messages from 127 found on this phone, or a session is active."; return@launch }
            for (m in msgs) {
                delay(1500)
                val tx = app.manager.replayStep(m) ?: continue
                app.newPayments.tryEmit(tx)
                if (tx.direction == "CREDIT") app.alerts.paymentReceived()
            }
        }
    }

    /**
     * Debug builds only: save the latest messages from 127 as one finished session, so that
     * History has something to show.
     */
    private fun importHistory() {
        app.scope.launch {
            val n = app.manager.importAsHistory(25)
            demoNote = if (n == 0) "Nothing to import from 127." else "Imported $n payments into History."
        }
    }

    private fun openAppInfo() {
        startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
    }

    /**
     * Asks Android to let BirrMeter run in the background;
     * falls back to the general battery screen.
     */
    private fun requestBatteryExemption() {
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        if (pm.isIgnoringBatteryOptimizations(packageName)) return
        try {
            startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")))
        } catch (e: Exception) {
            runCatching { startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
        }
    }

    @Composable
    private fun Root() {
        var screen by remember { mutableStateOf<Screen>(Screen.Home) }
        var banner by remember { mutableStateOf<TransactionEntity?>(null) }
        val prefs = app.prefs

        BackHandler(enabled = screen != Screen.Home) {
            val cur = screen
            screen = if (cur is Screen.SessionDetail && !cur.fromHome) Screen.History else Screen.Home
        }
        LaunchedEffect(prefs.keepScreenOn) {
            if (prefs.keepScreenOn) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        LaunchedEffect(Unit) {
            app.newPayments.collect { tx ->
                if (tx.direction == "CREDIT") {
                    banner = tx
                    if (prefs.autoPassenger && screen == Screen.Home) screen = Screen.Passenger(tx.txId)
                }
            }
        }
        LaunchedEffect(banner) { if (banner != null) { delay(6000); banner = null } }
        // First run: moves to the next step once SMS access is granted.
        LaunchedEffect(granted, batteryExempt, prefs.onboardStep) {
            if (granted && prefs.onboardStep == 1) prefs.updateOnboardStep(2)
            // Skips the last step when there is nothing left to ask.
            if (granted && batteryExempt && prefs.onboardStep == 2) prefs.updateOnboardStep(3)
        }

        when (val s = screen) {
            Screen.Home -> if (prefs.onboardStep < 3) {
                OnboardingScreen(
                    step = prefs.onboardStep, language = prefs.language,
                    onLanguage = { code -> if (prefs.language != code) { prefs.updateLanguage(code); recreate() } },
                    onContinue = { prefs.updateOnboardStep(1) },
                    onAllowSms = { permLauncher.launch(perms) },
                    onSkipSms = { prefs.updateOnboardStep(3) },
                    showRestricted = !granted, showBackground = !batteryExempt,
                    onOpenAppInfo = { openAppInfo() },
                    onAllowBackground = { requestBatteryExemption() },
                    onFinish = { prefs.updateOnboardStep(3) }
                )
            } else HomeScreen(
                app = app, granted = granted, banner = banner, isDebuggable = isDebuggable, demoNote = demoNote,
                onSettings = { screen = Screen.Settings }, onHistory = { screen = Screen.History },
                onOpenSession = { id, tx -> screen = Screen.SessionDetail(id, tx, fromHome = true) }, onSetup = { screen = Screen.Setup },
                onOpenPassenger = { screen = Screen.Passenger(it) }, onDemo = { runDemo() }, onImportHistory = { importHistory() }
            )
            is Screen.Passenger -> PassengerScreen(app, s.txId) { screen = Screen.Home }
            Screen.Settings -> SettingsScreen(
                prefs, packageManager.getPackageInfo(packageName, 0).versionName ?: "",
                onLanguage = { prefs.updateLanguage(it); recreate() }, onTheme = { prefs.updateTheme(it) }, onPreview = { app.alerts.preview(it) },
                onCheckUpdate = { checkForUpdates() }, onReport = { reportProblem() }, onBack = { screen = Screen.Home }
            )
            Screen.History -> HistoryScreen(app, onOpen = { screen = Screen.SessionDetail(it) }, onBack = { screen = Screen.Home })
            is Screen.SessionDetail -> SessionDetailScreen(app, s.id, s.preselect, onBack = { screen = if (s.fromHome) Screen.Home else Screen.History })
            Screen.Setup -> SetupScreen(
                granted = granted, batteryOk = batteryExempt,
                onAllow = { permLauncher.launch(perms) },
                onOpenAppSettings = { openAppInfo() },
                onAllowBackground = { requestBatteryExemption() },
                onRecheck = { refreshGranted(); if (granted) screen = Screen.Home },
                onBack = { screen = Screen.Home }
            )
        }
    }
}
