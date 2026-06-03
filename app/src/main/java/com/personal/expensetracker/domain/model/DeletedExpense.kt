package com.personal.expensetracker.domain.model

data class DeletedExpense(
    val id: Int = 0,
    val amount: Double,
    val category: String,
    val date: Long,
    val paymentMethod: String,
    val notes: String,
    val userId: String,
    val deletedAt: Long = System.currentTimeMillis(),
    val remoteId: String? = null
)
