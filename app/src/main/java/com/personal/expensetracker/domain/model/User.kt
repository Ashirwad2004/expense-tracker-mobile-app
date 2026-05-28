package com.personal.expensetracker.domain.model

data class User(
    val uid: String,
    val email: String?,
    val displayName: String?,
    val isGuest: Boolean
)
