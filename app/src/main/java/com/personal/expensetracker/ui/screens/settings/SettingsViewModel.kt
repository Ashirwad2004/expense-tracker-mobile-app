package com.personal.expensetracker.ui.screens.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.personal.expensetracker.data.sync.SyncWorker
import com.personal.expensetracker.domain.model.Category
import com.personal.expensetracker.domain.model.User
import com.personal.expensetracker.domain.usecase.AuthUseCases
import com.personal.expensetracker.domain.usecase.ExpenseUseCases
import com.personal.expensetracker.ui.components.UiState
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val authUseCases: AuthUseCases,
    private val expenseUseCases: ExpenseUseCases,
    private val context: Context
) : ViewModel() {

    private val _currentUserState = MutableStateFlow<User?>(null)
    val currentUserState: StateFlow<User?> = _currentUserState.asStateFlow()

    private val _biometricState = MutableStateFlow(false)
    val biometricState: StateFlow<Boolean> = _biometricState.asStateFlow()

    private val _pinState = MutableStateFlow(false)
    val pinState: StateFlow<Boolean> = _pinState.asStateFlow()

    private val _logoutEvent = MutableSharedFlow<Boolean>()
    val logoutEvent: SharedFlow<Boolean> = _logoutEvent.asSharedFlow()

    private val _syncState = MutableStateFlow<UiState<String>?>(null)
    val syncState: StateFlow<UiState<String>?> = _syncState.asStateFlow()

    private val _currencySymbol = MutableStateFlow("₹")
    val currencySymbol: StateFlow<String> = _currencySymbol.asStateFlow()

    private val _categoriesState = MutableStateFlow<List<Category>>(emptyList())
    val categoriesState: StateFlow<List<Category>> = _categoriesState.asStateFlow()

    init {
        loadSettings()
    }

    private fun loadSettings() {
        viewModelScope.launch {
            authUseCases.getCurrentUser().collect { user ->
                _currentUserState.value = user
            }
        }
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
        _biometricState.value = authUseCases.isBiometricEnabled()
        _pinState.value = authUseCases.isPinEnabled()
    }

    fun changeCurrencySymbol(symbol: String) {
        authUseCases.setCurrencySymbol(symbol)
        _currencySymbol.value = symbol
    }

    fun addCustomCategory(name: String, colorHex: String, iconName: String) {
        viewModelScope.launch {
            expenseUseCases.addCategory(Category(name, iconName, colorHex, false))
        }
    }

    fun deleteCustomCategory(category: Category) {
        viewModelScope.launch {
            expenseUseCases.deleteCategory(category)
        }
    }

    fun toggleBiometric(enabled: Boolean) {
        authUseCases.setBiometricEnabled(enabled)
        _biometricState.value = enabled
    }

    fun togglePin(enabled: Boolean) {
        if (!enabled) {
            authUseCases.setPinEnabled(false)
            authUseCases.setPinHash(null)
            _pinState.value = false
        } else {
            // Setup PIN logic is handled in the UI navigation flow
        }
    }

    fun triggerManualSync() {
        _syncState.value = UiState.Loading
        viewModelScope.launch {
            try {
                val syncRequest = OneTimeWorkRequestBuilder<SyncWorker>().build()
                WorkManager.getInstance(context).enqueue(syncRequest)
                _syncState.value = UiState.Success("Sync request queued successfully")
            } catch (e: Exception) {
                _syncState.value = UiState.Error(e.message ?: "Failed to trigger sync")
            }
        }
    }

    fun logout() {
        viewModelScope.launch {
            authUseCases.logout().collect { result ->
                result.fold(
                    onSuccess = {
                        _logoutEvent.emit(true)
                    },
                    onFailure = {
                        // ignore error
                    }
                )
            }
        }
    }

    fun resetSyncState() {
        _syncState.value = null
    }

    fun refreshSettings() {
        _pinState.value = authUseCases.isPinEnabled()
    }
}
