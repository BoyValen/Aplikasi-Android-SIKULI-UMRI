package app.sikuli.umri.data.local.dao

import androidx.lifecycle.LiveData
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import app.sikuli.umri.data.local.entity.GradeEntity

@Dao
interface GradeDao {
    @Query("SELECT * FROM grades ORDER BY courseName ASC, meetingInfo ASC, title ASC")
    fun getAllGrades(): LiveData<List<GradeEntity>>

    @Query("SELECT * FROM grades ORDER BY courseName ASC, meetingInfo ASC, title ASC")
    suspend fun getGradesSync(): List<GradeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGrades(grades: List<GradeEntity>)

    @Transaction
    suspend fun replaceAll(grades: List<GradeEntity>) {
        deleteAll()
        if (grades.isNotEmpty()) {
            insertGrades(grades)
        }
    }

    @Query("DELETE FROM grades")
    suspend fun deleteAll()
}
