package com.personal.expensetracker.data.database.entities

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.personal.expensetracker.domain.model.Budget

@Entity(tableName = "budgets")
data class BudgetEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val amount: Double,
    val month: String,
    val categoryName: String?,
    val userId: String
) {
    fun toDomain(): Budget = Budget(
        id = id,
        amount = amount,
        month = month,
        categoryName = categoryName,
        userId = userId
    )

    companion object {
        fun fromDomain(budget: Budget): BudgetEntity = BudgetEntity(
            id = budget.id,
            amount = budget.amount,
            month = budget.month,
            categoryName = budget.categoryName,
            userId = budget.userId
        )
    }
}
