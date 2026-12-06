package app.sikuli.umri

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import app.sikuli.umri.data.local.AppDatabase
import app.sikuli.umri.data.local.EncryptedPreferenceManager
import app.sikuli.umri.worker.SikuliSyncWorker
import java.util.concurrent.TimeUnit

class SikuliApplication : Application() {

    val database: AppDatabase by lazy { AppDatabase.getInstance(this) }
    val preferences: EncryptedPreferenceManager by lazy { EncryptedPreferenceManager(this) }

    override fun onCreate() {
        super.onCreate()
        instance = this
        createNotificationChannels()
        setupBackgroundSync()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java) ?: return

            val channelAttendance = NotificationChannel(
                CHANNEL_ATTENDANCE,
                "Pemberitahuan Absen",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notifikasi saat ada sesi presensi/absen dibuka oleh dosen"
            }

            val channelTasks = NotificationChannel(
                CHANNEL_TASKS,
                "Pemberitahuan Tugas Baru",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Notifikasi saat ada tugas baru dipublikasikan di SIKULI"
            }

            val channelDeadline = NotificationChannel(
                CHANNEL_DEADLINE,
                "Pemberitahuan Deadline Tugas",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Peringatan saat deadline tugas sudah semakin dekat"
            }

            manager.createNotificationChannel(channelAttendance)
            manager.createNotificationChannel(channelTasks)
            manager.createNotificationChannel(channelDeadline)
        }
    }

    fun setupBackgroundSync(intervalMinutes: Long = 15) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val syncWorkRequest = PeriodicWorkRequestBuilder<SikuliSyncWorker>(
            intervalMinutes.coerceAtLeast(15), TimeUnit.MINUTES
        )
            .setConstraints(constraints)
            .build()

        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            WORK_NAME_SYNC,
            ExistingPeriodicWorkPolicy.UPDATE,
            syncWorkRequest
        )
    }

    companion object {
        lateinit var instance: SikuliApplication
            private set

        const val CHANNEL_ATTENDANCE = "sikuli_attendance_channel"
        const val CHANNEL_TASKS = "sikuli_tasks_channel"
        const val CHANNEL_DEADLINE = "sikuli_deadline_channel"
        const val WORK_NAME_SYNC = "sikuli_background_sync_worker"
    }
}
