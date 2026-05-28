package com.personal.expensetracker.domain.repository

import com.personal.expensetracker.domain.model.User
import kotlinx.coroutines.flow.Flow

interface AuthRepository {
    fun loginWithEmail(email: String, password: String): Flow<Result<User>>
    fun signUpWithEmail(email: String, password: String, displayName: String?): Flow<Result<User>>
    fun loginWithGoogle(idToken: String): Flow<Result<User>>
    fun loginAsGuest(): Flow<Result<User>>
    fun logout(): Flow<Result<Unit>>
    fun getCurrentUser(): Flow<User?>
    
    // Security configs (to be backed by EncryptedSharedPreferences)
    fun isBiometricEnabled(): Boolean
    fun setBiometricEnabled(enabled: Boolean)
    fun isPinEnabled(): Boolean
    fun setPinEnabled(enabled: Boolean)
    fun getPinHash(): String?
    fun setPinHash(hash: String?)
    
    // Currency configs
    fun getCurrencySymbol(): String
    fun setCurrencySymbol(symbol: String)
    fun getCurrencySymbolFlow(): Flow<String>
}
