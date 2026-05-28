package com.personal.expensetracker.ui.screens.expense

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.personal.expensetracker.domain.model.Category
import com.personal.expensetracker.domain.model.Expense
import com.personal.expensetracker.domain.usecase.AuthUseCases
import com.personal.expensetracker.domain.usecase.ExpenseUseCases
import com.personal.expensetracker.ui.components.UiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

class ExpenseViewModel(
    private val authUseCases: AuthUseCases,
    private val expenseUseCases: ExpenseUseCases
) : ViewModel() {

    private val _expensesListState = MutableStateFlow<UiState<List<Expense>>>(UiState.Loading)
    val expensesListState: StateFlow<UiState<List<Expense>>> = _expensesListState.asStateFlow()

    private val _categoriesState = MutableStateFlow<List<Category>>(emptyList())
    val categoriesState: StateFlow<List<Category>> = _categoriesState.asStateFlow()

    private val _currentExpenseState = MutableStateFlow<Expense?>(null)
    val currentExpenseState: StateFlow<Expense?> = _currentExpenseState.asStateFlow()

    private val _saveExpenseState = MutableStateFlow<UiState<Long>?>(null)
    val saveExpenseState: StateFlow<UiState<Long>?> = _saveExpenseState.asStateFlow()

    private val _currencySymbol = MutableStateFlow("₹")
    val currencySymbol: StateFlow<String> = _currencySymbol.asStateFlow()

    private var allExpenses: List<Expense> = emptyList()

    // Filters & Sorting state
    private val _searchQuery = MutableStateFlow("")
    val searchQuery = _searchQuery.asStateFlow()

    private val _selectedCategoryFilter = MutableStateFlow<String?>(null)
    val selectedCategoryFilter = _selectedCategoryFilter.asStateFlow()

    private val _sortBy = MutableStateFlow(SortOption.DATE_DESC)
    val sortBy = _sortBy.asStateFlow()

    init {
        loadExpenses()
        loadCategories()
        observeCurrency()
    }

    private fun observeCurrency() {
        viewModelScope.launch {
            authUseCases.getCurrencySymbolFlow().collect { symbol ->
                _currencySymbol.value = symbol
            }
        }
    }

    fun deleteCustomCategory(category: Category) {
        viewModelScope.launch {
            expenseUseCases.deleteCategory(category)
        }
    }

    private fun loadExpenses() {
        viewModelScope.launch {
            authUseCases.getCurrentUser().collect { user ->
                if (user != null) {
                    expenseUseCases.getExpenses(user.uid).collect { list ->
                        allExpenses = list
                        applyFiltersAndSorting()
                    }
                }
            }
        }
    }

    private fun loadCategories() {
        viewModelScope.launch {
            expenseUseCases.getCategories().collect { list ->
                if (list.isEmpty()) {
                    // Populate default categories
                    Category.defaultCategories.forEach {
                        expenseUseCases.addCategory(it)
                    }
                } else {
                    _categoriesState.value = list
                }
            }
        }
    }

    fun searchExpenses(query: String) {
        _searchQuery.value = query
        applyFiltersAndSorting()
    }

    fun filterByCategory(category: String?) {
        _selectedCategoryFilter.value = category
        applyFiltersAndSorting()
    }

    fun setSortOption(option: SortOption) {
        _sortBy.value = option
        applyFiltersAndSorting()
    }

    private fun applyFiltersAndSorting() {
        val query = _searchQuery.value
        val categoryFilter = _selectedCategoryFilter.value
        val sort = _sortBy.value

        var filtered = allExpenses

        if (query.isNotBlank()) {
            filtered = filtered.filter {
                it.notes.contains(query, ignoreCase = true) || it.category.contains(query, ignoreCase = true)
            }
        }

        if (categoryFilter != null) {
            filtered = filtered.filter { it.category.lowercase() == categoryFilter.lowercase() }
        }

        filtered = when (sort) {
            SortOption.DATE_DESC -> filtered.sortedByDescending { it.date }
            SortOption.DATE_ASC -> filtered.sortedBy { it.date }
            SortOption.AMOUNT_DESC -> filtered.sortedByDescending { it.amount }
            SortOption.AMOUNT_ASC -> filtered.sortedBy { it.amount }
        }

        _expensesListState.value = UiState.Success(filtered)
    }

    fun getExpenseById(id: Int) {
        viewModelScope.launch {
            val expense = expenseUseCases.getExpenseById(id)
            _currentExpenseState.value = expense
        }
    }

    fun resetSaveState() {
        _saveExpenseState.value = null
        _currentExpenseState.value = null
    }

    fun saveExpense(
        id: Int = 0,
        amount: Double,
        category: String,
        date: Long,
        paymentMethod: String,
        notes: String
    ) {
        _saveExpenseState.value = UiState.Loading
        viewModelScope.launch {
            val user = authUseCases.getCurrentUser().firstOrNull()
            if (user == null) {
                _saveExpenseState.value = UiState.Error("User session not found")
                return@launch
            }

            val expense = Expense(
                id = id,
                amount = amount,
                category = category,
                date = date,
                paymentMethod = paymentMethod,
                notes = notes,
                userId = user.uid,
                isSynced = false // WorkManager will sync later if online
            )

            val result = if (id == 0) {
                expenseUseCases.addExpense(expense)
            } else {
                expenseUseCases.updateExpense(expense).map { id.toLong() }
            }

            result.fold(
                onSuccess = { insertedId ->
                    _saveExpenseState.value = UiState.Success(insertedId)
                },
                onFailure = { error ->
                    _saveExpenseState.value = UiState.Error(error.message ?: "Failed to save transaction")
                }
            )
        }
    }

    fun deleteExpense(expense: Expense) {
        viewModelScope.launch {
            expenseUseCases.deleteExpense(expense)
        }
    }

    fun addCustomCategory(name: String, colorHex: String, iconName: String) {
        viewModelScope.launch {
            expenseUseCases.addCategory(Category(name, iconName, colorHex, false))
        }
    }
}

enum class SortOption(val title: String) {
    DATE_DESC("Date (Newest)"),
    DATE_ASC("Date (Oldest)"),
    AMOUNT_DESC("Amount (Highest)"),
    AMOUNT_ASC("Amount (Lowest)")
}
