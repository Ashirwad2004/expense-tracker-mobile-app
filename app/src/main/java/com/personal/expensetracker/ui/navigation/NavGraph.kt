package com.personal.expensetracker.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Payment
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.personal.expensetracker.di.AppContainer
import com.personal.expensetracker.ui.screens.analytics.AnalyticsScreen
import com.personal.expensetracker.ui.screens.analytics.AnalyticsViewModel
import com.personal.expensetracker.ui.screens.auth.LoginScreen
import com.personal.expensetracker.ui.screens.auth.LoginViewModel
import com.personal.expensetracker.ui.screens.auth.PinScreen
import com.personal.expensetracker.ui.screens.budget.BudgetScreen
import com.personal.expensetracker.ui.screens.budget.BudgetViewModel
import com.personal.expensetracker.ui.screens.dashboard.DashboardScreen
import com.personal.expensetracker.ui.screens.dashboard.DashboardViewModel
import com.personal.expensetracker.ui.screens.expense.AddEditExpenseScreen
import com.personal.expensetracker.ui.screens.expense.ExpenseListScreen
import com.personal.expensetracker.ui.screens.expense.ExpenseViewModel
import com.personal.expensetracker.ui.screens.settings.SettingsScreen
import com.personal.expensetracker.ui.screens.settings.SettingsViewModel
import com.personal.expensetracker.ui.screens.recyclebin.RecycleBinScreen
import com.personal.expensetracker.ui.screens.recyclebin.RecycleBinViewModel

@Suppress("UNCHECKED_CAST")
class ViewModelFactory<T : ViewModel>(private val creator: () -> T) : ViewModelProvider.Factory {
    override fun <VM : ViewModel> create(modelClass: Class<VM>): VM {
        return creator() as VM
    }
}

