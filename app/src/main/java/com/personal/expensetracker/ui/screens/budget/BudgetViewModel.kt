package com.personal.expensetracker.ui.screens.budget

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.personal.expensetracker.domain.model.Budget
import com.personal.expensetracker.domain.model.Category
import com.personal.expensetracker.domain.model.Expense
import com.personal.expensetracker.domain.usecase.AuthUseCases
import com.personal.expensetracker.domain.usecase.BudgetUseCases
import com.personal.expensetracker.domain.usecase.ExpenseUseCases
import com.personal.expensetracker.ui.components.UiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class BudgetViewModel(
    private val authUseCases: AuthUseCases,
    private val budgetUseCases: BudgetUseCases,
    private val expenseUseCases: ExpenseUseCases
) : ViewModel() {

    private val _budgetState = MutableStateFlow<UiState<BudgetUiData>>(UiState.Loading)
    val budgetState: StateFlow<UiState<BudgetUiData>> = _budgetState.asStateFlow()

    private val _saveState = MutableStateFlow<UiState<Long>?>(null)
    val saveState: StateFlow<UiState<Long>?> = _saveState.asStateFlow()

    private val _currencySymbol = MutableStateFlow("₹")
    val currencySymbol: StateFlow<String> = _currencySymbol.asStateFlow()

    private val _categoriesState = MutableStateFlow<List<Category>>(emptyList())
    val categoriesState: StateFlow<List<Category>> = _categoriesState.asStateFlow()

    init {
        loadBudgetData()
        observeCurrencyAndCategories()
    }

    private fun observeCurrencyAndCategories() {
        viewModelScope.launch {
            authUseCases.getCurrencySymbolFlow().collect { symbol ->
                _currencySymbol.value = symbol
            }
        }
        viewModelScope.launch {
            expenseUseCases.getCategories().collect { list ->
                _categoriesState.value = list
            }
        }
    }

    private fun loadBudgetData() {
        viewModelScope.launch {
            authUseCases.getCurrentUser().collect { user ->
                if (user != null) {
                    val currentMonth = SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(Date())
                    
                    combine(
                        budgetUseCases.getBudgets(user.uid),
                        expenseUseCases.getExpenses(user.uid)
                    ) { budgets, expenses ->
                        val currentMonthBudget = budgets.find { it.month == currentMonth && it.categoryName == null }
                        val categoryBudgets = budgets.filter { it.month == currentMonth && it.categoryName != null }

                        // Calculate spending
                        val calendar = Calendar.getInstance()
                        val currentMonthInt = calendar.get(Calendar.MONTH)
                        val currentYear = calendar.get(Calendar.YEAR)

                        val monthlyExpensesList = expenses.filter { expense ->
                            val expCal = Calendar.getInstance().apply { timeInMillis = expense.date }
                            expCal.get(Calendar.MONTH) == currentMonthInt && expCal.get(Calendar.YEAR) == currentYear
                        }

                        val totalMonthlySpent = monthlyExpensesList.sumOf { it.amount }

                        val categorySpending = monthlyExpensesList
                            .groupBy { it.category }
                            .mapValues { entry -> entry.value.sumOf { it.amount } }

                        val catBudgetProgressList = categoryBudgets.map { budget ->
                            val spent = categorySpending[budget.categoryName] ?: 0.0
                            CategoryBudgetProgress(
                                budget = budget,
                                spent = spent,
                                progress = if (budget.amount > 0) (spent / budget.amount).toFloat() else 0f
                            )
                        }

                        BudgetUiData(
                            currentMonthlyBudget = currentMonthBudget,
                            totalMonthlySpent = totalMonthlySpent,
                            categoryBudgets = catBudgetProgressList,
                            currentMonth = currentMonth
                        )
                    }.collect { data ->
                        _budgetState.value = UiState.Success(data)
                    }
                }
            }
        }
    }

    fun saveMonthlyBudget(amount: Double) {
        _saveState.value = UiState.Loading
        viewModelScope.launch {
            val user = authUseCases.getCurrentUser().firstOrNull() ?: return@launch
            val currentMonth = SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(Date())
            
            // Check if monthly budget already exists
            val existingState = _budgetState.value
            var existingBudget: Budget? = null
            if (existingState is UiState.Success) {
                existingBudget = existingState.data.currentMonthlyBudget
            }

            val budget = Budget(
                id = existingBudget?.id ?: 0,
                amount = amount,
                month = currentMonth,
                categoryName = null,
                userId = user.uid
            )

            budgetUseCases.setBudget(budget).fold(
                onSuccess = { _saveState.value = UiState.Success(it) },
                onFailure = { _saveState.value = UiState.Error(it.message ?: "Failed to save budget") }
            )
        }
    }

    fun saveCategoryBudget(category: String, amount: Double) {
        _saveState.value = UiState.Loading
        viewModelScope.launch {
            val user = authUseCases.getCurrentUser().firstOrNull() ?: return@launch
            val currentMonth = SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(Date())
            
            // Check if category budget already exists
            val existingState = _budgetState.value
            var existingBudget: Budget? = null
            if (existingState is UiState.Success) {
                existingBudget = existingState.data.categoryBudgets.find { it.budget.categoryName == category }?.budget
            }

            val budget = Budget(
                id = existingBudget?.id ?: 0,
                amount = amount,
                month = currentMonth,
                categoryName = category,
                userId = user.uid
            )

            budgetUseCases.setBudget(budget).fold(
                onSuccess = { _saveState.value = UiState.Success(it) },
                onFailure = { _saveState.value = UiState.Error(it.message ?: "Failed to save category budget") }
            )
        }
    }

    fun deleteBudget(budget: Budget) {
        viewModelScope.launch {
            budgetUseCases.deleteBudget(budget)
        }
    }

    fun resetSaveState() {
        _saveState.value = null
    }
}

data class BudgetUiData(
    val currentMonthlyBudget: Budget?,
    val totalMonthlySpent: Double,
    val categoryBudgets: List<CategoryBudgetProgress>,
    val currentMonth: String
)

data class CategoryBudgetProgress(
    val budget: Budget,
    val spent: Double,
    val progress: Float
)
