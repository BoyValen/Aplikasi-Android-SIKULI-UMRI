package app.sikuli.umri.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "attendances")
data class AttendanceEntity(
    @PrimaryKey val id: String,
    val courseName: String,
    val meetingNumber: String,    // Pertemuan Ke-X
    val dateText: String,         // Tanggal / Batas Absensi
    val status: String,           // "Buka", "Belum Mulai", "Tutup", "Hadir", "Izin", "Sakit"
    val actionUrl: String = "",   // Link halaman pertemuan (/mahasiswa/jadwal/cek/...)
    val isNotified: Boolean = false,
    val startTimeMillis: Long = 0L,
    val endTimeMillis: Long = 0L,
    val sortOrder: Int = 0
)
