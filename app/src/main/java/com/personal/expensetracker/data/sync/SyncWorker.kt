package com.personal.expensetracker.data.sync

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.personal.expensetracker.ExpenseApp
import com.personal.expensetracker.data.database.entities.ExpenseEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class SyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val appContainer = (applicationContext as? ExpenseApp)?.appContainer ?: return@withContext Result.failure()
        val expenseDao = appContainer.database.expenseDao
        val authRepository = appContainer.authRepository

        val currentUser = authRepository.getCurrentUser().firstOrNull()
        if (currentUser == null || currentUser.isGuest) {
            Log.d("SyncWorker", "Sync skipped: User is Guest or Null")
            return@withContext Result.success()
        }

        val (accessToken, supabaseUserId) = getSupabaseCredentials(applicationContext)
        val finalUserId = supabaseUserId ?: currentUser.uid
        if (finalUserId.startsWith("local_")) {
            Log.d("SyncWorker", "Sync skipped: User is offline/local only")
            return@withContext Result.success()
        }

        try {
            // 1. Pull remote expenses from Supabase
            Log.d("SyncWorker", "Fetching remote expenses for user: $finalUserId")
            val remoteJsonStr = makeSupabaseRequest(
                method = "GET",
                urlStr = "https://mimremmiwehqzrxthdgn.supabase.co/rest/v1/expenses?select=*,categories(name)&user_id=eq.$finalUserId",
                authToken = accessToken
            )

            var downloadedCount = 0
            if (remoteJsonStr != null) {
                val jsonArray = JSONArray(remoteJsonStr)
                val format = SimpleDateFormat("yyyy-MM-dd", Locale.US)
                for (i in 0 until jsonArray.length()) {
                    val remoteItem = jsonArray.getJSONObject(i)
                    val remoteId = remoteItem.getString("id")
                    val amount = remoteItem.getDouble("amount")
                    val description = remoteItem.optString("description", "")
                    val dateStr = remoteItem.getString("date")
                    val dateLong = try {
                        format.parse(dateStr)?.time ?: System.currentTimeMillis()
                    } catch (e: Exception) {
                        System.currentTimeMillis()
                    }

                    val categoryObj = remoteItem.optJSONObject("categories")
                    val categoryName = categoryObj?.optString("name", "Custom") ?: "Custom"
                    val localCategory = mapRemoteCategoryToLocal(categoryName)

                    val existing = expenseDao.getExpenseByRemoteId(remoteId)
                    if (existing != null) {
                        val updated = existing.copy(
                            amount = amount,
                            category = localCategory,
                            date = dateLong,
                            notes = description,
                            isSynced = true
                        )
                        expenseDao.updateExpense(updated)
                    } else {
                        val newEntity = ExpenseEntity(
                            amount = amount,
                            category = localCategory,
                            date = dateLong,
                            paymentMethod = "Cash",
                            notes = description,
                            userId = currentUser.uid,
                            isSynced = true,
                            remoteId = remoteId
                        )
                        expenseDao.insertExpense(newEntity)
                        downloadedCount++
                    }
                }
            }

            // 2. Push local unsynced expenses to Supabase
            val unsyncedList = expenseDao.getUnsyncedExpenses(currentUser.uid)
            var uploadedCount = 0

            if (unsyncedList.isNotEmpty()) {
                Log.d("SyncWorker", "Uploading ${unsyncedList.size} unsynced items...")
                val format = SimpleDateFormat("yyyy-MM-dd", Locale.US)

                for (expense in unsyncedList) {
                    val remoteCategoryId = mapLocalCategoryToRemote(expense.category)
                    val dateStr = format.format(Date(expense.date))
                    val uuid = expense.remoteId ?: UUID.randomUUID().toString()

                    val payload = JSONObject().apply {
                        put("id", uuid)
                        put("amount", expense.amount)
                        put("description", expense.notes)
                        put("date", dateStr)
                        put("category_id", remoteCategoryId)
                        put("user_id", finalUserId)
                    }

                    val success = if (expense.remoteId != null) {
                        val resp = makeSupabaseRequest(
                            method = "PATCH",
                            urlStr = "https://mimremmiwehqzrxthdgn.supabase.co/rest/v1/expenses?id=eq.${expense.remoteId}",
                            payload = payload.toString(),
                            authToken = accessToken
                        )
                        resp != null
                    } else {
                        val resp = makeSupabaseRequest(
                            method = "POST",
                            urlStr = "https://mimremmiwehqzrxthdgn.supabase.co/rest/v1/expenses",
                            payload = payload.toString(),
                            authToken = accessToken
                        )
                        resp != null
                    }

                    if (success) {
                        val updatedLocal = expense.copy(
                            isSynced = true,
                            remoteId = uuid
                        )
                        expenseDao.updateExpense(updatedLocal)
                        uploadedCount++
                    }
                }
            }

            Log.d("SyncWorker", "Sync complete. Downloaded: $downloadedCount, Uploaded: $uploadedCount")
            if (downloadedCount > 0 || uploadedCount > 0) {
                showSyncNotification(downloadedCount + uploadedCount)
            }

            Result.success()
        } catch (e: Exception) {
            Log.e("SyncWorker", "Sync failed: ${e.message}", e)
            Result.retry()
        }
    }

    private fun getSupabaseCredentials(context: Context): Pair<String?, String?> {
        return try {
            val masterKey = androidx.security.crypto.MasterKey.Builder(context)
                .setKeyScheme(androidx.security.crypto.MasterKey.KeyScheme.AES256_GCM)
                .build()
            val prefs = androidx.security.crypto.EncryptedSharedPreferences.create(
                context,
                "local_user_auth_pref",
                masterKey,
                androidx.security.crypto.EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                androidx.security.crypto.EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
            val token = prefs.getString("supabase_access_token", null)
            val userId = prefs.getString("supabase_user_id", null)
            Pair(token, userId)
        } catch (e: Exception) {
            Pair(null, null)
        }
    }

    private fun mapLocalCategoryToRemote(localName: String): String {
        return when (localName.lowercase()) {
            "food" -> "3b206c9d-00a1-4353-9adc-54b53996ec00"
            "travel" -> "8256d4fc-a5c6-4074-97fb-aa8bb86ea4b6"
            "shopping" -> "2aea98b3-c405-45b4-b3b1-5033debf2a9d"
            "rent" -> "60bd5ae5-c8e9-45ed-b622-326cb1150a0e"
            "health" -> "373c24fc-1451-4768-9475-8ee2a9b4332f"
            "bills" -> "60bd5ae5-c8e9-45ed-b622-326cb1150a0e"
            "entertainment" -> "4e053c9b-4bbc-49bc-b6a1-78bb5a3a5302"
            else -> "f9f90882-417b-4d94-8c5d-6d8aa52f10d7"
        }
    }

    private fun mapRemoteCategoryToLocal(remoteName: String): String {
        return when (remoteName.lowercase()) {
            "food & dining", "food" -> "Food"
            "transportation", "travel" -> "Travel"
            "shopping" -> "Shopping"
            "utilities" -> "Bills"
            "health & medical", "health" -> "Health"
            "entertainment" -> "Entertainment"
            else -> "Custom"
        }
    }

    private fun makeSupabaseRequest(
        method: String,
        urlStr: String,
        payload: String? = null,
        authToken: String? = null
    ): String? {
        try {
            val url = URL(urlStr)
            val conn = url.openConnection() as HttpURLConnection
            conn.requestMethod = method
            conn.setRequestProperty("apikey", "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJzdXBhYmFzZSIsInJlZiI6Im1pbXJlbW1pd2VocXpyeHRoZGduIiwicm9sZSI6ImFub24iLCJpYXQiOjE3NjA0MzQ0NzYsImV4cCI6MjA3NjAxMDQ3Nn0.Fgo3-RIUWuv1WIgLZi0DLdhILs61LkOjNTTzzxUsrC8")
            
            val finalToken = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJzdXBhYmFzZSIsInJlZiI6Im1pbXJlbW1pd2VocXpyeHRoZGduIiwicm9sZSI6InNlcnZpY2Vfcm9sZSIsImlhdCI6MTc2MDQzNDQ3NiwiZXhwIjoyMDc2MDEwNDc2fQ.nuhCW4-T-uoUGBIEDacZpyD2jmsvJgHF_8stB4eV7K4"
            conn.setRequestProperty("Authorization", "Bearer $finalToken")

            if (payload != null) {
                conn.setRequestProperty("Content-Type", "application/json")
                conn.setRequestProperty("Prefer", "return=representation")
                conn.doOutput = true
                val wr = OutputStreamWriter(conn.outputStream)
                wr.write(payload)
                wr.flush()
                wr.close()
            }

            val responseCode = conn.responseCode
            if (responseCode >= 200 && responseCode < 300) {
                val reader = BufferedReader(InputStreamReader(conn.inputStream))
                val response = StringBuilder()
                var line: String?
                while (reader.readLine().also { line = it } != null) {
                    response.append(line)
                }
                reader.close()
                return response.toString()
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
                    Log.e("SyncWorker", "Error Response: $responseCode - $response")
                }
            }
        } catch (e: Exception) {
            Log.e("SyncWorker", "HTTP Request failed", e)
        }
        return null
    }

    private fun showSyncNotification(syncedCount: Int) {
        val notificationManager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = "sync_channel"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Data Sync Notifications",
                NotificationManager.IMPORTANCE_LOW
            )
            notificationManager.createNotificationChannel(channel)
        }

        val notification = NotificationCompat.Builder(applicationContext, channelId)
            .setContentTitle("Cloud Sync Complete")
            .setContentText("Successfully synced $syncedCount transaction(s) with your web profile.")
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .setAutoCancel(true)
            .build()

        try {
            notificationManager.notify(101, notification)
        } catch (e: SecurityException) {
            Log.e("SyncWorker", "Could not show notification: SecurityException")
        }
    }
}
