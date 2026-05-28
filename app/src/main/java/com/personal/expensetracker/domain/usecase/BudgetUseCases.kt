package com.personal.expensetracker.domain.usecase

import com.personal.expensetracker.domain.model.Budget
import com.personal.expensetracker.domain.repository.ExpenseRepository
import kotlinx.coroutines.flow.Flow

class BudgetUseCases(private val repository: ExpenseRepository) {
    fun getBudgets(userId: String): Flow<List<Budget>> =
        repository.getBudgets(userId)

    fun getBudgetForMonth(userId: String, month: String): Flow<Budget?> =
        repository.getBudgetForMonth(userId, month)

    suspend fun setBudget(budget: Budget): Result<Long> {
        if (budget.amount < 0) {
            return Result.failure(IllegalArgumentException("Budget amount cannot be negative"))
        }
        return if (budget.id == 0) {
            Result.success(repository.insertBudget(budget))
        } else {
            repository.updateBudget(budget)
            Result.success(budget.id.toLong())
        }
    }

    suspend fun deleteBudget(budget: Budget) =
        repository.deleteBudget(budget)
}