@Composable
fun NavGraph(
    appContainer: AppContainer,
    navController: NavHostController = rememberNavController()
) {
    // Check if user is logged in
    val currentUser by appContainer.authRepository.getCurrentUser().collectAsState(initial = null)
    val hasPin = appContainer.authUseCases.isPinEnabled()

    // Determine initial route
    val startRoute = when {
        currentUser == null -> Screen.Login.route
        hasPin -> Screen.PinLock.route
        else -> Screen.Dashboard.route
    }

    NavHost(
        navController = navController,
        startDestination = startRoute
    ) {
        // 1. Login Screen
        composable(Screen.Login.route) {
            val loginViewModel: LoginViewModel = viewModel(
                factory = ViewModelFactory { LoginViewModel(appContainer.authUseCases) }
            )
            LoginScreen(
                viewModel = loginViewModel,
                onNavigateToDashboard = {
                    navController.navigate(Screen.Dashboard.route) {
                        popUpTo(Screen.Login.route) { inclusive = true }
                    }
                },
                onNavigateToPinLock = {
                    navController.navigate(Screen.PinLock.route) {
                        popUpTo(Screen.Login.route) { inclusive = true }
                    }
                }
            )
        }

        // 2. PIN Lock Screen
        composable(Screen.PinLock.route) {
            PinScreen(
                authUseCases = appContainer.authUseCases,
                isSettingUp = false,
                onUnlockSuccess = {
                    navController.navigate(Screen.Dashboard.route) {
                        popUpTo(Screen.PinLock.route) { inclusive = true }
                    }
                }
            )
        }

        // 3. Main Container (Dashboard, List, Budget, Analytics, Settings)
        composable(Screen.Dashboard.route) {
            MainContainerScaffold(
                currentScreen = Screen.Dashboard,
                appContainer = appContainer,
                navController = navController
            )
        }

        composable(Screen.Expenses.route) {
            MainContainerScaffold(
                currentScreen = Screen.Expenses,
                appContainer = appContainer,
                navController = navController
            )
        }

        composable(Screen.Budgets.route) {
            MainContainerScaffold(
                currentScreen = Screen.Budgets,
                appContainer = appContainer,
                navController = navController
            )
        }

        composable(Screen.Analytics.route) {
            MainContainerScaffold(
                currentScreen = Screen.Analytics,
                appContainer = appContainer,
                navController = navController
            )
        }

        composable(Screen.Settings.route) {
            MainContainerScaffold(
                currentScreen = Screen.Settings,
                appContainer = appContainer,
                navController = navController
            )
        }

        // Add/Edit Expense
        composable(
            route = Screen.AddEditExpense.route,
            arguments = listOf(
                navArgument("expenseId") {
                    type = NavType.IntType
                    defaultValue = -1
                }
            )
        ) { backStackEntry ->
            val expenseIdArg = backStackEntry.arguments?.getInt("expenseId")
            val expenseId = if (expenseIdArg == -1) null else expenseIdArg
            
            val expenseViewModel: ExpenseViewModel = viewModel(
                factory = ViewModelFactory { ExpenseViewModel(appContainer.authUseCases, appContainer.expenseUseCases) }
            )
            
            AddEditExpenseScreen(
                expenseId = expenseId,
                viewModel = expenseViewModel,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        // Setup PIN lock navigation target
        composable("setup_pin") {
            PinScreen(
                authUseCases = appContainer.authUseCases,
                isSettingUp = true,
                onUnlockSuccess = {},
                onSetupSuccess = { navController.popBackStack() }
            )
        }

        // Recycle Bin
        composable(Screen.RecycleBin.route) {
            val recycleBinViewModel: RecycleBinViewModel = viewModel(
                factory = ViewModelFactory {
                    RecycleBinViewModel(
                        authUseCases = appContainer.authUseCases,
                        expenseUseCases = appContainer.expenseUseCases
                    )
                }
            )
            RecycleBinScreen(
                viewModel = recycleBinViewModel,
                onNavigateBack = { navController.popBackStack() }
            )
        }
    }
}

@Composable
fun MainContainerScaffold(
    currentScreen: Screen,
    appContainer: AppContainer,
    navController: NavHostController
) {
    val bottomNavigationItems = listOf(
        BottomNavItem("Dashboard", Screen.Dashboard.route, Icons.Default.Dashboard),
        BottomNavItem("Expenses", Screen.Expenses.route, Icons.Default.List),
        BottomNavItem("Budgets", Screen.Budgets.route, Icons.Default.Payment),
        BottomNavItem("Analytics", Screen.Analytics.route, Icons.Default.BarChart),
        BottomNavItem("Settings", Screen.Settings.route, Icons.Default.Settings)
    )

    Scaffold(
        bottomBar = {
            NavigationBar {
                val navBackStackEntry by navController.currentBackStackEntryAsState()
                val currentRoute = navBackStackEntry?.destination?.route

                bottomNavigationItems.forEach { item ->
                    NavigationBarItem(
                        icon = { Icon(item.icon, contentDescription = item.label) },
                        label = { Text(item.label) },
                        selected = currentRoute == item.route,
                        onClick = {
                            if (currentRoute != item.route) {
                                navController.navigate(item.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        }
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding)) {
            when (currentScreen) {
                Screen.Dashboard -> {
                    val dbViewModel: DashboardViewModel = viewModel(
                        factory = ViewModelFactory { DashboardViewModel(appContainer.authUseCases, appContainer.expenseUseCases, appContainer.budgetUseCases) }
                    )
                    DashboardScreen(
                        viewModel = dbViewModel,
                        onAddExpenseClick = { navController.navigate(Screen.AddEditExpense.createRoute()) },
                        onEditExpenseClick = { id -> navController.navigate(Screen.AddEditExpense.createRoute(id)) }
                    )
                }
                Screen.Expenses -> {
                    val expViewModel: ExpenseViewModel = viewModel(
                        factory = ViewModelFactory { ExpenseViewModel(appContainer.authUseCases, appContainer.expenseUseCases) }
                    )
                    ExpenseListScreen(
                        viewModel = expViewModel,
                        onAddExpenseClick = { navController.navigate(Screen.AddEditExpense.createRoute()) },
                        onEditExpenseClick = { id -> navController.navigate(Screen.AddEditExpense.createRoute(id)) }
                    )
                }
                Screen.Budgets -> {
                    val budViewModel: BudgetViewModel = viewModel(
                        factory = ViewModelFactory { BudgetViewModel(appContainer.authUseCases, appContainer.budgetUseCases, appContainer.expenseUseCases) }
                    )
                    BudgetScreen(viewModel = budViewModel)
                }
                Screen.Analytics -> {
                    val anViewModel: AnalyticsViewModel = viewModel(
                        factory = ViewModelFactory { AnalyticsViewModel(appContainer.authUseCases, appContainer.expenseUseCases) }
                    )
                    AnalyticsScreen(viewModel = anViewModel)
                }
                Screen.Settings -> {
                    val context = androidx.compose.ui.platform.LocalContext.current
                    val customSetViewModel: SettingsViewModel = viewModel(
                        factory = ViewModelFactory { SettingsViewModel(appContainer.authUseCases, appContainer.expenseUseCases, context.applicationContext) }
                    )
                    SettingsScreen(
                        viewModel = customSetViewModel,
                        onNavigateToLogin = {
                            navController.navigate(Screen.Login.route) {
                                popUpTo(0) { inclusive = true }
                            }
                        },
                        onSetupPinClick = { navController.navigate("setup_pin") },
                        onRecycleBinClick = { navController.navigate(Screen.RecycleBin.route) }
                    )
                }
                else -> {}
            }
        }
    }
}

data class BottomNavItem(
    val label: String,
    val route: String,
    val icon: ImageVector
)
