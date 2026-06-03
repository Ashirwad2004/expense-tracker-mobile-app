package com.personal.expensetracker.domain.usecase

import com.personal.expensetracker.domain.model.Category
import com.personal.expensetracker.domain.model.Expense
import com.personal.expensetracker.domain.repository.ExpenseRepository
import kotlinx.coroutines.flow.Flow

class ExpenseUseCases(private val repository: ExpenseRepository) {
    fun getExpenses(userId: String): Flow<List<Expense>> =
        repository.getExpenses(userId)

    suspend fun getExpenseById(id: Int): Expense? =
        repository.getExpenseById(id)

    suspend fun addExpense(expense: Expense): Result<Long> {
        if (expense.amount <= 0) {
            return Result.failure(IllegalArgumentException("Amount must be greater than zero"))
        }
        if (expense.category.isBlank()) {
            return Result.failure(IllegalArgumentException("Category cannot be empty"))
        }
        return Result.success(repository.insertExpense(expense))
    }

    suspend fun updateExpense(expense: Expense): Result<Unit> {
        if (expense.amount <= 0) {
            return Result.failure(IllegalArgumentException("Amount must be greater than zero"))
        }
        repository.updateExpense(expense)
        return Result.success(Unit)
    }

    suspend fun deleteExpense(expense: Expense) =
        repository.deleteExpense(expense)

    fun getCategories(): Flow<List<Category>> =
        repository.getCategories()

    suspend fun addCategory(category: Category) =
        repository.insertCategory(category)

    suspend fun deleteCategory(category: Category) =
        repository.deleteCategory(category)

    suspend fun exportCSV(expenses: List<Expense>): String =
        repository.exportToCSV(expenses)

    suspend fun exportPDF(expenses: List<Expense>): ByteArray =
        repository.exportToPDF(expenses)

    fun getDeletedExpenses(userId: String): Flow<List<com.personal.expensetracker.domain.model.DeletedExpense>> =
        repository.getDeletedExpenses(userId)

    suspend fun deleteDeletedExpense(expense: com.personal.expensetracker.domain.model.DeletedExpense) =
        repository.deleteDeletedExpense(expense)

    suspend fun restoreDeletedExpense(expense: com.personal.expensetracker.domain.model.DeletedExpense) =
        repository.restoreDeletedExpense(expense)

    suspend fun emptyRecycleBin(userId: String) =
        repository.emptyRecycleBin(userId)
}
