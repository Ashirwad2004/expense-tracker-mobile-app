package com.personal.expensetracker.domain.model

data class Expense(
    val id: Int = 0,
    val amount: Double,
    val category: String,
    val date: Long,
    val paymentMethod: String,
    val notes: String,
    val userId: String,
    val isSynced: Boolean = false,
    val remoteId: String? = null
)
