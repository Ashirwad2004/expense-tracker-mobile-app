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
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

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

    private fun performSupabaseAuthRequest(endpoint: String, payload: JSONObject): JSONObject? {
        try {
            val url = URL("https://mimremmiwehqzrxthdgn.supabase.co/auth/v1/$endpoint")
            val conn = url.openConnection() as HttpURLConnection
            conn.requestMethod = "POST"
            conn.setRequestProperty("apikey", "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJzdXBhYmFzZSIsInJlZiI6Im1pbXJlbW1pd2VocXpyeHRoZGduIiwicm9sZSI6ImFub24iLCJpYXQiOjE3NjA0MzQ0NzYsImV4cCI6MjA3NjAxMDQ3Nn0.Fgo3-RIUWuv1WIgLZi0DLdhILs61LkOjNTTzzxUsrC8")
            conn.setRequestProperty("Content-Type", "application/json")
            conn.doOutput = true
            conn.doInput = true

            val wr = OutputStreamWriter(conn.outputStream)
            wr.write(payload.toString())
            wr.flush()
            wr.close()

            val responseCode = conn.responseCode
            if (responseCode == HttpURLConnection.HTTP_OK || responseCode == HttpURLConnection.HTTP_CREATED) {
                val reader = BufferedReader(InputStreamReader(conn.inputStream))
                val response = StringBuilder()
                var line: String?
                while (reader.readLine().also { line = it } != null) {
                    response.append(line)
                }
                reader.close()
                return JSONObject(response.toString())
            } else {
                val errStream = conn.errorStream
                if (errStream != null) {
                    val reader = BufferedReader(InputStreamReader(errStream))
                    val response = StringBuilder()
                    var line: String?
                    while (reader.readLine().also { line = it } != null) {
                        response.append(line)
                    }
                    reader.close()
                    android.util.Log.e("SupabaseAuth", "Error Response: $response")
                }
            }
        } catch (e: Exception) {
            android.util.Log.e("SupabaseAuth", "Request failed", e)
        }
        return null
    }

    override fun loginWithEmail(email: String, password: String): Flow<Result<User>> = callbackFlow {
        launch(kotlinx.coroutines.Dispatchers.IO) {
            try {
                val payload = JSONObject().apply {
                    put("email", email)
                    put("password", password)
                }
                val resultObj = performSupabaseAuthRequest("token?grant_type=password", payload)
                if (resultObj != null) {
                    val accessToken = resultObj.getString("access_token")
                    val userObj = resultObj.getJSONObject("user")
                    val uid = userObj.getString("id")
                    val userEmail = userObj.optString("email", email)

                    localPrefs.edit()
                        .putString("supabase_access_token", accessToken)
                        .putString("supabase_user_id", uid)
                        .apply()

                    val user = User(uid, userEmail, "User", false)
                    saveLocalSession(user)
                    saveLocalAuthCredentials(email, password, "User")
                    _currentUser.value = user
                    trySend(Result.success(user))
                } else {
                    verifyOfflineCredentials(email, password)
                }
            } catch (e: Exception) {
                verifyOfflineCredentials(email, password)
            }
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
        launch(kotlinx.coroutines.Dispatchers.IO) {
            try {
                val payload = JSONObject().apply {
                    put("email", email)
                    put("password", password)
                }
                val resultObj = performSupabaseAuthRequest("signup", payload)
                if (resultObj != null) {
                    val accessToken = resultObj.optString("access_token", "")
                    val userObj = resultObj.getJSONObject("user")
                    val uid = userObj.getString("id")
                    val userEmail = userObj.optString("email", email)

                    localPrefs.edit()
                        .putString("supabase_access_token", accessToken)
                        .putString("supabase_user_id", uid)
                        .apply()

                    val user = User(uid, userEmail, displayName ?: "User", false)
                    saveLocalSession(user)
                    saveLocalAuthCredentials(email, password, displayName ?: "User")
                    _currentUser.value = user
                    trySend(Result.success(user))
                } else {
                    registerOfflineCredentials(email, password, displayName)
                }
            } catch (e: Exception) {
                registerOfflineCredentials(email, password, displayName)
            }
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
        localPrefs.edit()
            .remove("supabase_access_token")
            .remove("supabase_user_id")
            .apply()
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
