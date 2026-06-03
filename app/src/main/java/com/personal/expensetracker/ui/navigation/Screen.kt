package com.personal.expensetracker.ui.navigation

sealed class Screen(val route: String, val title: String = "") {
    object Login : Screen("login", "Login")
    object PinLock : Screen("pin_lock", "PIN Lock")
    object Dashboard : Screen("dashboard", "Dashboard")
    object Expenses : Screen("expenses", "Expenses")
    object Budgets : Screen("budgets", "Budgets")
    object Analytics : Screen("analytics", "Analytics")
    object Settings : Screen("settings", "Settings")
    object RecycleBin : Screen("recycle_bin", "Recycle Bin")
    object AddEditExpense : Screen("add_edit_expense?expenseId={expenseId}", "Expense Details") {
        fun createRoute(expenseId: Int? = null): String {
            return if (expenseId != null) "add_edit_expense?expenseId=$expenseId" else "add_edit_expense"
        }
    }
}
