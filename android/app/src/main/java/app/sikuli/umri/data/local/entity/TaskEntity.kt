package app.sikuli.umri.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "tasks")
data class TaskEntity(
    @PrimaryKey val id: String,
    val title: String,            // Judul Tugas
    val subject: String,          // Nama Mata Kuliah
    val initials: String = "TG",  // Inisial badge
    val dueText: String,          // Teks deadline / status aktif
    val dueTimestampMillis: Long, // Epoch timestamp deadline (0 jika tidak ada batas waktu eksplisit)
    val isSubmitted: Boolean,     // Status pengumpulan
    val submissionUrl: String = "",
    val detailUrl: String = "",
    val activityType: String = "TUGAS",
    val isNewNotified: Boolean = false,
    val isDeadlineNotified: Boolean = false,
    val isOverdueNotified: Boolean = false
)
