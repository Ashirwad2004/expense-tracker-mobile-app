package com.personal.expensetracker.ui.screens.recyclebin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.personal.expensetracker.domain.model.DeletedExpense
import com.personal.expensetracker.domain.usecase.AuthUseCases
import com.personal.expensetracker.domain.usecase.ExpenseUseCases
import com.personal.expensetracker.ui.components.UiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

class RecycleBinViewModel(
    private val authUseCases: AuthUseCases,
    private val expenseUseCases: ExpenseUseCases
) : ViewModel() {

    private val _deletedExpensesState = MutableStateFlow<UiState<List<DeletedExpense>>>(UiState.Loading)
    val deletedExpensesState: StateFlow<UiState<List<DeletedExpense>>> = _deletedExpensesState.asStateFlow()

    private val _currencySymbol = MutableStateFlow("₹")
    val currencySymbol: StateFlow<String> = _currencySymbol.asStateFlow()

    private var currentUserId: String = ""

    init {
        loadDeletedExpenses()
    }

    private fun loadDeletedExpenses() {
        viewModelScope.launch {
            val user = authUseCases.getCurrentUser().firstOrNull()
            if (user != null) {
                currentUserId = user.uid
                _currencySymbol.value = authUseCases.getCurrencySymbol()
                
                expenseUseCases.getDeletedExpenses(user.uid).collect { list ->
                    _deletedExpensesState.value = UiState.Success(list)
                }
            } else {
                _deletedExpensesState.value = UiState.Error("User not logged in")
            }
        }
    }

    fun restoreExpense(expense: DeletedExpense) {
        viewModelScope.launch {
            expenseUseCases.restoreDeletedExpense(expense)
        }
    }

    fun deletePermanently(expense: DeletedExpense) {
        viewModelScope.launch {
            expenseUseCases.deleteDeletedExpense(expense)
        }
    }

    fun emptyBin() {
        viewModelScope.launch {
            if (currentUserId.isNotBlank()) {
                expenseUseCases.emptyRecycleBin(currentUserId)
            }
        }
    }
}
