package io.github.ibexwaves.birrmeter

import android.app.Application
import androidx.room.Room
import io.github.ibexwaves.birrmeter.alert.Alerts
import io.github.ibexwaves.birrmeter.data.MIGRATION_2_3
import io.github.ibexwaves.birrmeter.ui.initFormats
import io.github.ibexwaves.birrmeter.data.AppDatabase
import io.github.ibexwaves.birrmeter.data.TransactionEntity
import io.github.ibexwaves.birrmeter.settings.Prefs
import io.github.ibexwaves.birrmeter.session.PendingUndo
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.flow.MutableSharedFlow
import io.github.ibexwaves.birrmeter.parser.TelebirrSmsParser
import io.github.ibexwaves.birrmeter.parser.TemplatePack
import io.github.ibexwaves.birrmeter.session.SessionManager
import io.github.ibexwaves.birrmeter.sms.ContentResolverInbox
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Application object: builds the database, the SMS parser, the session manager and the settings.
 */
class BirrMeterApp : Application() {
    /** For work that must not stop when a screen closes, such as storing an incoming payment. */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    lateinit var db: AppDatabase
    lateinit var manager: SessionManager
    lateinit var alerts: Alerts
    lateinit var prefs: Prefs

    /** The adjustment that can still be undone. The undo bar shows it. */
    var pendingUndo by mutableStateOf<PendingUndo?>(null)

    /**
     * New payments from live SMS or the demo replay, not from
     * catch-up. The UI shows a banner for each.
     */
    val newPayments = MutableSharedFlow<TransactionEntity>(extraBufferCapacity = 16)

    override fun onCreate() {
        super.onCreate()
        initFormats(this)
        db = Room.databaseBuilder(this, AppDatabase::class.java, "birrmeter.db")
            .addMigrations(MIGRATION_2_3)
            // TODO: remove the fallback before the first release, once every schema change has a
            // Migration. Until then, a version without a migration erases the stored data.
            .fallbackToDestructiveMigration()
            .build()
        val json = assets.open("templates/telebirr.json").bufferedReader().use { it.readText() }
        val pack = TemplatePack.fromJson(json)
        manager = SessionManager(db.dao(), TelebirrSmsParser(pack), ContentResolverInbox(this, pack.allowedSenders))
        prefs = Prefs(this)
        alerts = Alerts(this, prefs)
        // Completes a delete that was still waiting for its undo bar when the app closed.
        scope.launch { manager.purgeAllDeleted() }
    }
}
