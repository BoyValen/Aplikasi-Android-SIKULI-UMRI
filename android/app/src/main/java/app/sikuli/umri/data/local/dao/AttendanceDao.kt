package app.sikuli.umri.data.local.dao

import androidx.lifecycle.LiveData
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import app.sikuli.umri.data.local.entity.AttendanceEntity

@Dao
interface AttendanceDao {
    @Query("""
        SELECT * FROM attendances
        ORDER BY
            CASE status
                WHEN 'Buka' THEN 1
                WHEN 'Belum Mulai' THEN 2
                WHEN 'Hadir' THEN 3
                WHEN 'Izin' THEN 4
                WHEN 'Sakit' THEN 5
                ELSE 6
            END ASC,
            endTimeMillis DESC,
            sortOrder DESC,
            id DESC
    """)
    fun getAllAttendances(): LiveData<List<AttendanceEntity>>

    @Query("SELECT * FROM attendances ORDER BY endTimeMillis DESC, sortOrder DESC, id DESC")
    suspend fun getAttendancesSync(): List<AttendanceEntity>

    @Query("SELECT * FROM attendances WHERE status = 'Buka'")
    suspend fun getOpenAttendances(): List<AttendanceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAttendances(attendances: List<AttendanceEntity>)

    @Transaction
    suspend fun replaceAll(attendances: List<AttendanceEntity>) {
        deleteAll()
        if (attendances.isNotEmpty()) {
            insertAttendances(attendances)
        }
    }

    @Query("UPDATE attendances SET isNotified = 1 WHERE id = :id")
    suspend fun markAsNotified(id: String)

    @Query("DELETE FROM attendances")
    suspend fun deleteAll()
}
