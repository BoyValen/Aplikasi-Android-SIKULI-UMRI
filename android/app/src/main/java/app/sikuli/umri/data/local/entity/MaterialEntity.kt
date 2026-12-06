package app.sikuli.umri.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "materials")
data class MaterialEntity(
    @PrimaryKey val id: String,
    val title: String,
    val courseName: String,
    val meetingNumber: Int,
    val category: String,          // "MATERI" atau "DISKUSI"
    val statusBadge: String = "Aktif",
    val description: String = "",
    val detailUrl: String = "",
    val attachmentUrl: String = "",
    val attachmentName: String = "",
    val scheduleText: String = ""
)
