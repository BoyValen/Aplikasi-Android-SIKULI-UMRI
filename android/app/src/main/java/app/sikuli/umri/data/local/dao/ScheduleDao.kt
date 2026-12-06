package app.sikuli.umri.data.local.dao

import androidx.lifecycle.LiveData
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import app.sikuli.umri.data.local.entity.ScheduleEntity

@Dao
interface ScheduleDao {
    @Query("""
        SELECT * FROM schedules 
        ORDER BY semester ASC, 
        CASE day 
            WHEN 'Senin' THEN 1 
            WHEN 'Selasa' THEN 2 
            WHEN 'Rabu' THEN 3 
            WHEN 'Kamis' THEN 4 
            WHEN 'Jumat' THEN 5 
            WHEN 'Sabtu' THEN 6 
            WHEN 'Minggu' THEN 7 
            ELSE 8 
        END ASC,
        timeRange ASC
    """)
    fun getAllSchedules(): LiveData<List<ScheduleEntity>>

    @Query("SELECT * FROM schedules WHERE semester = :semester ORDER BY CASE day WHEN 'Senin' THEN 1 WHEN 'Selasa' THEN 2 WHEN 'Rabu' THEN 3 WHEN 'Kamis' THEN 4 WHEN 'Jumat' THEN 5 WHEN 'Sabtu' THEN 6 WHEN 'Minggu' THEN 7 ELSE 8 END ASC, timeRange ASC")
    fun getSchedulesBySemester(semester: Int): LiveData<List<ScheduleEntity>>

    @Query("SELECT * FROM schedules ORDER BY semester ASC, day ASC")
    suspend fun getSchedulesSync(): List<ScheduleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSchedules(schedules: List<ScheduleEntity>)

    @Transaction
    suspend fun replaceAll(schedules: List<ScheduleEntity>) {
        deleteAll()
        insertSchedules(schedules)
    }

    @Query("DELETE FROM schedules")
    suspend fun deleteAll()
}
