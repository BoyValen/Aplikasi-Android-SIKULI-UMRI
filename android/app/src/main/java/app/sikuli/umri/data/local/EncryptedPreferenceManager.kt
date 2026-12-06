package app.sikuli.umri.data.local

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

class EncryptedPreferenceManager(context: Context) {

    private val prefs: SharedPreferences

    init {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()

        prefs = EncryptedSharedPreferences.create(
            context,
            "sikuli_secure_prefs",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    fun saveCredentials(nim: String, pass: String, userName: String = "") {
        prefs.edit()
            .putString(KEY_NIM, nim)
            .putString(KEY_PASSWORD, pass)
            .putString(KEY_USER_NAME, userName)
            .putBoolean(KEY_IS_LOGGED_IN, true)
            .apply()
    }

    fun clearCredentials() {
        prefs.edit()
            .remove(KEY_NIM)
            .remove(KEY_PASSWORD)
            .remove(KEY_USER_NAME)
            .putBoolean(KEY_IS_LOGGED_IN, false)
            .apply()
    }

    fun isLoggedIn(): Boolean = prefs.getBoolean(KEY_IS_LOGGED_IN, false)

    fun getNim(): String = prefs.getString(KEY_NIM, "") ?: ""

    fun getPassword(): String = prefs.getString(KEY_PASSWORD, "") ?: ""

    fun getUserName(): String = prefs.getString(KEY_USER_NAME, "") ?: ""

    fun saveUserName(name: String) {
        prefs.edit().putString(KEY_USER_NAME, name).apply()
    }

    // Pengaturan Notifikasi & Sync
    fun setAttendanceNotificationEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_NOTIF_ATTENDANCE, enabled).apply()
    }
    fun isAttendanceNotificationEnabled(): Boolean = prefs.getBoolean(KEY_NOTIF_ATTENDANCE, true)

    fun setNewTaskNotificationEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_NOTIF_NEW_TASK, enabled).apply()
    }
    fun isNewTaskNotificationEnabled(): Boolean = prefs.getBoolean(KEY_NOTIF_NEW_TASK, true)

    fun setDeadlineNotificationEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_NOTIF_DEADLINE, enabled).apply()
    }
    fun isDeadlineNotificationEnabled(): Boolean = prefs.getBoolean(KEY_NOTIF_DEADLINE, true)

    // Ambang batas jam peringatan deadline (contoh: 3 jam, 6 jam, 12 jam, 24 jam sebelum deadline)
    fun setDeadlineAlertHours(hours: Int) {
        prefs.edit().putInt(KEY_DEADLINE_ALERT_HOURS, hours).apply()
    }
    fun getDeadlineAlertHours(): Int = prefs.getInt(KEY_DEADLINE_ALERT_HOURS, 6)

    // Interval background sync (dalam menit: 15, 30, 60)
    fun setSyncIntervalMinutes(minutes: Int) {
        prefs.edit().putInt(KEY_SYNC_INTERVAL_MINUTES, minutes).apply()
    }
    fun getSyncIntervalMinutes(): Int = prefs.getInt(KEY_SYNC_INTERVAL_MINUTES, 15)

    companion object {
        private const val KEY_IS_LOGGED_IN = "is_logged_in"
        private const val KEY_NIM = "user_nim"
        private const val KEY_PASSWORD = "user_password"
        private const val KEY_USER_NAME = "user_name"
        private const val KEY_NOTIF_ATTENDANCE = "notif_attendance"
        private const val KEY_NOTIF_NEW_TASK = "notif_new_task"
        private const val KEY_NOTIF_DEADLINE = "notif_deadline"
        private const val KEY_DEADLINE_ALERT_HOURS = "deadline_alert_hours"
        private const val KEY_SYNC_INTERVAL_MINUTES = "sync_interval_minutes"
    }
}
