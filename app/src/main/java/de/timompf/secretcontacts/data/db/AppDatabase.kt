package de.timompf.secretcontacts.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [BookEntity::class, ContactEntity::class, PhoneEntity::class, NumberSimEntity::class], version = 3, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun books(): BookDao
    abstract fun contacts(): ContactDao

    companion object {
        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "contacts.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .build()

        /** Adds the per-contact visibility and the first-name sort key. Both are filled by a re-index at the next start. */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE contacts ADD COLUMN visibility TEXT")
                db.execSQL("ALTER TABLE contacts ADD COLUMN sortKeyGiven TEXT NOT NULL DEFAULT ''")
            }
        }

        /** Adds the favorites, filled by a re-index like above, and the SIM per number. */
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE contacts ADD COLUMN favorite INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `number_sims` (`contactId` INTEGER NOT NULL, `matchKey` TEXT NOT NULL, `sim` TEXT NOT NULL, " +
                        "PRIMARY KEY(`contactId`, `matchKey`), " +
                        "FOREIGN KEY(`contactId`) REFERENCES `contacts`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
                )
            }
        }
    }
}
