package io.github.ibexwaves.birrmeter.data

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** Local storage for sessions, payments and removed-payment ids. */
@Database(
    entities = [SessionEntity::class, TransactionEntity::class, TombstoneEntity::class],
    version = 3,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): SessionDao
}

/** Drops the table of unrecognised messages and keeps everything else. */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("DROP TABLE IF EXISTS unrecognized")
    }
}
