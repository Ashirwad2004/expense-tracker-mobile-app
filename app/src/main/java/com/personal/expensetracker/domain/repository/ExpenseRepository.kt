package com.personal.expensetracker.domain.repository

import com.personal.expensetracker.domain.model.Budget
import com.personal.expensetracker.domain.model.Category
import com.personal.expensetracker.domain.model.Expense
import kotlinx.coroutines.flow.Flow

interface ExpenseRepository {
    fun getExpenses(userId: String): Flow<List<Expense>>
    suspend fun getExpenseById(id: Int): Expense?
    suspend fun insertExpense(expense: Expense): Long
    suspend fun updateExpense(expense: Expense)
    suspend fun deleteExpense(expense: Expense)
    suspend fun getUnsyncedExpenses(userId: String): List<Expense>
    suspend fun markExpensesSynced(ids: List<Int>)

    fun getDeletedExpenses(userId: String): Flow<List<com.personal.expensetracker.domain.model.DeletedExpense>>
    suspend fun deleteDeletedExpense(expense: com.personal.expensetracker.domain.model.DeletedExpense)
    suspend fun restoreDeletedExpense(expense: com.personal.expensetracker.domain.model.DeletedExpense)
    suspend fun emptyRecycleBin(userId: String)

    fun getBudgets(userId: String): Flow<List<Budget>>
    fun getBudgetForMonth(userId: String, month: String): Flow<Budget?>
    suspend fun insertBudget(budget: Budget): Long
    suspend fun updateBudget(budget: Budget)
    suspend fun deleteBudget(budget: Budget)

    fun getCategories(): Flow<List<Category>>
    suspend fun insertCategory(category: Category)
    suspend fun deleteCategory(category: Category)

    suspend fun exportToCSV(expenses: List<Expense>): String
    suspend fun exportToPDF(expenses: List<Expense>): ByteArray
}
