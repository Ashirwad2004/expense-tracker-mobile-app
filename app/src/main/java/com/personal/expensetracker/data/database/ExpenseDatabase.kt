package com.personal.expensetracker.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.personal.expensetracker.data.database.daos.BudgetDao
import com.personal.expensetracker.data.database.daos.CategoryDao
import com.personal.expensetracker.data.database.daos.ExpenseDao
import com.personal.expensetracker.data.database.entities.BudgetEntity
import com.personal.expensetracker.data.database.entities.CategoryEntity
import com.personal.expensetracker.data.database.entities.ExpenseEntity
import com.personal.expensetracker.data.database.daos.DeletedExpenseDao
import com.personal.expensetracker.data.database.entities.DeletedExpenseEntity

@Database(
    entities = [ExpenseEntity::class, BudgetEntity::class, CategoryEntity::class, DeletedExpenseEntity::class],
    version = 3,
    exportSchema = false
)
abstract class ExpenseDatabase : RoomDatabase() {
    abstract val expenseDao: ExpenseDao
    abstract val budgetDao: BudgetDao
    abstract val categoryDao: CategoryDao
    abstract val deletedExpenseDao: DeletedExpenseDao

    companion object {
        @Volatile
        private var INSTANCE: ExpenseDatabase? = null

        fun getDatabase(context: Context): ExpenseDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    ExpenseDatabase::class.java,
                    "expense_tracker_db"
                )
                .fallbackToDestructiveMigration(true)
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
