package app.sikuli.umri.notification

import android.Manifest
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import app.sikuli.umri.R
import app.sikuli.umri.SikuliApplication
import app.sikuli.umri.data.local.AppDatabase
import app.sikuli.umri.data.local.EncryptedPreferenceManager
import app.sikuli.umri.ui.main.MainActivity

object NotificationHelper {

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    suspend fun evaluateAndNotify(
        context: Context,
        database: AppDatabase,
        prefs: EncryptedPreferenceManager
    ) {
        if (!hasNotificationPermission(context)) return

        if (prefs.isAttendanceNotificationEnabled()) {
            val openAttendances = database.attendanceDao().getOpenAttendances()
            openAttendances.forEach { att ->
                if (!att.isNotified) {
                    showAttendanceNotification(
                        context = context,
                        courseName = att.courseName,
                        meetingNumber = att.meetingNumber,
                        uniqueKey = att.id
                    )
                    database.attendanceDao().markAsNotified(att.id)
                }
            }
        }

        val pendingTasks = database.taskDao().getPendingTasks()
        val now = System.currentTimeMillis()
        val alertThresholdMillis = prefs.getDeadlineAlertHours() * 3600_000L

        pendingTasks.forEach { task ->
            val hasDeadline = task.dueTimestampMillis > 0L
            val timeRemaining = task.dueTimestampMillis - now

            when {
                hasDeadline && now >= task.dueTimestampMillis -> {
                    if (prefs.isDeadlineNotificationEnabled() && !task.isOverdueNotified) {
                        val overdueMillis = now - task.dueTimestampMillis
                        val overdueText = when {
                            overdueMillis < 3600_000L -> "Sudah masuk deadline (${(overdueMillis / 60_000L).coerceAtLeast(1)} menit lalu)"
                            overdueMillis < 86400_000L -> "Sudah lewat ${overdueMillis / 3600_000L} jam (${task.dueText})"
                            else -> "Batas waktu: ${task.dueText}"
                        }
                        showDeadlineReachedNotification(
                            context = context,
                            taskTitle = task.title,
                            subject = task.subject,
                            deadlineStatusText = overdueText,
                            uniqueKey = task.id
                        )
                        database.taskDao().markOverdueNotified(task.id)
                        if (!task.isNewNotified) {
                            database.taskDao().markNewNotified(task.id)
                        }
                    }
                }

                hasDeadline && timeRemaining in 1..alertThresholdMillis -> {
                    if (prefs.isDeadlineNotificationEnabled() && !task.isDeadlineNotified) {
                        val remainingText = if (timeRemaining < 3600_000L) {
                            "Deadline ${(timeRemaining / 60_000L).coerceAtLeast(1)} menit lagi"
                        } else {
                            "Deadline ${(timeRemaining / 3600_000L).coerceAtLeast(1)} jam lagi"
                        }
                        showDeadlineWarningNotification(
                            context = context,
                            taskTitle = task.title,
                            subject = task.subject,
                            hoursRemainingText = remainingText,
                            uniqueKey = task.id
                        )
                        database.taskDao().markDeadlineNotified(task.id)
                        if (!task.isNewNotified) {
                            database.taskDao().markNewNotified(task.id)
                        }
                    }
                }

                else -> {
                    if (prefs.isNewTaskNotificationEnabled() && !task.isNewNotified) {
                        showNewTaskNotification(
                            context = context,
                            taskTitle = task.title,
                            subject = task.subject,
                            dueText = task.dueText,
                            uniqueKey = task.id
                        )
                        database.taskDao().markNewNotified(task.id)
                    }
                }
            }
        }
    }

    fun showAttendanceNotification(
        context: Context,
        courseName: String,
        meetingNumber: String,
        uniqueKey: String = "${courseName}_$meetingNumber"
    ) {
        if (!hasNotificationPermission(context)) return
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("EXTRA_TARGET_TAB", 1)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            101,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, SikuliApplication.CHANNEL_ATTENDANCE)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("📢 Absen SIKULI Dibuka!")
            .setContentText("Presensi $meetingNumber untuk $courseName sedang dibuka. Klik untuk absen!")
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("Presensi $meetingNumber untuk mata kuliah $courseName sedang dibuka di portal SIKULI UMRI. Segera lakukan presensi sebelum batas absensi berakhir.")
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(1001 + (uniqueKey.hashCode() and 0x0FFF_FFFF), notification)
    }

    fun showNewTaskNotification(
        context: Context,
        taskTitle: String,
        subject: String,
        dueText: String,
        uniqueKey: String = "${subject}_$taskTitle"
    ) {
        if (!hasNotificationPermission(context)) return
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("EXTRA_TARGET_TAB", 2)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            102,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, SikuliApplication.CHANNEL_TASKS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("📌 Tugas Belum Dikumpulkan!")
            .setContentText("$taskTitle ($subject) — $dueText")
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("Tugas '$taskTitle' pada mata kuliah $subject belum dikumpulkan di SIKULI. Info batas waktu: $dueText.")
            )
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(2001 + (uniqueKey.hashCode() and 0x0FFF_FFFF), notification)
    }

    fun showDeadlineWarningNotification(
        context: Context,
        taskTitle: String,
        subject: String,
        hoursRemainingText: String,
        uniqueKey: String = "${subject}_$taskTitle"
    ) {
        if (!hasNotificationPermission(context)) return
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("EXTRA_TARGET_TAB", 2)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            103,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, SikuliApplication.CHANNEL_DEADLINE)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("⏰ Peringatan Deadline Tugas!")
            .setContentText("Tugas '$taskTitle' ($subject) belum dikumpulkan! ($hoursRemainingText)")
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("Peringatan! Tugas '$taskTitle' pada mata kuliah $subject belum dikumpulkan. Waktu yang tersisa: $hoursRemainingText. Segera unggah tugas Anda.")
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(3001 + (uniqueKey.hashCode() and 0x0FFF_FFFF), notification)
    }

    fun showDeadlineReachedNotification(
        context: Context,
        taskTitle: String,
        subject: String,
        deadlineStatusText: String,
        uniqueKey: String = "${subject}_$taskTitle"
    ) {
        if (!hasNotificationPermission(context)) return
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("EXTRA_TARGET_TAB", 2)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            104,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, SikuliApplication.CHANNEL_DEADLINE)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("🚨 Tugas Sudah Masuk Deadline!")
            .setContentText("'$taskTitle' ($subject) belum dikumpulkan — $deadlineStatusText")
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("Segera periksa! Tugas '$taskTitle' pada mata kuliah $subject belum dikumpulkan dan sudah masuk/melewati batas waktu ($deadlineStatusText).")
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(4001 + (uniqueKey.hashCode() and 0x0FFF_FFFF), notification)
    }
}
