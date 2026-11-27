package com.mizan.budget.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

object TxType {
    const val EXPENSE = "EXPENSE"
    const val INCOME = "INCOME"
    const val TRANSFER = "TRANSFER"
}

object PocketGroup {
    const val POCKET_1 = "POCKET_1" // Payday Day 1: Rent & Savings Spaces
    const val POCKET_2 = "POCKET_2" // Bank Reserve: Bills, Pets, Personal
    const val POCKET_3 = "POCKET_3" // Weekly Card: Groceries, Dates, Solo Coffee/Takeout, Transport
    const val OTHER = "OTHER"       // Legacy / extra imported categories
}

@Entity(tableName = "accounts")
data class AccountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val iconKey: String = "bank",
    val colorHex: Long = 0xFF10B981,
    val initialBalance: Double = 0.0,
    val currency: String = "EGP",
    val sortOrder: Int = 0,
    val isSpace: Boolean = false,
    val targetAmount: Double = 0.0
)

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val iconKey: String = "category",
    val colorHex: Long = 0xFF6366F1,
    val monthlyBudget: Double = 0.0,
    val pocketGroup: String = PocketGroup.OTHER,
    val sortOrder: Int = 0,
    val isFlexiblePot: Boolean = false
)

@Entity(tableName = "transactions")
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val externalId: String? = null,
    val timestampMillis: Long,
    val title: String,
    val categoryId: Long?,
    val accountId: Long,
    val toAccountId: Long? = null,
    val amount: Double,
    val type: String = TxType.EXPENSE,
    val note: String = "",
    val currency: String = "EGP"
)

@Entity(tableName = "planned_payments")
data class PlannedPaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val amount: Double,
    val categoryId: Long?,
    val accountId: Long,
    val dayOfMonth: Int = 1,
    val type: String = TxType.EXPENSE,
    val lastPaidMonth: String = "", // Cycle key e.g. 2026-10-26_2026-11-25
    val isActive: Boolean = true
)

@Entity(tableName = "grocery_items")
data class GroceryItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val store: String,
    val weekNumber: Int = 0,    // 0 = Every Week Core, 1..4 = Specific Week Rotation
    val quantityLabel: String,
    val unitPrice: Double,
    val isChecked: Boolean = false,
    val sortOrder: Int = 0,
    val purchasedInCycleWeeks: String = "" // Comma-separated "cycleKey:weekNumber" tokens
) {
    fun isPurchasedIn(cycleKey: String, week: Int): Boolean {
        if (purchasedInCycleWeeks.isBlank()) return false
        val token = "$cycleKey:$week"
        return purchasedInCycleWeeks.split(',').any { it.trim() == token }
    }

    fun markPurchasedIn(cycleKey: String, week: Int): GroceryItemEntity {
        val token = "$cycleKey:$week"
        val tokens = purchasedInCycleWeeks.split(',').map { it.trim() }.filter { it.isNotEmpty() }.toMutableSet()
        tokens.add(token)
        // Keep only recent cycle tokens so the string stays compact forever
        val trimmed = if (tokens.size > 16) tokens.toList().takeLast(16) else tokens.toList()
        return copy(isChecked = false, purchasedInCycleWeeks = trimmed.joinToString(","))
    }

    fun restoreIn(cycleKey: String, week: Int): GroceryItemEntity {
        val token = "$cycleKey:$week"
        val remaining = purchasedInCycleWeeks.split(',').map { it.trim() }.filter { it.isNotEmpty() && it != token }
        return copy(isChecked = false, purchasedInCycleWeeks = remaining.joinToString(","))
    }
}

@Entity(tableName = "budget_config")
data class BudgetConfigEntity(
    @PrimaryKey val id: Int = 1,
    val monthlyIncome: Double = 17000.0,
    val rentAmount: Double = 6000.0,
    val savingsGoal: Double = 2000.0,
    val currency: String = "EGP",
    val weeklyTransferDays: String = "27, 4, 12, 20",
    val monthStartDay: Int = 27,
    val countryCode: String = "EG",
    val city: String = "",
    val currencySymbol: String = "EGP",
    val weeklyCardName: String = "Telda",
    val vaultsLabel: String = "Telda Spaces",
    val onboardingCompleted: Boolean = true,
    val dailyCalorieTarget: Int = 0,
    val dailyProteinTarget: Int = 0,
    val appliancesCsv: String = "Air Fryer,Microwave,Rice Cooker",
    val dietNotes: String = ""
)

@Entity(tableName = "recipes")
data class RecipeEntity(
    @PrimaryKey val id: String,
    val title: String,
    val category: String,
    val appliancesCsv: String,
    val prepMinutes: Int,
    val cookMinutes: Int,
    val tempLabel: String,
    val caloriesKcal: Int = 0,
    val proteinGrams: Int = 0,
    val estCost: Double = 0.0,
    val servings: Int = 1,
    val ingredientsJson: String = "[]",
    val stepsJson: String = "[]",
    val proTip: String = "",
    val sortOrder: Int = 0
)

@Entity(tableName = "meal_plan_days")
data class MealPlanDayEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val weekNumber: Int,
    val dayIndex: Int,
    val dayName: String,
    val breakfast: String,
    val breakfastRecipeId: String,
    val lunch: String,
    val lunchRecipeId: String,
    val dinner: String,
    val dinnerRecipeId: String,
    val appliances: String = "",
    val tip: String = ""
)

@Entity(tableName = "kitchen_week_notes")
data class KitchenWeekNoteEntity(
    @PrimaryKey val weekNumber: Int,
    val prepTitle: String,
    val prepSubtitle: String = "",
    val prepItemsJson: String = "[]",
    val grocerySplitJson: String = "[]"
)
