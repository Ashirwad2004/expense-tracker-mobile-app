package com.personal.expensetracker.data.database.entities

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.personal.expensetracker.domain.model.DeletedExpense

@Entity(tableName = "deleted_expenses")
data class DeletedExpenseEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val amount: Double,
    val category: String,
    val date: Long,
    val paymentMethod: String,
    val notes: String,
    val userId: String,
    val deletedAt: Long,
    val remoteId: String? = null
) {
    fun toDomain(): DeletedExpense = DeletedExpense(
        id = id,
        amount = amount,
        category = category,
        date = date,
        paymentMethod = paymentMethod,
        notes = notes,
        userId = userId,
        deletedAt = deletedAt,
        remoteId = remoteId
    )

    companion object {
        fun fromDomain(expense: DeletedExpense): DeletedExpenseEntity = DeletedExpenseEntity(
            id = expense.id,
            amount = expense.amount,
            category = expense.category,
            date = expense.date,
            paymentMethod = expense.paymentMethod,
            notes = expense.notes,
            userId = expense.userId,
            deletedAt = expense.deletedAt,
            remoteId = expense.remoteId
        )
    }
}
