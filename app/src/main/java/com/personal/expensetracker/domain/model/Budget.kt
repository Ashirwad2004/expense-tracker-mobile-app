package com.personal.expensetracker.domain.model

data class Budget(
    val id: Int = 0,
    val amount: Double,
    val month: String, // "yyyy-MM"
    val categoryName: String? = null, // null for overall monthly budget
    val userId: String
)
