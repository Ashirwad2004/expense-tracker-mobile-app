package com.personal.expensetracker.ui.screens.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.personal.expensetracker.domain.model.Budget
import com.personal.expensetracker.domain.model.Expense
import com.personal.expensetracker.domain.usecase.AuthUseCases
import com.personal.expensetracker.domain.usecase.BudgetUseCases
import com.personal.expensetracker.domain.usecase.ExpenseUseCases
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class DashboardViewModel(
    private val authUseCases: AuthUseCases,
    private val expenseUseCases: ExpenseUseCases,
    private val budgetUseCases: BudgetUseCases
) : ViewModel() {

    private val _uiState = MutableStateFlow<DashboardUiState>(DashboardUiState.Loading)
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    private val _currencySymbol = MutableStateFlow("₹")
    val currencySymbol: StateFlow<String> = _currencySymbol.asStateFlow()

    init {
        loadDashboardData()
        observeCurrency()
    }

    private fun observeCurrency() {
        viewModelScope.launch {
            authUseCases.getCurrencySymbolFlow().collect { symbol ->
                _currencySymbol.value = symbol
            }
        }
    }

    private fun loadDashboardData() {
        viewModelScope.launch {
            authUseCases.getCurrentUser().collect { user ->
                if (user != null) {
                    val currentMonth = SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(Date())
                    
                    // Combine expenses flow and budget flow
                    combine(
                        expenseUseCases.getExpenses(user.uid),
                        budgetUseCases.getBudgetForMonth(user.uid, currentMonth)
                    ) { expenses, budget ->
                        calculateDashboardStats(expenses, budget, user.displayName ?: "User")
                    }.collect { stats ->
                        _uiState.value = stats
                    }
                } else {
                    _uiState.value = DashboardUiState.Error("User session not found")
                }
            }
        }
    }

    private fun calculateDashboardStats(
        expenses: List<Expense>,
        budget: Budget?,
        userName: String
    ): DashboardUiState {
        val totalBudget = budget?.amount ?: 1000.0 // Default budget is $1000 if not set
        
        val calendar = Calendar.getInstance()
        val currentMonthInt = calendar.get(Calendar.MONTH)
        val currentYear = calendar.get(Calendar.YEAR)

        // Calculate Monthly Expenses
        val monthlyExpensesList = expenses.filter { expense ->
            val expCal = Calendar.getInstance().apply { timeInMillis = expense.date }
            expCal.get(Calendar.MONTH) == currentMonthInt && expCal.get(Calendar.YEAR) == currentYear
        }
        val monthlyExpensesTotal = monthlyExpensesList.sumOf { it.amount }

        // Calculate Weekly Expenses (last 7 days)
        val sevenDaysAgo = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -7) }.timeInMillis
        val weeklyExpensesTotal = expenses.filter { it.date >= sevenDaysAgo }.sumOf { it.amount }

        // Remaining Balance
        val remainingBalance = totalBudget - monthlyExpensesTotal

        // Recent Transactions (limit 5)
        val recentTransactions = expenses.take(5)

        // Budget Progress
        val budgetProgress = if (totalBudget > 0) (monthlyExpensesTotal / totalBudget).toFloat() else 0f

        return DashboardUiState.Success(
            userName = userName,
            totalBudget = totalBudget,
            currentBalance = remainingBalance,
            monthlyExpenses = monthlyExpensesTotal,
            weeklySpending = weeklyExpensesTotal,
            recentTransactions = recentTransactions,
            budgetProgress = budgetProgress
        )
    }

    fun deleteExpense(expense: Expense) {
        viewModelScope.launch {
            expenseUseCases.deleteExpense(expense)
        }
    }
}

sealed class DashboardUiState {
    object Loading : DashboardUiState()
    data class Success(
        val userName: String,
        val totalBudget: Double,
        val currentBalance: Double,
        val monthlyExpenses: Double,
        val weeklySpending: Double,
        val recentTransactions: List<Expense>,
        val budgetProgress: Float
    ) : DashboardUiState()
    data class Error(val message: String) : DashboardUiState()
}
