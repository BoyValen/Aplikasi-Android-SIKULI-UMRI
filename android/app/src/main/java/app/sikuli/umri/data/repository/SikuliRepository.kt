package app.sikuli.umri.data.repository

import androidx.lifecycle.LiveData
import app.sikuli.umri.data.local.AppDatabase
import app.sikuli.umri.data.local.EncryptedPreferenceManager
import app.sikuli.umri.data.local.entity.AttendanceEntity
import app.sikuli.umri.data.local.entity.GradeEntity
import app.sikuli.umri.data.local.entity.MaterialEntity
import app.sikuli.umri.data.local.entity.ScheduleEntity
import app.sikuli.umri.data.local.entity.TaskEntity
import app.sikuli.umri.data.remote.SikuliScraper
import app.sikuli.umri.data.remote.SikuliScraper.toAttendanceEntity
import app.sikuli.umri.data.remote.SikuliSessionManager
import app.sikuli.umri.data.remote.TaskUploadResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File

class SikuliRepository(
    private val database: AppDatabase,
    private val preferences: EncryptedPreferenceManager,
    private val sessionManager: SikuliSessionManager = SikuliSessionManager()
) {

    val allSchedules: LiveData<List<ScheduleEntity>> = database.scheduleDao().getAllSchedules()
    val allAttendances: LiveData<List<AttendanceEntity>> = database.attendanceDao().getAllAttendances()
    val allTasks: LiveData<List<TaskEntity>> = database.taskDao().getAllTasks()
    val allMaterials: LiveData<List<MaterialEntity>> = database.materialDao().getAllMaterials()
    val allGrades: LiveData<List<GradeEntity>> = database.gradeDao().getAllGrades()

    private data class CrawledCourseData(
        val parsed: Boolean,
        val attendances: List<AttendanceEntity> = emptyList(),
        val tasks: List<TaskEntity> = emptyList(),
        val materials: List<MaterialEntity> = emptyList(),
        val grades: List<GradeEntity> = emptyList()
    )

    suspend fun login(nim: String, pass: String): Boolean = withContext(Dispatchers.IO) {
        val success = sessionManager.login(nim, pass)
        if (success) {
            preferences.saveCredentials(nim, pass)
            refreshData()
            return@withContext true
        }
        return@withContext false
    }

    suspend fun refreshData(): Boolean = withContext(Dispatchers.IO) {
        try {
            val nim = preferences.getNim()
            val pass = preferences.getPassword()

            if (nim.isEmpty() || pass.isEmpty()) {
                return@withContext false
            }

            var scheduleHtml = if (sessionManager.hasActiveSession()) {
                sessionManager.fetchHtml("mahasiswa/jadwal")
            } else {
                ""
            }
            if (scheduleHtml.isBlank() || SikuliScraper.isLoginPage(scheduleHtml)) {
                val loggedIn = sessionManager.login(nim, pass)
                if (!loggedIn) {
                    return@withContext false
                }
                scheduleHtml = sessionManager.fetchHtml("mahasiswa/jadwal")
            }
            if (scheduleHtml.isBlank() || SikuliScraper.isLoginPage(scheduleHtml)) {
                return@withContext false
            }

            val tahunAjaranList = SikuliScraper.extractTahunAjaranOptions(scheduleHtml)
            val liveSchedules = mutableListOf<ScheduleEntity>()
            var latestSemHtml = ""

            if (tahunAjaranList.isNotEmpty()) {
                tahunAjaranList.forEachIndexed { index, tahunAjaran ->
                    val semesterNumber = index + 1
                    val semHtml = sessionManager.fetchScheduleByTahunAjaran(tahunAjaran)
                    if (index == tahunAjaranList.lastIndex) {
                        latestSemHtml = semHtml
                    }
                    liveSchedules.addAll(
                        SikuliScraper.parseLiveSchedules(semHtml, semesterOverride = semesterNumber)
                    )
                }
            }

            if (liveSchedules.isEmpty()) {
                liveSchedules.addAll(SikuliScraper.parseLiveSchedules(scheduleHtml))
            }

            if (liveSchedules.isNotEmpty()) {
                database.scheduleDao().replaceAll(liveSchedules)
            }

            // 2. Crawl active semester courses -> kelola -> cek -> belajar + laporan capaian
            val activeScheduleHtml = when {
                SikuliScraper.extractCourseLinks(scheduleHtml).isNotEmpty() -> scheduleHtml
                SikuliScraper.extractCourseLinks(latestSemHtml).isNotEmpty() -> latestSemHtml
                else -> ""
            }
            val courseLinks = SikuliScraper.extractCourseLinks(activeScheduleHtml)

            if (courseLinks.isNotEmpty()) {
                val nowMillis = System.currentTimeMillis()
                val semaphore = Semaphore(5)
                val crawledAttendances = mutableListOf<AttendanceEntity>()
                val crawledTasks = mutableListOf<TaskEntity>()
                val crawledMaterials = mutableListOf<MaterialEntity>()
                val crawledGrades = mutableListOf<GradeEntity>()
                var anyCourseParsed = false

                coroutineScope {
                    val laporanDeferred = async {
                        semaphore.withPermit {
                            val laporanHtml = sessionManager.fetchHtml("mahasiswa/laporan/capaian")
                            SikuliScraper.parseLaporanCapaianGrades(laporanHtml)
                        }
                    }

                    val courseResults = courseLinks.map { course ->
                        async {
                            val kelolaHtml = semaphore.withPermit {
                                sessionManager.fetchHtml(course.kelolaUrl)
                            }
                            if (kelolaHtml.isBlank() || SikuliScraper.isLoginPage(kelolaHtml)) {
                                return@async CrawledCourseData(parsed = false)
                            }

                            val meetings = SikuliScraper.parseCourseMeetings(
                                kelolaHtml = kelolaHtml,
                                kelolaId = course.kelolaId,
                                courseName = course.courseName,
                                nowMillis = nowMillis
                            )
                            val attendances = meetings.map { it.toAttendanceEntity() }
                            val cpmkGrades = SikuliScraper.parseCourseCapaianGrades(
                                kelolaHtml = kelolaHtml,
                                kelolaId = course.kelolaId,
                                courseName = course.courseName
                            )

                            val meetingResults = meetings
                                .filter { it.cekUrl.isNotBlank() }
                                .map { meeting ->
                                    async {
                                        val cekHtml = semaphore.withPermit {
                                            sessionManager.fetchHtml(meeting.cekUrl)
                                        }
                                        val meetingGrades = SikuliScraper.parseMeetingGrades(
                                            cekHtml = cekHtml,
                                            kelolaId = course.kelolaId,
                                            courseName = course.courseName,
                                            minggu = meeting.minggu
                                        )
                                        val activities = SikuliScraper.parseMeetingTimelineActivities(
                                            cekHtml = cekHtml,
                                            minggu = meeting.minggu,
                                            batasEndMillis = meeting.endMillis
                                        )

                                        val tasksForMeeting = mutableListOf<TaskEntity>()
                                        val materialsForMeeting = mutableListOf<MaterialEntity>()
                                        val activityGrades = mutableListOf<GradeEntity>()

                                        val details = activities.map { activity ->
                                            async {
                                                val detailHtml = semaphore.withPermit {
                                                    sessionManager.fetchHtml(activity.belajarUrl)
                                                }
                                                activity to detailHtml
                                            }
                                        }.awaitAll()

                                        details.forEach { (activity, detailHtml) ->
                                            if (SikuliScraper.isTaskActivity(activity.activityType)) {
                                                val taskDetail = SikuliScraper.parseBelajarTaskDetail(detailHtml)
                                                tasksForMeeting.add(
                                                    SikuliScraper.buildTaskEntity(
                                                        kelolaId = course.kelolaId,
                                                        courseName = course.courseName,
                                                        activity = activity,
                                                        detail = taskDetail
                                                    )
                                                )
                                            } else if (SikuliScraper.isMaterialOrDiscussionActivity(activity.activityType)) {
                                                val matDetail = SikuliScraper.parseBelajarMaterialDetail(detailHtml)
                                                materialsForMeeting.add(
                                                    SikuliScraper.buildMaterialEntity(
                                                        kelolaId = course.kelolaId,
                                                        courseName = course.courseName,
                                                        activity = activity,
                                                        detail = matDetail
                                                    )
                                                )
                                            }

                                            SikuliScraper.parseBelajarGrade(
                                                belajarHtml = detailHtml,
                                                kelolaId = course.kelolaId,
                                                courseName = course.courseName,
                                                activity = activity
                                            )?.let { activityGrades.add(it) }
                                        }

                                        Triple(
                                            tasksForMeeting,
                                            materialsForMeeting,
                                            meetingGrades + activityGrades
                                        )
                                    }
                                }.awaitAll()

                            CrawledCourseData(
                                parsed = true,
                                attendances = attendances,
                                tasks = meetingResults.flatMap { it.first },
                                materials = meetingResults.flatMap { it.second },
                                grades = cpmkGrades + meetingResults.flatMap { it.third }
                            )
                        }
                    }.awaitAll()

                    val laporanGrades = laporanDeferred.await()

                    courseResults.forEach { result ->
                        if (result.parsed) {
                            anyCourseParsed = true
                            crawledAttendances.addAll(result.attendances)
                            crawledTasks.addAll(result.tasks)
                            crawledMaterials.addAll(result.materials)
                            crawledGrades.addAll(result.grades)
                        }
                    }

                    // Include laporan capaian grades if not already duplicated by course CPMK
                    val existingGradeKeys = crawledGrades
                        .map { "${it.courseName.lowercase()}|${it.title.lowercase()}" }
                        .toHashSet()
                    laporanGrades.forEach { lg ->
                        val key = "${lg.courseName.lowercase()}|${lg.title.lowercase()}"
                        if (existingGradeKeys.add(key)) {
                            crawledGrades.add(lg)
                        }
                    }
                }

                if (anyCourseParsed) {
                    val prevAttendances = database.attendanceDao().getAttendancesSync().associateBy { it.id }
                    val mergedAttendances = crawledAttendances.map { att ->
                        val prev = prevAttendances[att.id]
                        if (prev != null) att.copy(isNotified = prev.isNotified) else att
                    }
                    database.attendanceDao().replaceAll(mergedAttendances)

                    val prevTasks = database.taskDao().getTasksSync().associateBy { it.id }
                    val mergedTasks = crawledTasks.map { task ->
                        val prev = prevTasks[task.id]
                        if (prev != null) {
                            val sameDeadline = prev.dueTimestampMillis == task.dueTimestampMillis
                            task.copy(
                                isNewNotified = prev.isNewNotified,
                                isDeadlineNotified = if (sameDeadline) prev.isDeadlineNotified else false,
                                isOverdueNotified = if (sameDeadline) prev.isOverdueNotified else false
                            )
                        } else {
                            task
                        }
                    }
                    database.taskDao().replaceAll(mergedTasks)
                    database.materialDao().replaceAll(crawledMaterials)
                    database.gradeDao().replaceAll(crawledGrades)
                }
            }

            return@withContext true
        } catch (e: Exception) {
            e.printStackTrace()
            return@withContext false
        }
    }

    suspend fun toggleTaskStatus(taskId: String, currentStatus: Boolean) = withContext(Dispatchers.IO) {
        database.taskDao().updateTaskStatus(taskId, !currentStatus)
    }

    suspend fun uploadTaskFile(
        taskId: String,
        detailUrl: String,
        submissionUrl: String,
        file: File
    ): TaskUploadResult = withContext(Dispatchers.IO) {
        val nim = preferences.getNim()
        val pass = preferences.getPassword()
        if (nim.isNotEmpty() && pass.isNotEmpty()) {
            sessionManager.login(nim, pass)
        }

        val result = sessionManager.uploadTaskFile(detailUrl, submissionUrl, file)
        if (result.success) {
            database.taskDao().updateTaskStatus(taskId, true)
        }
        return@withContext result
    }

    suspend fun submitAttendance(attendance: AttendanceEntity): Boolean = withContext(Dispatchers.IO) {
        val url = attendance.actionUrl
        if (url.contains("/mahasiswa/jadwal/cek/")) {
            val nim = preferences.getNim()
            val pass = preferences.getPassword()
            if (nim.isNotEmpty() && pass.isNotEmpty()) {
                sessionManager.login(nim, pass)
            }

            val visited = sessionManager.visitAttendanceUrl(url)
            if (!visited) return@withContext false

            val kelolaId = url.substringAfter("/mahasiswa/jadwal/cek/").substringBefore("/")
            if (kelolaId.matches(Regex("^\\d+$"))) {
                val kelolaHtml = sessionManager.fetchHtml("mahasiswa/jadwal/kelola/$kelolaId")
                val refreshed = SikuliScraper.parseCourseMeetings(
                    kelolaHtml = kelolaHtml,
                    kelolaId = kelolaId,
                    courseName = attendance.courseName
                ).map { it.toAttendanceEntity() }

                val matched = refreshed.firstOrNull { it.id == attendance.id }
                if (matched != null) {
                    database.attendanceDao().insertAttendances(listOf(matched))
                    return@withContext matched.status.equals("Hadir", ignoreCase = true)
                }
            }
            return@withContext false
        } else {
            markAttendanceAsSubmitted(attendance.id)
            return@withContext true
        }
    }

    suspend fun markAttendanceAsSubmitted(attendanceId: String) = withContext(Dispatchers.IO) {
        val list = database.attendanceDao().getAttendancesSync().map {
            if (it.id == attendanceId) it.copy(status = "Hadir") else it
        }
        database.attendanceDao().insertAttendances(list)
    }

    suspend fun logout() = withContext(Dispatchers.IO) {
        preferences.clearCredentials()
        database.scheduleDao().deleteAll()
        database.attendanceDao().deleteAll()
        database.taskDao().deleteAll()
        database.materialDao().deleteAll()
        database.gradeDao().deleteAll()
    }
}
