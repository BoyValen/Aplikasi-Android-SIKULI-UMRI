package app.sikuli.umri.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "grades")
data class GradeEntity(
    @PrimaryKey val id: String,
    val title: String,
    val courseName: String,
    val meetingInfo: String,
    val scoreText: String,
    val statusText: String = "Sudah Dinilai",
    val sourceType: String = "TUGAS", // "TUGAS", "PERTEMUAN", "CPMK", "LAPORAN"
    val detailUrl: String = ""
)
