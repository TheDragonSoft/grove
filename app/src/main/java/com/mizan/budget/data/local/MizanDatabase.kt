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
        BudgetConfigEntity::class,
        RecipeEntity::class,
        MealPlanDayEntity::class,
        KitchenWeekNoteEntity::class
    ],
    version = 4,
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

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE categories ADD COLUMN isFlexiblePot INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE categories SET isFlexiblePot = 1 WHERE lower(iconKey) = 'pets' OR lower(name) LIKE '%pet%'")

                db.execSQL("ALTER TABLE budget_config ADD COLUMN countryCode TEXT NOT NULL DEFAULT 'EG'")
                db.execSQL("ALTER TABLE budget_config ADD COLUMN city TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE budget_config ADD COLUMN currencySymbol TEXT NOT NULL DEFAULT 'EGP'")
                db.execSQL("ALTER TABLE budget_config ADD COLUMN weeklyCardName TEXT NOT NULL DEFAULT 'Telda'")
                db.execSQL("ALTER TABLE budget_config ADD COLUMN vaultsLabel TEXT NOT NULL DEFAULT 'Telda Spaces'")
                db.execSQL("ALTER TABLE budget_config ADD COLUMN onboardingCompleted INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE budget_config ADD COLUMN dailyCalorieTarget INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE budget_config ADD COLUMN dailyProteinTarget INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE budget_config ADD COLUMN appliancesCsv TEXT NOT NULL DEFAULT 'Air Fryer,Microwave,Rice Cooker'")
                db.execSQL("ALTER TABLE budget_config ADD COLUMN dietNotes TEXT NOT NULL DEFAULT ''")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS recipes (
                        id TEXT NOT NULL,
                        title TEXT NOT NULL,
                        category TEXT NOT NULL,
                        appliancesCsv TEXT NOT NULL,
                        prepMinutes INTEGER NOT NULL,
                        cookMinutes INTEGER NOT NULL,
                        tempLabel TEXT NOT NULL,
                        caloriesKcal INTEGER NOT NULL DEFAULT 0,
                        proteinGrams INTEGER NOT NULL DEFAULT 0,
                        estCost REAL NOT NULL DEFAULT 0.0,
                        servings INTEGER NOT NULL DEFAULT 1,
                        ingredientsJson TEXT NOT NULL DEFAULT '[]',
                        stepsJson TEXT NOT NULL DEFAULT '[]',
                        proTip TEXT NOT NULL DEFAULT '',
                        sortOrder INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(id)
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS meal_plan_days (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        weekNumber INTEGER NOT NULL,
                        dayIndex INTEGER NOT NULL,
                        dayName TEXT NOT NULL,
                        breakfast TEXT NOT NULL,
                        breakfastRecipeId TEXT NOT NULL,
                        lunch TEXT NOT NULL,
                        lunchRecipeId TEXT NOT NULL,
                        dinner TEXT NOT NULL,
                        dinnerRecipeId TEXT NOT NULL,
                        appliances TEXT NOT NULL DEFAULT '',
                        tip TEXT NOT NULL DEFAULT ''
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS kitchen_week_notes (
                        weekNumber INTEGER NOT NULL,
                        prepTitle TEXT NOT NULL,
                        prepSubtitle TEXT NOT NULL DEFAULT '',
                        prepItemsJson TEXT NOT NULL DEFAULT '[]',
                        grocerySplitJson TEXT NOT NULL DEFAULT '[]',
                        PRIMARY KEY(weekNumber)
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): MizanDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MizanDatabase::class.java,
                    "mizan_budget.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .fallbackToDestructiveMigration(dropAllTables = false)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
