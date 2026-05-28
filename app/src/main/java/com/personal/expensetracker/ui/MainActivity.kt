package com.personal.expensetracker.ui

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.fragment.app.FragmentActivity
import com.personal.expensetracker.ExpenseApp
import com.personal.expensetracker.ui.navigation.NavGraph
import com.personal.expensetracker.ui.theme.ExpenseTrackerTheme

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        val appContainer = (application as ExpenseApp).appContainer
        
        setContent {
            ExpenseTrackerTheme {
                NavGraph(appContainer = appContainer)
            }
        }
    }
}
