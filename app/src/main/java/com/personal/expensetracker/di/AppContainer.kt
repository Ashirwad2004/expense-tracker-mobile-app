package com.personal.expensetracker.di

import android.content.Context
import com.personal.expensetracker.data.database.ExpenseDatabase
import com.personal.expensetracker.data.repository.AuthRepositoryImpl
import com.personal.expensetracker.data.repository.ExpenseRepositoryImpl
import com.personal.expensetracker.data.security.SecurityManager
import com.personal.expensetracker.domain.repository.AuthRepository
import com.personal.expensetracker.domain.repository.ExpenseRepository
import com.personal.expensetracker.domain.usecase.AuthUseCases
import com.personal.expensetracker.domain.usecase.BudgetUseCases
import com.personal.expensetracker.domain.usecase.ExpenseUseCases

class AppContainer(private val context: Context) {

    val securityManager: SecurityManager by lazy {
        SecurityManager(context)
    }

    val database: ExpenseDatabase by lazy {
        ExpenseDatabase.getDatabase(context)
    }

    val authRepository: AuthRepository by lazy {
        AuthRepositoryImpl(context, securityManager)
    }

    val expenseRepository: ExpenseRepository by lazy {
        ExpenseRepositoryImpl(
            context = context,
            expenseDao = database.expenseDao,
            budgetDao = database.budgetDao,
            categoryDao = database.categoryDao,
            deletedExpenseDao = database.deletedExpenseDao
        )
    }

    val authUseCases: AuthUseCases by lazy {
        AuthUseCases(authRepository)
    }

    val expenseUseCases: ExpenseUseCases by lazy {
        ExpenseUseCases(expenseRepository)
    }

    val budgetUseCases: BudgetUseCases by lazy {
        BudgetUseCases(expenseRepository)
    }
}