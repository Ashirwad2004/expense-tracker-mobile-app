package com.personal.expensetracker.ui.screens.analytics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.personal.expensetracker.domain.model.Expense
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
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class AnalyticsViewModel(
    private val authUseCases: AuthUseCases,
    private val expenseUseCases: ExpenseUseCases
) : ViewModel() {

    private val _analyticsDataState = MutableStateFlow<UiState<AnalyticsUiData>>(UiState.Loading)
    val analyticsDataState: StateFlow<UiState<AnalyticsUiData>> = _analyticsDataState.asStateFlow()

    private val _exportEvent = MutableSharedFlow<ExportResultEvent>()
    val exportEvent: SharedFlow<ExportResultEvent> = _exportEvent.asSharedFlow()

    private var currentExpenses: List<Expense> = emptyList()

    private val _currencySymbol = MutableStateFlow("₹")
    val currencySymbol: StateFlow<String> = _currencySymbol.asStateFlow()

    init {
        loadAnalyticsData()
        observeCurrency()
    }

    private fun observeCurrency() {
        viewModelScope.launch {
            authUseCases.getCurrencySymbolFlow().collect { symbol ->
                _currencySymbol.value = symbol
            }
        }
    }

    private fun loadAnalyticsData() {
        viewModelScope.launch {
            authUseCases.getCurrentUser().collect { user ->
                if (user != null) {
                    expenseUseCases.getExpenses(user.uid).collect { list ->
                        currentExpenses = list
                        calculateAnalytics(list)
                    }
                }
            }
        }
    }

    private fun calculateAnalytics(expenses: List<Expense>) {
        if (expenses.isEmpty()) {
            _analyticsDataState.value = UiState.Success(
                AnalyticsUiData(
                    categoryShare = emptyMap(),
                    weeklyTrend = emptyList(),
                    monthlyExpensesTotal = 0.0
                )
            )
            return
        }

        // 1. Calculate Category Share (All time or current month, let's do current month)
        val calendar = Calendar.getInstance()
        val currentMonth = calendar.get(Calendar.MONTH)
        val currentYear = calendar.get(Calendar.YEAR)

        val monthlyExpenses = expenses.filter {
            val expCal = Calendar.getInstance().apply { timeInMillis = it.date }
            expCal.get(Calendar.MONTH) == currentMonth && expCal.get(Calendar.YEAR) == currentYear
        }

        val categoryShare = monthlyExpenses
            .groupBy { it.category }
            .mapValues { entry -> entry.value.sumOf { it.amount } }

        // 2. Calculate Weekly Trend (amount spent per day for the last 7 days)
        val sdf = SimpleDateFormat("EEE", Locale.getDefault())
        val weeklyTrend = mutableListOf<Pair<String, Double>>()
        
        // Let's get the last 7 days starting from today backwards
        val tempCal = Calendar.getInstance()
        for (i in 0 until 7) {
            val dayStart = tempCal.apply {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis

            val dayEnd = dayStart + 24 * 60 * 60 * 1000

            val dayTotal = expenses
                .filter { it.date in dayStart until dayEnd }
                .sumOf { it.amount }

            weeklyTrend.add(0, Pair(sdf.format(Date(dayStart)), dayTotal))
            tempCal.add(Calendar.DAY_OF_YEAR, -1)
        }

        _analyticsDataState.value = UiState.Success(
            AnalyticsUiData(
                categoryShare = categoryShare,
                weeklyTrend = weeklyTrend,
                monthlyExpensesTotal = monthlyExpenses.sumOf { it.amount }
            )
        )
    }

    fun exportCSVReport() {
        viewModelScope.launch {
            try {
                val path = expenseUseCases.exportCSV(currentExpenses)
                _exportEvent.emit(ExportResultEvent.CsvSuccess(path))
            } catch (e: Exception) {
                _exportEvent.emit(ExportResultEvent.Failure(e.message ?: "Failed to export CSV"))
            }
        }
    }

    fun exportPDFReport() {
        viewModelScope.launch {
            try {
                val dataBytes = expenseUseCases.exportPDF(currentExpenses)
                _exportEvent.emit(ExportResultEvent.PdfSuccess(dataBytes))
            } catch (e: Exception) {
                _exportEvent.emit(ExportResultEvent.Failure(e.message ?: "Failed to export PDF"))
            }
        }
    }
}

data class AnalyticsUiData(
    val categoryShare: Map<String, Double>,
    val weeklyTrend: List<Pair<String, Double>>,
    val monthlyExpensesTotal: Double
)

sealed class ExportResultEvent {
    data class CsvSuccess(val filePath: String) : ExportResultEvent()
    data class PdfSuccess(val pdfData: ByteArray) : ExportResultEvent()
    data class Failure(val errorMsg: String) : ExportResultEvent()
}
