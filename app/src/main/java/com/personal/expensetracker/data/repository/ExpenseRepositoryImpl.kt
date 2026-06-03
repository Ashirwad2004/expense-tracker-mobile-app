package com.personal.expensetracker.data.repository

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.personal.expensetracker.data.database.daos.BudgetDao
import com.personal.expensetracker.data.database.daos.CategoryDao
import com.personal.expensetracker.data.database.daos.ExpenseDao
import com.personal.expensetracker.data.database.daos.DeletedExpenseDao
import com.personal.expensetracker.data.database.entities.BudgetEntity
import com.personal.expensetracker.data.database.entities.CategoryEntity
import com.personal.expensetracker.data.database.entities.ExpenseEntity
import com.personal.expensetracker.data.database.entities.DeletedExpenseEntity
import com.personal.expensetracker.domain.model.Budget
import com.personal.expensetracker.domain.model.Category
import com.personal.expensetracker.domain.model.Expense
import com.personal.expensetracker.domain.model.DeletedExpense
import com.personal.expensetracker.domain.repository.ExpenseRepository
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import java.net.HttpURLConnection
import java.net.URL
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ExpenseRepositoryImpl(
    private val context: Context,
    private val expenseDao: ExpenseDao,
    private val budgetDao: BudgetDao,
    private val categoryDao: CategoryDao,
    private val deletedExpenseDao: DeletedExpenseDao
) : ExpenseRepository {

    override fun getExpenses(userId: String): Flow<List<Expense>> {
        return expenseDao.getExpenses(userId).map { list ->
            list.map { it.toDomain() }
        }
    }

    override suspend fun getExpenseById(id: Int): Expense? = withContext(Dispatchers.IO) {
        expenseDao.getExpenseById(id)?.toDomain()
    }

    private fun triggerImmediateSync() {
        try {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val syncRequest = OneTimeWorkRequestBuilder<com.personal.expensetracker.data.sync.SyncWorker>()
                .setConstraints(constraints)
                .build()

            WorkManager.getInstance(context).enqueueUniqueWork(
                "ExpenseTrackerImmediateSync",
                ExistingWorkPolicy.REPLACE,
                syncRequest
            )
        } catch (e: Exception) {
            android.util.Log.e("ExpenseRepository", "Failed to trigger immediate sync", e)
        }
    }

    private fun deleteExpenseFromSupabase(remoteId: String?) {
        if (remoteId == null) return
        kotlinx.coroutines.CoroutineScope(Dispatchers.IO).launch {
            try {
                val url = URL("https://mimremmiwehqzrxthdgn.supabase.co/rest/v1/expenses?id=eq.$remoteId")
                val conn = url.openConnection() as HttpURLConnection
                conn.requestMethod = "DELETE"
                conn.setRequestProperty("apikey", "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJzdXBhYmFzZSIsInJlZiI6Im1pbXJlbW1pd2VocXpyeHRoZGduIiwicm9sZSI6ImFub24iLCJpYXQiOjE3NjA0MzQ0NzYsImV4cCI6MjA3NjAxMDQ3Nn0.Fgo3-RIUWuv1WIgLZi0DLdhILs61LkOjNTTzzxUsrC8")
                
                val serviceKey = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJzdXBhYmFzZSIsInJlZiI6Im1pbXJlbW1pd2VocXpyeHRoZGduIiwicm9sZSI6InNlcnZpY2Vfcm9sZSIsImlhdCI6MTc2MDQzNDQ3NiwiZXhwIjoyMDc2MDEwNDc2fQ.nuhCW4-T-uoUGBIEDacZpyD2jmsvJgHF_8stB4eV7K4"
                conn.setRequestProperty("Authorization", "Bearer $serviceKey")

                val responseCode = conn.responseCode
                android.util.Log.d("ExpenseRepository", "Supabase DELETE response: $responseCode")
            } catch (e: Exception) {
                android.util.Log.e("ExpenseRepository", "Failed to delete expense from Supabase", e)
            }
        }
    }

    override suspend fun insertExpense(expense: Expense): Long = withContext(Dispatchers.IO) {
        val rowId = expenseDao.insertExpense(ExpenseEntity.fromDomain(expense))
        triggerImmediateSync()
        rowId
    }

    override suspend fun updateExpense(expense: Expense) = withContext(Dispatchers.IO) {
        expenseDao.updateExpense(ExpenseEntity.fromDomain(expense))
        triggerImmediateSync()
    }

    override suspend fun deleteExpense(expense: Expense) = withContext(Dispatchers.IO) {
        val deletedExpense = DeletedExpense(
            amount = expense.amount,
            category = expense.category,
            date = expense.date,
            paymentMethod = expense.paymentMethod,
            notes = expense.notes,
            userId = expense.userId,
            deletedAt = System.currentTimeMillis(),
            remoteId = expense.remoteId
        )
        deletedExpenseDao.insertDeletedExpense(DeletedExpenseEntity.fromDomain(deletedExpense))

        expenseDao.deleteExpense(ExpenseEntity.fromDomain(expense))
        deleteExpenseFromSupabase(expense.remoteId)
        triggerImmediateSync()
    }

    override suspend fun getUnsyncedExpenses(userId: String): List<Expense> = withContext(Dispatchers.IO) {
        expenseDao.getUnsyncedExpenses(userId).map { it.toDomain() }
    }

    override suspend fun markExpensesSynced(ids: List<Int>) = withContext(Dispatchers.IO) {
        expenseDao.markExpensesSynced(ids)
    }

    override fun getBudgets(userId: String): Flow<List<Budget>> {
        return budgetDao.getBudgets(userId).map { list ->
            list.map { it.toDomain() }
        }
    }

    override fun getBudgetForMonth(userId: String, month: String): Flow<Budget?> {
        return budgetDao.getBudgetForMonth(userId, month).map { it?.toDomain() }
    }

    override suspend fun insertBudget(budget: Budget): Long = withContext(Dispatchers.IO) {
        budgetDao.insertBudget(BudgetEntity.fromDomain(budget))
    }

    override suspend fun updateBudget(budget: Budget) = withContext(Dispatchers.IO) {
        budgetDao.updateBudget(BudgetEntity.fromDomain(budget))
    }

    override suspend fun deleteBudget(budget: Budget) = withContext(Dispatchers.IO) {
        budgetDao.deleteBudget(BudgetEntity.fromDomain(budget))
    }

    override fun getCategories(): Flow<List<Category>> {
        return categoryDao.getCategories().map { list ->
            list.map { it.toDomain() }
        }
    }

    override suspend fun insertCategory(category: Category) = withContext(Dispatchers.IO) {
        categoryDao.insertCategory(CategoryEntity.fromDomain(category))
    }

    override suspend fun deleteCategory(category: Category) = withContext(Dispatchers.IO) {
        categoryDao.deleteCategory(CategoryEntity.fromDomain(category))
    }

    override suspend fun exportToCSV(expenses: List<Expense>): String = withContext(Dispatchers.IO) {
        val file = File(context.cacheDir, "Expenses_Report.csv")
        val writer = FileWriter(file)
        
        // Write header
        writer.append("ID,Amount,Category,Date,Payment Method,Notes,Synced\n")
        
        val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
        for (expense in expenses) {
            val formattedDate = dateFormat.format(Date(expense.date))
            // Escape notes and category to prevent CSV injection issues
            val cleanNotes = expense.notes.replace("\"", "\"\"")
            val cleanCategory = expense.category.replace("\"", "\"\"")
            writer.append("${expense.id},${expense.amount},\"$cleanCategory\",$formattedDate,${expense.paymentMethod},\"$cleanNotes\",${expense.isSynced}\n")
        }
        
        writer.flush()
        writer.close()
        file.absolutePath
    }

    private fun getCurrencySymbol(): String {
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
            prefs.getString("currency_symbol", "₹") ?: "₹"
        } catch (e: Exception) {
            "₹"
        }
    }

    override suspend fun exportToPDF(expenses: List<Expense>): ByteArray = withContext(Dispatchers.IO) {
        val currencySymbol = getCurrencySymbol()
        val pdfDocument = PdfDocument()
        val paint = Paint()
        val titlePaint = Paint().apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 20f
            color = Color.BLACK
        }
        val headerPaint = Paint().apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 12f
            color = Color.WHITE
        }
        val textPaint = Paint().apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            textSize = 10f
            color = Color.BLACK
        }
        val linePaint = Paint().apply {
            color = Color.LTGRAY
            strokeWidth = 1f
        }

        val pageWidth = 595 // A4 size width in points
        val pageHeight = 842 // A4 size height in points
        val margin = 36f
        var yPosition = margin

        val rowsPerPage = 25
        val chunkedExpenses = expenses.chunked(rowsPerPage)
        val totalPages = chunkedExpenses.size.coerceAtLeast(1)

        val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())

        for (pageIndex in 0 until totalPages) {
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageIndex + 1).create()
            val page = pdfDocument.startPage(pageInfo)
            val canvas: Canvas = page.canvas

            yPosition = margin

            // Draw Header Banner on the first page
            if (pageIndex == 0) {
                // Title
                canvas.drawText("Expense Tracker Financial Report", margin, yPosition + 25, titlePaint)
                yPosition += 45

                // Summary Stats
                val totalSpent = expenses.sumOf { it.amount }
                val summaryPaint = Paint().apply {
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    textSize = 11f
                    color = Color.DKGRAY
                }
                canvas.drawText("Generated on: ${SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date())}", margin, yPosition, summaryPaint)
                canvas.drawText("Total Items: ${expenses.size}   |   Total Expensed: ${currencySymbol}${String.format(Locale.US, "%.2f", totalSpent)}", margin, yPosition + 18, summaryPaint)
                yPosition += 45
            } else {
                canvas.drawText("Expense Tracker Report (Page ${pageIndex + 1})", margin, yPosition + 15, Paint().apply {
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    textSize = 14f
                    color = Color.BLACK
                })
                yPosition += 35
            }

            // Draw Table Header
            val tableHeaderY = yPosition
            val headerHeight = 22f
            
            // Draw Blue header background
            val rectPaint = Paint().apply { color = Color.parseColor("#0F766E") }
            canvas.drawRect(margin, tableHeaderY, pageWidth - margin, tableHeaderY + headerHeight, rectPaint)

            // Columns positions
            val colDate = margin + 10f
            val colCategory = margin + 100f
            val colMethod = margin + 220f
            val colNotes = margin + 310f
            val colAmount = pageWidth - margin - 60f

            canvas.drawText("Date", colDate, tableHeaderY + 15f, headerPaint)
            canvas.drawText("Category", colCategory, tableHeaderY + 15f, headerPaint)
            canvas.drawText("Method", colMethod, tableHeaderY + 15f, headerPaint)
            canvas.drawText("Notes", colNotes, tableHeaderY + 15f, headerPaint)
            canvas.drawText("Amount", colAmount, tableHeaderY + 15f, headerPaint)

            yPosition = tableHeaderY + headerHeight

            // Draw Rows
            val pageExpenses = chunkedExpenses.getOrNull(pageIndex) ?: emptyList()
            for (expense in pageExpenses) {
                yPosition += 20f

                // Format values
                val dateStr = dateFormat.format(Date(expense.date))
                val catStr = if (expense.category.length > 18) expense.category.take(15) + "..." else expense.category
                val methodStr = expense.paymentMethod
                val notesStr = if (expense.notes.length > 25) expense.notes.take(22) + "..." else expense.notes
                val amtStr = "${currencySymbol}${String.format(Locale.US, "%.2f", expense.amount)}"

                canvas.drawText(dateStr, colDate, yPosition, textPaint)
                canvas.drawText(catStr, colCategory, yPosition, textPaint)
                canvas.drawText(methodStr, colMethod, yPosition, textPaint)
                canvas.drawText(notesStr, colNotes, yPosition, textPaint)
                canvas.drawText(amtStr, colAmount, yPosition, textPaint)

                // Divider line
                canvas.drawLine(margin, yPosition + 5f, pageWidth - margin, yPosition + 5f, linePaint)
                yPosition += 5f
            }

            // Draw footer page number
            val footerPaint = Paint().apply {
                textSize = 9f
                color = Color.GRAY
            }
            canvas.drawText("Page ${pageIndex + 1} of $totalPages", pageWidth / 2f - 20f, pageHeight - margin + 10f, footerPaint)

            pdfDocument.finishPage(page)
        }

        val outputStream = ByteArrayOutputStream()
        pdfDocument.writeTo(outputStream)
        pdfDocument.close()
        outputStream.toByteArray()
    }

    override fun getDeletedExpenses(userId: String): Flow<List<DeletedExpense>> {
        return deletedExpenseDao.getDeletedExpenses(userId).map { list ->
            list.map { it.toDomain() }
        }
    }

    override suspend fun deleteDeletedExpense(expense: DeletedExpense) = withContext(Dispatchers.IO) {
        deletedExpenseDao.deleteDeletedExpense(DeletedExpenseEntity.fromDomain(expense))
    }

    override suspend fun restoreDeletedExpense(expense: DeletedExpense) = withContext(Dispatchers.IO) {
        // Remove from deleted list
        deletedExpenseDao.deleteDeletedExpense(DeletedExpenseEntity.fromDomain(expense))
        
        // Restore to active list (isSynced will be false so it uploads again)
        val activeExpense = Expense(
            amount = expense.amount,
            category = expense.category,
            date = expense.date,
            paymentMethod = expense.paymentMethod,
            notes = expense.notes,
            userId = expense.userId,
            isSynced = false,
            remoteId = expense.remoteId
        )
        expenseDao.insertExpense(ExpenseEntity.fromDomain(activeExpense))
        triggerImmediateSync()
    }

    override suspend fun emptyRecycleBin(userId: String) = withContext(Dispatchers.IO) {
        deletedExpenseDao.clearAllDeletedExpenses(userId)
    }
}
