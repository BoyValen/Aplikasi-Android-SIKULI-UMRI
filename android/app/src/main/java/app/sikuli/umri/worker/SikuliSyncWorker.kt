package app.sikuli.umri.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import app.sikuli.umri.SikuliApplication
import app.sikuli.umri.data.repository.SikuliRepository
import app.sikuli.umri.notification.NotificationHelper

class SikuliSyncWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as SikuliApplication
        val prefs = app.preferences
        val nim = prefs.getNim()
        val pass = prefs.getPassword()

        if (nim.isEmpty() || pass.isEmpty()) {
            return Result.success()
        }

        return try {
            val repository = SikuliRepository(app.database, prefs)
            if (!repository.refreshData()) {
                return Result.retry()
            }

            NotificationHelper.evaluateAndNotify(applicationContext, app.database, prefs)
            Result.success()
        } catch (e: Exception) {
            e.printStackTrace()
            Result.retry()
        }
    }
}
