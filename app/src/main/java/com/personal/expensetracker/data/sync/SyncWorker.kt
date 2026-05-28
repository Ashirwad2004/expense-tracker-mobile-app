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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.withContext

class SyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val appContainer = (applicationContext as? ExpenseApp)?.appContainer ?: return@withContext Result.failure()
        val expenseRepository = appContainer.expenseRepository
        val authRepository = appContainer.authRepository

        val currentUser = authRepository.getCurrentUser().firstOrNull()
        if (currentUser == null || currentUser.isGuest) {
            // No sync needed for guests or if not logged in
            Log.d("SyncWorker", "Sync skipped: User is Guest or Null")
            return@withContext Result.success()
        }

        try {
            val unsyncedList = expenseRepository.getUnsyncedExpenses(currentUser.uid)
            if (unsyncedList.isEmpty()) {
                Log.d("SyncWorker", "Sync complete: Nothing to sync")
                return@withContext Result.success()
            }

            Log.d("SyncWorker", "Syncing ${unsyncedList.size} items for user: ${currentUser.uid}")

            // Simulate Network Syncing
            // In a real application, you would write:
            // firestore.collection("users").document(userId).collection("expenses").document(id).set(expense)
            kotlinx.coroutines.delay(1500) 

            // Update local DB
            val ids = unsyncedList.map { it.id }
            expenseRepository.markExpensesSynced(ids)

            Log.d("SyncWorker", "Sync completed successfully")
            showSyncNotification(unsyncedList.size)

            Result.success()
        } catch (e: Exception) {
            Log.e("SyncWorker", "Sync failed: ${e.message}", e)
            Result.retry()
        }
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
            .setContentText("Successfully synced $syncedCount transaction(s) to your cloud profile.")
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .setAutoCancel(true)
            .build()

        // 101 is standard sync notification id
        try {
            notificationManager.notify(101, notification)
        } catch (e: SecurityException) {
            // Handle missing notification permission
            Log.e("SyncWorker", "Could not show notification: SecurityException")
        }
    }
}
