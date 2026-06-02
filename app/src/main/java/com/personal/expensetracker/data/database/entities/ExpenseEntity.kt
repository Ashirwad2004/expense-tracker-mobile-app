package com.personal.expensetracker.data.database.entities

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.personal.expensetracker.domain.model.Expense

@Entity(tableName = "expenses")
data class ExpenseEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val amount: Double,
    val category: String,
    val date: Long,
    val paymentMethod: String,
    val notes: String,
    val userId: String,
    val isSynced: Boolean = false,
    val remoteId: String? = null
) {
    fun toDomain(): Expense = Expense(
        id = id,
        amount = amount,
        category = category,
        date = date,
        paymentMethod = paymentMethod,
        notes = notes,
        userId = userId,
        isSynced = isSynced,
        remoteId = remoteId
    )

    companion object {
        fun fromDomain(expense: Expense): ExpenseEntity = ExpenseEntity(
            id = expense.id,
            amount = expense.amount,
            category = expense.category,
            date = expense.date,
            paymentMethod = expense.paymentMethod,
            notes = expense.notes,
            userId = expense.userId,
            isSynced = expense.isSynced,
            remoteId = expense.remoteId
        )
    }
}
