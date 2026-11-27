package com.mizan.budget.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        AccountEntity::class,
        CategoryEntity::class,
        TransactionEntity::class,
        PlannedPaymentEntity::class,
        GroceryItemEntity::class,
        BudgetConfigEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class MizanDatabase : RoomDatabase() {
    abstract fun dao(): MizanDao

    companion object {
        @Volatile
        private var INSTANCE: MizanDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE accounts ADD COLUMN isSpace INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE accounts ADD COLUMN targetAmount REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE budget_config ADD COLUMN monthStartDay INTEGER NOT NULL DEFAULT 26")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE grocery_items ADD COLUMN purchasedInCycleWeeks TEXT NOT NULL DEFAULT ''")
            }
        }

        fun getInstance(context: Context): MizanDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MizanDatabase::class.java,
                    "mizan_budget.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .fallbackToDestructiveMigration(dropAllTables = false)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
