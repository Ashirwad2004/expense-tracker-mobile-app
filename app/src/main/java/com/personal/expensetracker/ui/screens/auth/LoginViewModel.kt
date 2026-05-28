package com.personal.expensetracker.ui.screens.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.personal.expensetracker.domain.model.User
import com.personal.expensetracker.domain.usecase.AuthUseCases
import com.personal.expensetracker.ui.components.UiState
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class LoginViewModel(private val authUseCases: AuthUseCases) : ViewModel() {

    private val _loginState = MutableStateFlow<UiState<User>?>(null)
    val loginState: StateFlow<UiState<User>?> = _loginState.asStateFlow()

    private val _navigationEvent = MutableSharedFlow<LoginNavigationEvent>()
    val navigationEvent: SharedFlow<LoginNavigationEvent> = _navigationEvent.asSharedFlow()

    fun login(email: String, password: String) {
        if (email.isBlank() || password.isBlank()) {
            _loginState.value = UiState.Error("Email and password cannot be empty")
            return
        }
        _loginState.value = UiState.Loading
        viewModelScope.launch {
            authUseCases.loginWithEmail(email, password).collect { result ->
                result.fold(
                    onSuccess = { user ->
                        _loginState.value = UiState.Success(user)
                        handleNavigationAfterLogin()
                    },
                    onFailure = { error ->
                        _loginState.value = UiState.Error(error.message ?: "Authentication failed")
                    }
                )
            }
        }
    }

    fun signUp(email: String, password: String, name: String) {
        if (email.isBlank() || password.isBlank() || name.isBlank()) {
            _loginState.value = UiState.Error("Please fill out all fields")
            return
        }
        _loginState.value = UiState.Loading
        viewModelScope.launch {
            authUseCases.signUpWithEmail(email, password, name).collect { result ->
                result.fold(
                    onSuccess = { user ->
                        _loginState.value = UiState.Success(user)
                        handleNavigationAfterLogin()
                    },
                    onFailure = { error ->
                        _loginState.value = UiState.Error(error.message ?: "Registration failed")
                    }
                )
            }
        }
    }

    fun loginAsGuest() {
        _loginState.value = UiState.Loading
        viewModelScope.launch {
            authUseCases.loginAsGuest().collect { result ->
                result.fold(
                    onSuccess = { user ->
                        _loginState.value = UiState.Success(user)
                        handleNavigationAfterLogin()
                    },
                    onFailure = { error ->
                        _loginState.value = UiState.Error(error.message ?: "Guest login failed")
                    }
                )
            }
        }
    }

    fun loginWithGoogle(idToken: String) {
        _loginState.value = UiState.Loading
        viewModelScope.launch {
            authUseCases.loginWithGoogle(idToken).collect { result ->
                result.fold(
                    onSuccess = { user ->
                        _loginState.value = UiState.Success(user)
                        handleNavigationAfterLogin()
                    },
                    onFailure = { error ->
                        _loginState.value = UiState.Error(error.message ?: "Google login failed")
                    }
                )
            }
        }
    }

    private suspend fun handleNavigationAfterLogin() {
        if (authUseCases.isPinEnabled()) {
            _navigationEvent.emit(LoginNavigationEvent.NavigateToPinLock)
        } else {
            _navigationEvent.emit(LoginNavigationEvent.NavigateToDashboard)
        }
    }
}

sealed class LoginNavigationEvent {
    object NavigateToPinLock : LoginNavigationEvent()
    object NavigateToDashboard : LoginNavigationEvent()
}
