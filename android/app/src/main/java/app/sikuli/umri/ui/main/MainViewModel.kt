package app.sikuli.umri.ui.main

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MediatorLiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import app.sikuli.umri.SikuliApplication
import app.sikuli.umri.data.local.entity.AttendanceEntity
import app.sikuli.umri.data.local.entity.GradeEntity
import app.sikuli.umri.data.local.entity.MaterialEntity
import app.sikuli.umri.data.local.entity.ScheduleEntity
import app.sikuli.umri.data.local.entity.TaskEntity
import app.sikuli.umri.data.repository.SikuliRepository
import app.sikuli.umri.notification.NotificationHelper
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as SikuliApplication
    val repository = SikuliRepository(app.database, app.preferences)

    private val rawSchedules: LiveData<List<ScheduleEntity>> = repository.allSchedules
    val attendances: LiveData<List<AttendanceEntity>> = repository.allAttendances
    val tasks: LiveData<List<TaskEntity>> = repository.allTasks
    val materials: LiveData<List<MaterialEntity>> = repository.allMaterials
    val grades: LiveData<List<GradeEntity>> = repository.allGrades

    private val _selectedSemester = MutableLiveData<Int>(5) // Default: Semester 5 (semester yang sedang dijalankan saat ini)
    val selectedSemester: LiveData<Int> = _selectedSemester

    val schedules = MediatorLiveData<List<ScheduleEntity>>().apply {
        addSource(rawSchedules) { list ->
            value = filterSchedules(list, _selectedSemester.value ?: 5)
        }
        addSource(_selectedSemester) { sem ->
            value = filterSchedules(rawSchedules.value.orEmpty(), sem)
        }
    }

    private fun filterSchedules(list: List<ScheduleEntity>, semester: Int): List<ScheduleEntity> {
        if (semester <= 0) return list
        return list.filter { it.semester == semester }
    }

    fun setSelectedSemester(semester: Int) {
        _selectedSemester.value = semester
    }

    private val _isRefreshing = MutableLiveData<Boolean>()
    val isRefreshing: LiveData<Boolean> = _isRefreshing

    private val _toastMessage = MutableLiveData<String>()
    val toastMessage: LiveData<String> = _toastMessage

    init {
        refreshAllData()
    }

    fun refreshAllData() {
        viewModelScope.launch {
            _isRefreshing.value = true
            val success = repository.refreshData()
            if (success) {
                NotificationHelper.evaluateAndNotify(app.applicationContext, app.database, app.preferences)
                _toastMessage.value = "Data SIKULI berhasil disinkronkan."
            } else {
                _toastMessage.value = "Menampilkan data lokal/cache."
            }
            _isRefreshing.value = false
        }
    }

    fun toggleTaskStatus(task: TaskEntity) {
        viewModelScope.launch {
            repository.toggleTaskStatus(task.id, task.isSubmitted)
            _toastMessage.value = if (task.isSubmitted) "Status tugas dibatalkan." else "Tugas ditandai selesai!"
        }
    }

    fun doAbsen(attendance: AttendanceEntity) {
        viewModelScope.launch {
            val recorded = repository.submitAttendance(attendance)
            _toastMessage.value = if (recorded) {
                "Presensi ${attendance.courseName} (${attendance.meetingNumber}) berhasil dicatat!"
            } else {
                "Belum tercatat hadir. Pastikan masih dalam batas waktu absensi."
            }
        }
    }

    fun logout() {
        viewModelScope.launch {
            repository.logout()
        }
    }
}
