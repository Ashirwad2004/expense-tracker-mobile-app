package com.personal.expensetracker.data.database.daos

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.personal.expensetracker.data.database.entities.DeletedExpenseEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface DeletedExpenseDao {
    @Query("SELECT * FROM deleted_expenses WHERE userId = :userId ORDER BY deletedAt DESC")
    fun getDeletedExpenses(userId: String): Flow<List<DeletedExpenseEntity>>

    @Query("SELECT * FROM deleted_expenses WHERE id = :id LIMIT 1")
    suspend fun getDeletedExpenseById(id: Int): DeletedExpenseEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDeletedExpense(expense: DeletedExpenseEntity): Long

    @Delete
    suspend fun deleteDeletedExpense(expense: DeletedExpenseEntity)

    @Query("DELETE FROM deleted_expenses WHERE userId = :userId")
    suspend fun clearAllDeletedExpenses(userId: String)
}
