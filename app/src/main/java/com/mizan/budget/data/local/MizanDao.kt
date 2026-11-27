package com.mizan.budget.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface MizanDao {
    // Config
    @Query("SELECT * FROM budget_config WHERE id = 1")
    fun observeConfig(): Flow<BudgetConfigEntity?>

    @Query("SELECT * FROM budget_config WHERE id = 1")
    suspend fun getConfigOnce(): BudgetConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConfig(config: BudgetConfigEntity)

    // Accounts
    @Query("SELECT * FROM accounts ORDER BY sortOrder ASC, id ASC")
    fun observeAccounts(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM accounts ORDER BY sortOrder ASC, id ASC")
    suspend fun getAccountsOnce(): List<AccountEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAccount(account: AccountEntity): Long

    @Update
    suspend fun updateAccount(account: AccountEntity)

    @Delete
    suspend fun deleteAccount(account: AccountEntity)

    // Categories
    @Query("SELECT * FROM categories ORDER BY sortOrder ASC, id ASC")
    fun observeCategories(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY sortOrder ASC, id ASC")
    suspend fun getCategoriesOnce(): List<CategoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategory(category: CategoryEntity): Long

    @Update
    suspend fun updateCategory(category: CategoryEntity)

    @Delete
    suspend fun deleteCategory(category: CategoryEntity)

    // Transactions
    @Query("SELECT * FROM transactions ORDER BY timestampMillis DESC, id DESC")
    fun observeTransactions(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions ORDER BY timestampMillis DESC, id DESC")
    suspend fun getTransactionsOnce(): List<TransactionEntity>

    @Query("SELECT externalId FROM transactions WHERE externalId IS NOT NULL")
    suspend fun getAllExternalIds(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(tx: TransactionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransactions(txs: List<TransactionEntity>)

    @Update
    suspend fun updateTransaction(tx: TransactionEntity)

    @Delete
    suspend fun deleteTransaction(tx: TransactionEntity)

    @Query("DELETE FROM transactions")
    suspend fun clearTransactions()

    // Planned Payments
    @Query("SELECT * FROM planned_payments WHERE isActive = 1 ORDER BY dayOfMonth ASC, id ASC")
    fun observePlannedPayments(): Flow<List<PlannedPaymentEntity>>

    @Query("SELECT COUNT(*) FROM planned_payments")
    suspend fun getPlannedCount(): Int

    @Query("SELECT * FROM planned_payments ORDER BY dayOfMonth ASC, id ASC")
    suspend fun getPlannedPaymentsOnce(): List<PlannedPaymentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlannedPayment(item: PlannedPaymentEntity): Long

    @Update
    suspend fun updatePlannedPayment(item: PlannedPaymentEntity)

    @Delete
    suspend fun deletePlannedPayment(item: PlannedPaymentEntity)

    // Groceries
    @Query("SELECT * FROM grocery_items ORDER BY weekNumber ASC, sortOrder ASC, id ASC")
    fun observeGroceryItems(): Flow<List<GroceryItemEntity>>

    @Query("SELECT * FROM grocery_items ORDER BY weekNumber ASC, sortOrder ASC, id ASC")
    suspend fun getGroceryItemsOnce(): List<GroceryItemEntity>

    @Query("SELECT COUNT(*) FROM grocery_items")
    suspend fun getGroceryCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGroceryItem(item: GroceryItemEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGroceryItems(items: List<GroceryItemEntity>)

    @Update
    suspend fun updateGroceryItem(item: GroceryItemEntity)

    @Delete
    suspend fun deleteGroceryItem(item: GroceryItemEntity)

    @Query("UPDATE grocery_items SET isChecked = 0 WHERE weekNumber = 0 OR weekNumber = :week")
    suspend fun uncheckWeekGroceries(week: Int)

    @Query("DELETE FROM grocery_items")
    suspend fun clearGroceryItems()
}
