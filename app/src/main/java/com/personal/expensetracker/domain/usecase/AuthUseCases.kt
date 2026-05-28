package com.personal.expensetracker.domain.usecase

import com.personal.expensetracker.domain.model.User
import com.personal.expensetracker.domain.repository.AuthRepository
import kotlinx.coroutines.flow.Flow

class AuthUseCases(private val repository: AuthRepository) {
    fun loginWithEmail(email: String, password: String): Flow<Result<User>> =
        repository.loginWithEmail(email, password)

    fun signUpWithEmail(email: String, password: String, displayName: String?): Flow<Result<User>> =
        repository.signUpWithEmail(email, password, displayName)

    fun loginWithGoogle(idToken: String): Flow<Result<User>> =
        repository.loginWithGoogle(idToken)

    fun loginAsGuest(): Flow<Result<User>> =
        repository.loginAsGuest()

    fun logout(): Flow<Result<Unit>> =
        repository.logout()

    fun getCurrentUser(): Flow<User?> =
        repository.getCurrentUser()

    fun isBiometricEnabled(): Boolean = repository.isBiometricEnabled()
    fun setBiometricEnabled(enabled: Boolean) = repository.setBiometricEnabled(enabled)

    fun isPinEnabled(): Boolean = repository.isPinEnabled()
    fun setPinEnabled(enabled: Boolean) = repository.setPinEnabled(enabled)

    fun getPinHash(): String? = repository.getPinHash()
    fun setPinHash(hash: String?) = repository.setPinHash(hash)

    fun getCurrencySymbol(): String = repository.getCurrencySymbol()
    fun setCurrencySymbol(symbol: String) = repository.setCurrencySymbol(symbol)
    fun getCurrencySymbolFlow(): Flow<String> = repository.getCurrencySymbolFlow()
}
