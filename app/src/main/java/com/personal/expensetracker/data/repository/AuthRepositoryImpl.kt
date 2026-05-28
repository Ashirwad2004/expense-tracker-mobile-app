package com.personal.expensetracker.data.repository

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.google.firebase.auth.FirebaseAuth
import com.personal.expensetracker.data.security.SecurityManager
import com.personal.expensetracker.domain.model.User
import com.personal.expensetracker.domain.repository.AuthRepository
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flow

class AuthRepositoryImpl(
    private val context: Context,
    private val securityManager: SecurityManager
) : AuthRepository {

    private val firebaseAuth: FirebaseAuth? by lazy {
        try {
            FirebaseAuth.getInstance()
        } catch (e: Exception) {
            null
        }
    }

    private val localPrefs: SharedPreferences by lazy {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            context,
            "local_user_auth_pref",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    private val _currentUser = MutableStateFlow<User?>(null)

    init {
        // Load initial state
        val lastUid = localPrefs.getString(KEY_CURRENT_UID, null)
        if (lastUid != null) {
            val email = localPrefs.getString(KEY_CURRENT_EMAIL, null)
            val name = localPrefs.getString(KEY_CURRENT_NAME, null)
            val isGuest = localPrefs.getBoolean(KEY_CURRENT_IS_GUEST, false)
            _currentUser.value = User(lastUid, email, name, isGuest)
        } else {
            // Check Firebase auth if available
            val firebaseUser = firebaseAuth?.currentUser
            if (firebaseUser != null) {
                _currentUser.value = User(
                    uid = firebaseUser.uid,
                    email = firebaseUser.email,
                    displayName = firebaseUser.displayName ?: "User",
                    isGuest = false
                )
            }
        }
    }

    override fun loginWithEmail(email: String, password: String): Flow<Result<User>> = callbackFlow {
        if (firebaseAuth != null) {
            firebaseAuth!!.signInWithEmailAndPassword(email, password)
                .addOnSuccessListener { result ->
                    val fbUser = result.user
                    if (fbUser != null) {
                        val user = User(fbUser.uid, fbUser.email, fbUser.displayName ?: "User", false)
                        saveLocalSession(user)
                        _currentUser.value = user
                        trySend(Result.success(user))
                    } else {
                        trySend(Result.failure(Exception("Firebase user is null")))
                    }
                }
                .addOnFailureListener { exception ->
                    // Fallback to offline credentials check
                    verifyOfflineCredentials(email, password)
                }
        } else {
            // Local-only mode
            verifyOfflineCredentials(email, password)
        }
        awaitClose { }
    }

    private fun callbackFlowScopeVerify(email: String, password: String, emitter: (Result<User>) -> Unit) {
        val storedPasswordHash = localPrefs.getString(KEY_LOCAL_PW_HASH_PREFIX + email, null)
        if (storedPasswordHash != null) {
            val targetHash = securityManager.hashPin(password)
            if (storedPasswordHash == targetHash) {
                val displayName = localPrefs.getString(KEY_LOCAL_NAME_PREFIX + email, "User")
                val uid = "local_" + email.hashCode()
                val user = User(uid, email, displayName, false)
                saveLocalSession(user)
                _currentUser.value = user
                emitter(Result.success(user))
            } else {
                emitter(Result.failure(Exception("Incorrect password")))
            }
        } else {
            emitter(Result.failure(Exception("Account not found. Connect to internet or register.")))
        }
    }

    private fun kotlinx.coroutines.channels.ProducerScope<Result<User>>.verifyOfflineCredentials(email: String, password: String) {
        callbackFlowScopeVerify(email, password) { result ->
            trySend(result)
        }
    }

    override fun signUpWithEmail(
        email: String,
        password: String,
        displayName: String?
    ): Flow<Result<User>> = callbackFlow {
        if (firebaseAuth != null) {
            firebaseAuth!!.createUserWithEmailAndPassword(email, password)
                .addOnSuccessListener { result ->
                    val fbUser = result.user
                    if (fbUser != null) {
                        val user = User(fbUser.uid, fbUser.email, displayName ?: "User", false)
                        saveLocalSession(user)
                        saveLocalAuthCredentials(email, password, displayName ?: "User")
                        _currentUser.value = user
                        trySend(Result.success(user))
                    } else {
                        trySend(Result.failure(Exception("Firebase registration returned empty user")))
                    }
                }
                .addOnFailureListener { exception ->
                    // Offline fallback: register locally
                    registerOfflineCredentials(email, password, displayName)
                }
        } else {
            // Local-only registration
            registerOfflineCredentials(email, password, displayName)
        }
        awaitClose { }
    }

    private fun kotlinx.coroutines.channels.ProducerScope<Result<User>>.registerOfflineCredentials(
        email: String,
        password: String,
        displayName: String?
    ) {
        val hash = securityManager.hashPin(password)
        val uid = "local_" + email.hashCode()
        val user = User(uid, email, displayName ?: "User", false)
        
        localPrefs.edit()
            .putString(KEY_LOCAL_PW_HASH_PREFIX + email, hash)
            .putString(KEY_LOCAL_NAME_PREFIX + email, displayName ?: "User")
            .apply()

        saveLocalSession(user)
        _currentUser.value = user
        trySend(Result.success(user))
    }

    override fun loginWithGoogle(idToken: String): Flow<Result<User>> = flow {
        // Since we are mocking the sync backend/offline first, we will accept Google Login and return a user.
        // Google Sign In can be linked to Firebase.
        val uid = "google_" + idToken.hashCode()
        val user = User(uid, "googleuser@gmail.com", "Google User", false)
        saveLocalSession(user)
        _currentUser.value = user
        emit(Result.success(user))
    }

    override fun loginAsGuest(): Flow<Result<User>> = flow {
        val user = User("guest_user", "guest@example.com", "Guest User", true)
        saveLocalSession(user)
        _currentUser.value = user
        emit(Result.success(user))
    }

    override fun logout(): Flow<Result<Unit>> = flow {
        firebaseAuth?.signOut()
        clearLocalSession()
        _currentUser.value = null
        emit(Result.success(Unit))
    }

    override fun getCurrentUser(): Flow<User?> = _currentUser

    private fun saveLocalSession(user: User) {
        localPrefs.edit()
            .putString(KEY_CURRENT_UID, user.uid)
            .putString(KEY_CURRENT_EMAIL, user.email)
            .putString(KEY_CURRENT_NAME, user.displayName)
            .putBoolean(KEY_CURRENT_IS_GUEST, user.isGuest)
            .apply()
    }

    private fun clearLocalSession() {
        localPrefs.edit()
            .remove(KEY_CURRENT_UID)
            .remove(KEY_CURRENT_EMAIL)
            .remove(KEY_CURRENT_NAME)
            .remove(KEY_CURRENT_IS_GUEST)
            .apply()
    }

    // Security configurations delegate to securityManager
    override fun isBiometricEnabled(): Boolean = securityManager.isBiometricEnabled()
    override fun setBiometricEnabled(enabled: Boolean) = securityManager.setBiometricEnabled(enabled)
    override fun isPinEnabled(): Boolean = securityManager.isPinEnabled()
    override fun setPinEnabled(enabled: Boolean) = securityManager.setPinEnabled(enabled)
    override fun getPinHash(): String? = securityManager.getPinHash()
    override fun setPinHash(hash: String?) = securityManager.setPinHash(hash)

    private val _currencySymbol = MutableStateFlow(localPrefs.getString("currency_symbol", "₹") ?: "₹")

    override fun getCurrencySymbol(): String {
        return _currencySymbol.value
    }

    override fun setCurrencySymbol(symbol: String) {
        localPrefs.edit().putString("currency_symbol", symbol).apply()
        _currencySymbol.value = symbol
    }

    override fun getCurrencySymbolFlow(): Flow<String> {
        return _currencySymbol
    }

    companion object {
        private const val KEY_CURRENT_UID = "current_uid"
        private const val KEY_CURRENT_EMAIL = "current_email"
        private const val KEY_CURRENT_NAME = "current_name"
        private const val KEY_CURRENT_IS_GUEST = "current_is_guest"

        private const val KEY_LOCAL_PW_HASH_PREFIX = "local_pw_hash_"
        private const val KEY_LOCAL_NAME_PREFIX = "local_name_"
    }

    private fun saveLocalAuthCredentials(email: String, password: String, displayName: String) {
        val hash = securityManager.hashPin(password)
        localPrefs.edit()
            .putString(KEY_LOCAL_PW_HASH_PREFIX + email, hash)
            .putString(KEY_LOCAL_NAME_PREFIX + email, displayName)
            .apply()
    }
}
