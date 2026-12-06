package app.sikuli.umri.data.local.dao

import androidx.lifecycle.LiveData
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import app.sikuli.umri.data.local.entity.TaskEntity

@Dao
interface TaskDao {
    @Query("""
        SELECT * FROM tasks
        ORDER BY
            isSubmitted ASC,
            CASE WHEN dueTimestampMillis > 0 THEN 0 ELSE 1 END ASC,
            dueTimestampMillis ASC,
            id DESC
    """)
    fun getAllTasks(): LiveData<List<TaskEntity>>

    @Query("SELECT * FROM tasks ORDER BY isSubmitted ASC, dueTimestampMillis ASC")
    suspend fun getTasksSync(): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE isSubmitted = 0")
    suspend fun getPendingTasks(): List<TaskEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTasks(tasks: List<TaskEntity>)

    @Transaction
    suspend fun replaceAll(tasks: List<TaskEntity>) {
        deleteAll()
        if (tasks.isNotEmpty()) {
            insertTasks(tasks)
        }
    }

    @Query("UPDATE tasks SET isSubmitted = :isSubmitted WHERE id = :id")
    suspend fun updateTaskStatus(id: String, isSubmitted: Boolean)

    @Query("UPDATE tasks SET isNewNotified = 1 WHERE id = :id")
    suspend fun markNewNotified(id: String)

    @Query("UPDATE tasks SET isDeadlineNotified = 1 WHERE id = :id")
    suspend fun markDeadlineNotified(id: String)

    @Query("UPDATE tasks SET isOverdueNotified = 1 WHERE id = :id")
    suspend fun markOverdueNotified(id: String)

    @Query("DELETE FROM tasks")
    suspend fun deleteAll()
}
