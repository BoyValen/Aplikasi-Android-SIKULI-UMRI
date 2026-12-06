package app.sikuli.umri.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "schedules")
data class ScheduleEntity(
    @PrimaryKey val id: String,
    val day: String,             // Sen, Sel, Rab, Kam, Jum, Sab, Min
    val courseName: String,      // Nama Mata Kuliah
    val timeRange: String,       // Waktu (misal: 08:00 - 10:30)
    val room: String,            // Ruangan (misal: Ruang 3.2)
    val lecturer: String,        // Dosen Pengampu
    val sks: Int = 3,
    val semester: Int = 5        // Semester (1 - 8)
)
