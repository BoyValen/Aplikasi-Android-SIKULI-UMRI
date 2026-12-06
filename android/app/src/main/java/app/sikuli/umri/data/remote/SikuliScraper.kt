package app.sikuli.umri.data.remote

import app.sikuli.umri.data.local.entity.AttendanceEntity
import app.sikuli.umri.data.local.entity.GradeEntity
import app.sikuli.umri.data.local.entity.MaterialEntity
import app.sikuli.umri.data.local.entity.ScheduleEntity
import app.sikuli.umri.data.local.entity.TaskEntity
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

data class CourseNavInfo(
    val kelolaId: String,
    val courseName: String,
    val kelolaUrl: String
)

data class CourseMeetingInfo(
    val kelolaId: String,
    val courseName: String,
    val minggu: Int,
    val meetingMode: String,
    val topic: String,
    val batasText: String,
    val startMillis: Long,
    val endMillis: Long,
    val dataAbsensi: String,
    val rekamAbsensi: String,
    val status: String,
    val cekUrl: String,
    val isTerlaksana: Boolean
)

data class MeetingActivityItem(
    val itemId: String,
    val activityType: String,
    val title: String,
    val statusBadge: String,
    val description: String,
    val belajarUrl: String,
    val meetingWeek: Int,
    val meetingScheduleText: String,
    val dueTimestampMillis: Long
)

data class BelajarTaskDetail(
    val title: String,
    val instruction: String,
    val isSubmitted: Boolean,
    val submissionActionUrl: String,
    val hiddenFields: Map<String, String>,
    val hasSubmissionForm: Boolean,
    val previousAnswerText: String
)

data class BelajarMaterialDetail(
    val title: String,
    val description: String,
    val attachmentUrl: String,
    val attachmentName: String
)

object SikuliScraper {

    fun extractCsrfToken(html: String): String {
        val doc = Jsoup.parse(html)
        val input = doc.selectFirst("input[name=_token], input[name=csrf_token]")
        return input?.attr("value") ?: ""
    }

    fun extractUserName(html: String): String {
        val doc = Jsoup.parse(html)
        val nameEl = doc.selectFirst(".user-name, .profile-name, .welcome-text, h4, h5")
        return nameEl?.text()?.trim() ?: ""
    }

    fun extractTahunAjaranOptions(html: String): List<String> {
        if (html.isBlank()) return emptyList()
        return try {
            val doc = Jsoup.parse(html)
            doc.select("select#tahun_ajaran option[value], select[name=tahun_ajaran] option[value]")
                .map { it.attr("value").trim() }
                .filter { it.matches(Regex("^\\d{4,6}$")) }
                .distinct()
                .sorted()
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }

    fun parseSchedules(html: String, semesterOverride: Int? = null): List<ScheduleEntity> {
        val list = parseLiveSchedules(html, semesterOverride)
        return if (list.isNotEmpty()) list else getDemoSchedules()
    }

    fun parseLiveSchedules(html: String, semesterOverride: Int? = null): List<ScheduleEntity> {
        val list = mutableListOf<ScheduleEntity>()
        if (html.isBlank()) return emptyList()

        try {
            val wrappedHtml = if (!html.contains("<table", true) && html.contains("<tr", true)) {
                "<table><tbody>$html</tbody></table>"
            } else {
                html
            }
            val doc = Jsoup.parse(wrappedHtml)
            if (doc.selectFirst("input[name=password], form[action*=auth]") != null) {
                return emptyList()
            }

            val rows = doc.select("#isi_data table tbody tr, table.table tbody tr, table tbody tr, table tr")

            rows.forEachIndexed { index, row ->
                val textAll = row.text().trim()
                if (textAll.isBlank() ||
                    textAll.contains("KRS", true) ||
                    textAll.contains("KAPRODI", true) ||
                    textAll.contains("Dosen PA", true) ||
                    textAll.startsWith("PERTEMUAN :", true) ||
                    textAll.startsWith("[1]", true) ||
                    textAll.contains("BATAS ABSENSI :", true) ||
                    textAll.contains("REKAM ABSENSI :", true) ||
                    textAll.startsWith("[DISKUSI]", true) ||
                    textAll.startsWith("[TUGAS]", true) ||
                    textAll.startsWith("[MATERI]", true) ||
                    textAll.equals("Sudah Menjawab", true)
                ) {
                    return@forEachIndexed
                }

                // 1. Format resmi SIKULI UMRI (/mahasiswa/jadwal & /mahasiswa/home)
                val kelolaLink = row.selectFirst("a[href*=/mahasiswa/jadwal/kelola/]")
                val hasSikuliLabels = textAll.contains("Dosen Pengampu", true) ||
                    textAll.contains("Dosen :", true) ||
                    textAll.contains("Ruangan :", true) ||
                    textAll.contains("Detail :", true)

                if (kelolaLink != null || hasSikuliLabels) {
                    val cols = row.select("td")
                    val infoCol = kelolaLink?.closest("td")
                        ?: cols.firstOrNull { td ->
                            val t = td.text()
                            t.contains("Dosen", true) ||
                                t.contains("Ruangan :", true) ||
                                t.contains("Detail :", true)
                        }
                        ?: cols.getOrNull(1)
                        ?: row

                    val courseEl = kelolaLink
                        ?: infoCol.selectFirst("a.font-size-lg, b, strong")
                        ?: infoCol.select("a").firstOrNull { a ->
                            val parentText = a.parent()?.text().orEmpty()
                            !parentText.contains("Detail", true) &&
                                !parentText.contains("Ruangan", true) &&
                                !parentText.contains("Dosen", true)
                        }
                    val courseName = courseEl?.text()?.trim().orEmpty()

                    if (courseName.isNotEmpty() && !courseName.equals("Mata Kuliah", true)) {
                        var room = ""
                        var day = ""
                        var time = ""
                        var lecturer = ""
                        var detailSemester: Int? = null

                        infoCol.select("div").forEach { div ->
                            // Skip outer wrapper divs that contain nested labeled divs
                            val hasNestedDiv = div.select("> div").isNotEmpty()
                            if (hasNestedDiv) return@forEach

                            val labelSpan = div.selectFirst("span.font-weight-bolder, span")?.text()?.trim().orEmpty()
                            val divText = div.text().replace(Regex("\\s+"), " ").trim()

                            when {
                                labelSpan.contains("Ruangan", ignoreCase = true) ||
                                    divText.startsWith("Ruangan", ignoreCase = true) -> {
                                    room = divText.substringAfter(":", "")
                                        .replace("[", "")
                                        .replace("]", "")
                                        .trim()
                                }
                                labelSpan.contains("Detail", ignoreCase = true) ||
                                    divText.startsWith("Detail", ignoreCase = true) -> {
                                    val bracketContent = Regex("\\[([^\\]]+)]").find(divText)?.groupValues?.getOrNull(1).orEmpty()
                                    val semMatch = Regex("^\\s*(\\d+)").find(bracketContent)
                                    detailSemester = semMatch?.groupValues?.getOrNull(1)?.toIntOrNull()
                                        ?.takeIf { it in 1..8 }
                                    if (room.isBlank() && bracketContent.isNotBlank()) {
                                        room = "Kelas $bracketContent"
                                    }

                                    val dayTimeText = div.selectFirst("a")?.text()?.trim()
                                        ?: divText.substringAfter("]", "").trim()
                                    if (dayTimeText.contains("|")) {
                                        val parts = dayTimeText.split("|", limit = 2)
                                        day = parts[0].trim()
                                        time = parts.getOrNull(1)?.trim()
                                            ?.replace(Regex("\\s*-\\s*"), " - ")
                                            .orEmpty()
                                    }
                                }
                                labelSpan.contains("Dosen", ignoreCase = true) ||
                                    divText.startsWith("Dosen", ignoreCase = true) -> {
                                    val linkLecturers = div.select("a")
                                        .map { it.text().replace(Regex("\\s+"), " ").trim() }
                                        .filter {
                                            it.isNotBlank() &&
                                                !it.startsWith("Dosen", ignoreCase = true) &&
                                                it != "-"
                                        }
                                        .distinct()
                                    lecturer = if (linkLecturers.isNotEmpty()) {
                                        linkLecturers.joinToString(", ")
                                    } else {
                                        divText.substringAfter(":", "").trim()
                                    }
                                }
                            }
                        }

                        val semester = semesterOverride ?: detailSemester ?: 5
                        val kelolaId = kelolaLink?.attr("href")
                            ?.substringAfterLast("/")
                            ?.takeIf { it.isNotBlank() }

                        list.add(
                            ScheduleEntity(
                                id = "sch_live_${semester}_${kelolaId ?: courseName.hashCode()}",
                                day = day.ifEmpty { "Senin" },
                                courseName = courseName,
                                timeRange = time.ifEmpty { "-" },
                                room = room.ifEmpty { "-" },
                                lecturer = lecturer.ifEmpty { "Dosen UMRI" },
                                sks = 3,
                                semester = semester
                            )
                        )
                    }
                    return@forEachIndexed
                }

                // 2. Fallback parser tabel multi-kolom generik
                val cols = row.select("td")
                if (cols.size >= 3) {
                    var day = "Senin"
                    var course = ""
                    var time = "-"
                    var room = "-"
                    var lecturer = ""
                    var semester = semesterOverride ?: 5

                    cols.forEach { col ->
                        val text = col.text().trim()
                        val upper = text.uppercase()

                        when {
                            upper == "AKTIF" || upper == "SELESAI" || upper == "HADIR" || upper == "BUKA" || upper == "TUTUP" -> {}

                            text.matches(Regex("(?i).*\\b(Senin|Selasa|Rabu|Kamis|Jumat|Sabtu|Minggu)\\b.*")) -> {
                                day = text
                            }
                            text.contains(":") && (text.contains("-") || text.contains("s.d") || text.contains("–")) -> {
                                time = text
                            }
                            text.matches(Regex("(?i).*\\b(RA|GTC|RM|GR|Lab|Ruang|Auditorium|Kelas|5-A)\\b.*")) -> {
                                room = text
                            }
                            text.matches(Regex("(?i).*\\b(M\\.Kom|M\\.T|MT|M\\.Sc|M\\.Eng|Dr|Drs|Prof|M\\.Pd|M\\.Si|S\\.T|S\\.Kom|S\\.Si|S\\.E|M\\.M|M\\.Ag|S\\.Pd|Ph\\.?D|M\\.Cs|M\\.Hum|Lc)\\b.*")) -> {
                                lecturer = text
                            }
                            text.matches(Regex("(?i).*semester\\s*\\d+.*")) -> {
                                if (semesterOverride == null) {
                                    val semNum = text.filter { it.isDigit() }.toIntOrNull()
                                    if (semNum != null && semNum in 1..8) semester = semNum
                                }
                            }
                            text.length > 4 && !text.matches(Regex("^\\d+$")) -> {
                                if (course.isEmpty() && !text.contains("Mata Kuliah", true) && !text.contains("No", true)) {
                                    course = text
                                } else if (lecturer.isEmpty() && text.contains(",")) {
                                    lecturer = text
                                }
                            }
                        }
                    }

                    if (course.isEmpty()) {
                        course = cols.firstOrNull {
                            val t = it.text().trim()
                            val u = t.uppercase()
                            t.length > 3 && u != "AKTIF" && !t.contains(":") && !t.matches(Regex("\\d+"))
                        }?.text()?.trim() ?: ""
                    }

                    if (course.isNotEmpty() && !course.equals("Mata Kuliah", true) && !course.equals("No", true) && !course.uppercase().equals("AKTIF")) {
                        list.add(
                            ScheduleEntity(
                                id = "sch_smart_${semester}_${index}_${course.hashCode()}",
                                day = day.ifEmpty { "Senin" },
                                courseName = course,
                                timeRange = time,
                                room = room,
                                lecturer = lecturer.ifEmpty { "Dosen UMRI" },
                                sks = 3,
                                semester = semester
                            )
                        )
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        return list
    }

    fun isLoginPage(html: String): Boolean {
        if (html.isBlank()) return true
        return try {
            val doc = Jsoup.parse(html)
            doc.selectFirst("input[name=password], form[action*=auth]") != null
        } catch (_: Exception) {
            false
        }
    }

    fun normalizeUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) return ""
        return when {
            trimmed.startsWith("http://") || trimmed.startsWith("https://") -> trimmed
            trimmed.startsWith("/") -> "${SikuliSessionManager.BASE_URL}$trimmed"
            else -> "${SikuliSessionManager.BASE_URL}/$trimmed"
        }
    }

    fun extractCourseLinks(scheduleHtml: String): List<CourseNavInfo> {
        if (scheduleHtml.isBlank() || isLoginPage(scheduleHtml)) return emptyList()
        return try {
            val doc = Jsoup.parse(scheduleHtml)
            val seenIds = HashSet<String>()
            val courses = mutableListOf<CourseNavInfo>()

            doc.select("a[href*=/mahasiswa/jadwal/kelola/]").forEach { link ->
                val rawHref = link.attr("href")
                if (rawHref.contains("#")) return@forEach
                val fullUrl = normalizeUrl(rawHref).substringBefore("#").substringBefore("?")
                val kelolaId = fullUrl.trimEnd('/').substringAfterLast("/")
                val courseName = link.text().trim()
                if (kelolaId.matches(Regex("^\\d+$")) &&
                    courseName.isNotBlank() &&
                    !courseName.equals("Mata Kuliah", ignoreCase = true) &&
                    seenIds.add(kelolaId)
                ) {
                    courses.add(
                        CourseNavInfo(
                            kelolaId = kelolaId,
                            courseName = courseName,
                            kelolaUrl = fullUrl
                        )
                    )
                }
            }
            courses
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }

    fun parseCourseMeetings(
        kelolaHtml: String,
        kelolaId: String,
        courseName: String,
        nowMillis: Long = System.currentTimeMillis()
    ): List<CourseMeetingInfo> {
        if (kelolaHtml.isBlank() || isLoginPage(kelolaHtml)) return emptyList()
        return try {
            val doc = Jsoup.parse(kelolaHtml)
            val rows = doc.select("#kt_user_edit_tab_1 table tbody tr")
                .ifEmpty { doc.select("table.table tbody tr") }

            val results = mutableListOf<CourseMeetingInfo>()
            val weekRegex = Regex("Minggu\\s*:\\s*(\\d+)", RegexOption.IGNORE_CASE)

            rows.forEach { row ->
                val rowText = row.text().trim()
                val weekMatch = weekRegex.find(rowText) ?: return@forEach
                val minggu = weekMatch.groupValues[1].toIntOrNull() ?: return@forEach
                val isTerlaksana = rowText.contains("TERLAKSANA", ignoreCase = true)

                val infoCol = row.selectFirst("td") ?: row
                var meetingMode = ""
                var topic = ""
                var batasText = ""
                var dataAbsensi = ""
                var rekamAbsensi = ""

                infoCol.select("div").forEach { div ->
                    val label = div.selectFirst("span.font-weight-bolder, span")?.text()?.trim().orEmpty()
                    val fullDivText = div.text().replace(Regex("\\s+"), " ").trim()
                    val valueText = if (fullDivText.contains(":")) {
                        fullDivText.substringAfter(":").trim()
                    } else {
                        fullDivText
                    }

                    when {
                        label.contains("Jenis", ignoreCase = true) -> {
                            val modeMatch = Regex("\\[([^\\]]+)\\]").find(valueText)
                            val rawMode = modeMatch?.groupValues?.getOrNull(1)?.trim().orEmpty()
                            meetingMode = if (rawMode == "-" || rawMode.isBlank()) "" else rawMode.uppercase(Locale.ROOT)
                        }
                        label.contains("Bahan Kajian", ignoreCase = true) -> {
                            topic = valueText
                        }
                        label.contains("Batas Absensi", ignoreCase = true) -> {
                            batasText = valueText
                        }
                        label.contains("Data Absensi", ignoreCase = true) -> {
                            dataAbsensi = valueText
                        }
                        label.contains("Rekam Absensi", ignoreCase = true) -> {
                            rekamAbsensi = valueText
                        }
                    }
                }

                val cekHref = row.selectFirst("a[href*=/mahasiswa/jadwal/cek/]")?.attr("href").orEmpty()
                val cekUrl = if (cekHref.isNotBlank()) normalizeUrl(cekHref) else ""

                val (startMillis, endMillis) = parseBatasAbsensiRange(batasText)
                val dataLower = dataAbsensi.lowercase(Locale.ROOT)
                val hasRecordedData = dataLower.contains("hadir") ||
                    dataLower.contains("izin") ||
                    dataLower.contains("sakit") ||
                    dataLower.contains("ditemukan")

                val status = when {
                    dataLower.contains("hadir") -> "Hadir"
                    dataLower.contains("izin") -> "Izin"
                    dataLower.contains("sakit") -> "Sakit"
                    dataLower.contains("alpha") || dataLower.contains("alpa") -> "Tutup"
                    dataLower.contains("ditemukan") -> {
                        val bracket = Regex("\\[([^\\]]+)\\]").find(dataAbsensi)?.groupValues?.getOrNull(1)?.trim()
                        bracket?.replaceFirstChar { it.uppercase() } ?: "Hadir"
                    }
                    startMillis > 0L && endMillis > 0L -> {
                        when {
                            nowMillis < startMillis -> "Belum Mulai"
                            nowMillis in startMillis..endMillis -> "Buka"
                            else -> "Tutup"
                        }
                    }
                    isTerlaksana -> "Tutup"
                    else -> "Belum Mulai"
                }

                // Skip future empty placeholder weeks that have neither schedule window, link, nor attendance record
                val isRelevantMeeting = batasText.isNotBlank() ||
                    cekUrl.isNotBlank() ||
                    hasRecordedData ||
                    isTerlaksana

                if (isRelevantMeeting) {
                    results.add(
                        CourseMeetingInfo(
                            kelolaId = kelolaId,
                            courseName = courseName,
                            minggu = minggu,
                            meetingMode = meetingMode,
                            topic = topic,
                            batasText = batasText,
                            startMillis = startMillis,
                            endMillis = endMillis,
                            dataAbsensi = dataAbsensi,
                            rekamAbsensi = rekamAbsensi,
                            status = status,
                            cekUrl = cekUrl,
                            isTerlaksana = isTerlaksana
                        )
                    )
                }
            }
            results
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }

    fun CourseMeetingInfo.toAttendanceEntity(): AttendanceEntity {
        val meetingLabel = if (meetingMode.isNotBlank()) {
            "Pertemuan $minggu [$meetingMode]"
        } else {
            "Pertemuan $minggu"
        }

        val infoText = when {
            status.equals("Buka", ignoreCase = true) && batasText.isNotBlank() ->
                "Batas: $batasText"
            rekamAbsensi.isNotBlank() ->
                "Tercatat: $rekamAbsensi"
            batasText.isNotBlank() ->
                "Batas: $batasText"
            topic.isNotBlank() ->
                topic
            else ->
                "Jadwal presensi belum dibuka"
        }

        return AttendanceEntity(
            id = "att_${kelolaId}_m${minggu}",
            courseName = courseName,
            meetingNumber = meetingLabel,
            dateText = infoText,
            status = status,
            actionUrl = cekUrl,
            isNotified = false,
            startTimeMillis = startMillis,
            endTimeMillis = endMillis,
            sortOrder = minggu
        )
    }

    fun parseMeetingTimelineActivities(
        cekHtml: String,
        minggu: Int,
        batasEndMillis: Long
    ): List<MeetingActivityItem> {
        if (cekHtml.isBlank() || isLoginPage(cekHtml)) return emptyList()
        return try {
            val doc = Jsoup.parse(cekHtml)

            var meetingScheduleText = ""
            doc.select("table tr").forEach { tr ->
                val text = tr.text()
                if (text.contains("Hari, Jam Mulai", ignoreCase = true)) {
                    meetingScheduleText = tr.select("td").lastOrNull()?.text()
                        ?.removePrefix(":")?.trim().orEmpty()
                }
            }

            val items = doc.select("#kt_apps_contacts_view_tab_1 .timeline-item")
                .ifEmpty { doc.select(".timeline-item") }

            val results = mutableListOf<MeetingActivityItem>()
            val seenUrls = HashSet<String>()

            items.forEach { item ->
                val link = item.selectFirst("a[href*=/mahasiswa/jadwal/belajar/]") ?: return@forEach
                val belajarUrl = normalizeUrl(link.attr("href")).substringBefore("#")
                if (belajarUrl.isBlank() || !seenUrls.add(belajarUrl)) return@forEach

                val afterBelajar = belajarUrl.substringAfter("/mahasiswa/jadwal/belajar/", "")
                val activityType = afterBelajar.substringBefore("/").uppercase(Locale.ROOT).ifBlank { "TUGAS" }

                if (activityType in IGNORED_ACTIVITY_TYPES) return@forEach

                val rawTitle = link.text().replace(Regex("\\s+"), " ").trim()
                val cleanedTitle = rawTitle.replace(Regex("^\\[[^\\]]+\\]\\s*"), "").trim()
                    .ifBlank { rawTitle }
                val displayTitle = if (activityType != "TUGAS" && activityType != "MATERI" && !cleanedTitle.contains(activityType, true)) {
                    "[$activityType] $cleanedTitle"
                } else {
                    cleanedTitle
                }

                val statusBadge = item.selectFirst("span.label")?.text()?.trim().orEmpty().ifBlank { "Aktif" }
                val contentEl = item.selectFirst(".timeline-content")
                val descParagraphs = contentEl?.select("p")
                    ?.map { it.text().replace(Regex("\\s+"), " ").trim() }
                    ?.filter { it.isNotBlank() }
                    .orEmpty()
                val description = descParagraphs.joinToString("\n")
                val itemId = belajarUrl.trimEnd('/').substringAfterLast("/")

                // Only TUGAS/KUIS/UJIAN get a task deadline; DISKUSI/MATERI never get a task deadline
                val effectiveDue = if (isTaskActivity(activityType)) {
                    val explicitDue = extractDeadlineFromText(description)
                    if (explicitDue > 0L) explicitDue else batasEndMillis
                } else {
                    0L
                }

                results.add(
                    MeetingActivityItem(
                        itemId = itemId,
                        activityType = activityType,
                        title = displayTitle,
                        statusBadge = statusBadge,
                        description = description,
                        belajarUrl = belajarUrl,
                        meetingWeek = minggu,
                        meetingScheduleText = meetingScheduleText,
                        dueTimestampMillis = effectiveDue
                    )
                )
            }
            results
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }

    fun isTaskActivity(activityType: String): Boolean {
        val type = activityType.uppercase(Locale.ROOT)
        return type !in MATERIAL_OR_DISCUSSION_TYPES && type !in IGNORED_ACTIVITY_TYPES
    }

    fun isMaterialOrDiscussionActivity(activityType: String): Boolean {
        return activityType.uppercase(Locale.ROOT) in MATERIAL_OR_DISCUSSION_TYPES
    }

    fun parseBelajarTaskDetail(belajarHtml: String): BelajarTaskDetail? {
        if (belajarHtml.isBlank() || isLoginPage(belajarHtml)) return null
        return try {
            val doc: Document = Jsoup.parse(belajarHtml)
            var detailTitle = ""
            var instruction = ""

            doc.select(".card").forEach { card ->
                val cardTitle = card.selectFirst(".card-title, .card-label")?.text().orEmpty()
                if (cardTitle.contains("Detail Tugas", ignoreCase = true) ||
                    cardTitle.contains("Detail", ignoreCase = true)
                ) {
                    val body = card.selectFirst(".card-body") ?: card
                    val html = body.html()
                    val text = body.text().replace(Regex("\\s+"), " ").trim()
                    if (html.contains("Judul", ignoreCase = true)) {
                        val judulDoc = Jsoup.parse(html.substringAfter("Judul").substringBefore("Instruksi"))
                        detailTitle = judulDoc.text().trim()
                    }
                    if (html.contains("Instruksi", ignoreCase = true)) {
                        val instrDoc = Jsoup.parse(html.substringAfter("Instruksi"))
                        instruction = instrDoc.text().replace(Regex("\\s+"), " ").trim()
                    } else if (instruction.isBlank()) {
                        instruction = text
                    }
                }
            }

            val singleForm = doc.selectFirst("#satu_file form[action], form:has(select[name=jenis]), form[action*=simpan_data]")
            val ubahForm = doc.selectFirst("form[action*=simpan_data/ubah_belajar]")
            val actionUrl = singleForm?.attr("action")?.let { normalizeUrl(it) }.orEmpty()

            val hiddenFields = singleForm?.select("input[type=hidden]")
                ?.associate { it.attr("name") to it.attr("value") }
                ?.filterKeys { it.isNotBlank() }
                .orEmpty()

            var prevAnswerText = ""
            doc.select("label").forEach { label ->
                if (label.text().contains("Tanggapan/Jawaban Sebelumnya", ignoreCase = true)) {
                    val container = label.parent()
                    prevAnswerText = container?.selectFirst("span.text-muted, a[href], p")
                        ?.text()?.trim().orEmpty()
                }
            }

            val bodyText = doc.text()
            val isSubmitted = bodyText.contains("Anda sudah memberikan tanggapan/jawaban", ignoreCase = true) ||
                bodyText.contains("Anda tidak dapat mengubah tanggapan/jawaban", ignoreCase = true) ||
                ubahForm != null ||
                prevAnswerText.isNotBlank()

            BelajarTaskDetail(
                title = detailTitle,
                instruction = instruction,
                isSubmitted = isSubmitted,
                submissionActionUrl = actionUrl,
                hiddenFields = hiddenFields,
                hasSubmissionForm = singleForm != null,
                previousAnswerText = prevAnswerText
            )
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    fun parseBelajarMaterialDetail(belajarHtml: String): BelajarMaterialDetail? {
        if (belajarHtml.isBlank() || isLoginPage(belajarHtml)) return null
        return try {
            val doc = Jsoup.parse(belajarHtml)
            var title = ""
            var description = ""
            var attachmentUrl = ""
            var attachmentName = ""

            doc.select(".card").forEach { card ->
                val cardTitle = card.selectFirst(".card-title, .card-label, h3.card-title")?.text().orEmpty()
                if (cardTitle.contains("Detail", ignoreCase = true) ||
                    cardTitle.contains("Materi", ignoreCase = true) ||
                    cardTitle.contains("Diskusi", ignoreCase = true) ||
                    cardTitle.contains("Bahan", ignoreCase = true)
                ) {
                    val body = card.selectFirst(".card-body") ?: card
                    val html = body.html()
                    if (html.contains("Judul", ignoreCase = true)) {
                        val judulDoc = Jsoup.parse(html.substringAfter("Judul").substringBefore("Instruksi").substringBefore("Keterangan"))
                        title = judulDoc.text().trim()
                    }
                    val bodyText = body.text().replace(Regex("\\s+"), " ").trim()
                    if (html.contains("Instruksi", ignoreCase = true)) {
                        val instrDoc = Jsoup.parse(html.substringAfter("Instruksi"))
                        description = instrDoc.text().replace(Regex("\\s+"), " ").trim()
                    } else if (description.isBlank() && bodyText.isNotBlank()) {
                        description = bodyText
                    }
                }
            }

            // Look for file/video/external attachments inside main content area
            val contentRoot = doc.selectFirst("#kt_content") ?: doc
            val candidateLinks = contentRoot.select("a[href], iframe[src], embed[src]")
            for (el in candidateLinks) {
                val rawHref = if (el.tagName().equals("a", true)) el.attr("href") else el.attr("src")
                if (rawHref.isBlank() || rawHref.contains("#") || rawHref.startsWith("javascript:", true)) continue
                if (rawHref.contains("/mahasiswa/jadwal/cek/", true) ||
                    rawHref.contains("/mahasiswa/jadwal/kelola/", true) ||
                    rawHref.contains("/mahasiswa/jadwal/belajar/", true) ||
                    rawHref.contains("/mahasiswa/home", true) ||
                    rawHref.contains("/auth/", true) ||
                    rawHref.contains("api.whatsapp.com", true)
                ) continue

                val lower = rawHref.lowercase(Locale.ROOT)
                val isResource = lower.contains("api_sikuli") ||
                    lower.contains("/assets/") ||
                    lower.contains("/uploads/") ||
                    lower.contains("drive.google.com") ||
                    lower.contains("youtube.com") ||
                    lower.contains("youtu.be") ||
                    lower.endsWith(".pdf") ||
                    lower.endsWith(".doc") ||
                    lower.endsWith(".docx") ||
                    lower.endsWith(".ppt") ||
                    lower.endsWith(".pptx") ||
                    lower.endsWith(".xls") ||
                    lower.endsWith(".xlsx") ||
                    lower.endsWith(".zip") ||
                    lower.endsWith(".rar") ||
                    lower.endsWith(".mp4") ||
                    el.tagName().equals("iframe", true)

                if (isResource) {
                    attachmentUrl = normalizeUrl(rawHref)
                    attachmentName = el.text().replace(Regex("\\s+"), " ").trim()
                        .ifBlank { attachmentUrl.substringAfterLast("/").substringBefore("?") }
                    break
                }
            }

            BelajarMaterialDetail(
                title = title,
                description = description,
                attachmentUrl = attachmentUrl,
                attachmentName = attachmentName
            )
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    fun buildMaterialEntity(
        kelolaId: String,
        courseName: String,
        activity: MeetingActivityItem,
        detail: BelajarMaterialDetail?
    ): MaterialEntity {
        val category = if (activity.activityType.equals("DISKUSI", ignoreCase = true)) {
            "DISKUSI"
        } else {
            "MATERI"
        }
        val finalTitle = detail?.title?.takeIf { it.isNotBlank() }
            ?: activity.title
        val combinedDesc = listOfNotNull(
            detail?.description?.takeIf { it.isNotBlank() },
            activity.description.takeIf { it.isNotBlank() }
        ).distinct().joinToString("\n\n")

        return MaterialEntity(
            id = "mat_${kelolaId}_m${activity.meetingWeek}_${activity.itemId}",
            title = finalTitle,
            courseName = courseName,
            meetingNumber = activity.meetingWeek,
            category = category,
            statusBadge = activity.statusBadge,
            description = combinedDesc,
            detailUrl = activity.belajarUrl,
            attachmentUrl = detail?.attachmentUrl.orEmpty(),
            attachmentName = detail?.attachmentName.orEmpty(),
            scheduleText = activity.meetingScheduleText
        )
    }

    fun parseMeetingGrades(
        cekHtml: String,
        kelolaId: String,
        courseName: String,
        minggu: Int
    ): List<GradeEntity> {
        if (cekHtml.isBlank() || isLoginPage(cekHtml)) return emptyList()
        return try {
            val doc = Jsoup.parse(cekHtml)
            val tabPane = doc.selectFirst("#kt_apps_contacts_view_tab_3") ?: return emptyList()
            val rows = tabPane.select("table tr")
            val results = mutableListOf<GradeEntity>()

            rows.forEachIndexed { idx, row ->
                if (row.hasClass("fc-list-heading")) return@forEachIndexed
                val rowText = row.text().replace(Regex("\\s+"), " ").trim()
                if (rowText.isBlank() ||
                    rowText.contains("Nilai pada Pertemuan ini", ignoreCase = true) ||
                    row.selectFirst("th") != null
                ) return@forEachIndexed

                val cols = row.select("td").map { it.text().replace(Regex("\\s+"), " ").trim() }
                    .filter { it.isNotBlank() }
                if (cols.isEmpty()) return@forEachIndexed

                val scoreCandidate = cols.lastOrNull { isValidGradeValue(it) }
                    ?: extractNumericOrLetterGrade(rowText)
                if (scoreCandidate.isBlank()) return@forEachIndexed

                val title = cols.firstOrNull { !it.equals(scoreCandidate, true) }
                    ?.ifBlank { "Penilaian Pertemuan $minggu" }
                    ?: "Penilaian Pertemuan $minggu"

                results.add(
                    GradeEntity(
                        id = "grd_meet_${kelolaId}_m${minggu}_$idx",
                        title = title,
                        courseName = courseName,
                        meetingInfo = "Pertemuan $minggu",
                        scoreText = scoreCandidate,
                        statusText = "Sudah Dinilai",
                        sourceType = "PERTEMUAN"
                    )
                )
            }
            results
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }

    fun parseBelajarGrade(
        belajarHtml: String,
        kelolaId: String,
        courseName: String,
        activity: MeetingActivityItem
    ): GradeEntity? {
        if (belajarHtml.isBlank() || isLoginPage(belajarHtml)) return null
        return try {
            val doc = Jsoup.parse(belajarHtml)
            var foundScore = ""
            var statusLabel = "Sudah Dinilai"

            // 1. Dedicated card titled "Nilai" or "Penilaian"
            doc.select(".card").forEach { card ->
                val cardTitle = card.selectFirst(".card-title, .card-label, h3.card-title")?.text()?.trim().orEmpty()
                if (cardTitle.contains("Nilai", ignoreCase = true) ||
                    cardTitle.contains("Skor", ignoreCase = true)
                ) {
                    val bodyText = card.selectFirst(".card-body")?.text()?.replace(Regex("\\s+"), " ")?.trim().orEmpty()
                    val candidate = extractNumericOrLetterGrade(bodyText)
                    if (candidate.isNotBlank()) {
                        foundScore = candidate
                    }
                }
            }

            // 2. Any table row or labeled block explicitly displaying a grade (ignoring boilerplate notice)
            if (foundScore.isBlank()) {
                doc.select("tr, .form-group").forEach { el ->
                    val t = el.text().replace(Regex("\\s+"), " ").trim()
                    if (t.contains("setelah dosen memberikan nilai", ignoreCase = true) ||
                        t.contains("Call Center", ignoreCase = true)
                    ) return@forEach

                    if (Regex("^(?:Nilai|Skor|Grade)\\s*[:\\-]?", RegexOption.IGNORE_CASE).containsMatchIn(t)) {
                        val afterColon = if (t.contains(":")) t.substringAfter(":").trim() else t
                        val candidate = extractNumericOrLetterGrade(afterColon)
                        if (candidate.isNotBlank()) {
                            foundScore = candidate
                        }
                    }
                }
            }

            if (foundScore.isBlank()) return null

            GradeEntity(
                id = "grd_act_${kelolaId}_m${activity.meetingWeek}_${activity.itemId}",
                title = activity.title,
                courseName = courseName,
                meetingInfo = "Pertemuan ${activity.meetingWeek} • ${activity.activityType}",
                scoreText = foundScore,
                statusText = statusLabel,
                sourceType = activity.activityType,
                detailUrl = activity.belajarUrl
            )
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    fun parseCourseCapaianGrades(
        kelolaHtml: String,
        kelolaId: String,
        courseName: String
    ): List<GradeEntity> {
        if (kelolaHtml.isBlank() || isLoginPage(kelolaHtml)) return emptyList()
        return try {
            val doc = Jsoup.parse(kelolaHtml)
            val capaianPane = doc.selectFirst("#kt_capaian") ?: return emptyList()
            val outerTable = capaianPane.selectFirst("table") ?: return emptyList()
            val outerRows = outerTable.select("> tbody > tr")
            val results = mutableListOf<GradeEntity>()

            outerRows.forEachIndexed { idx, row ->
                val directCells = row.select("> td")
                if (directCells.size < 3) return@forEachIndexed
                val firstText = directCells[0].text().replace(Regex("\\s+"), " ").trim()
                if (firstText.equals("CPMK", ignoreCase = true)) return@forEachIndexed

                val cpmkTitle = firstText
                val overallScoreText = directCells.getOrNull(directCells.size - 2)?.text()?.trim().orEmpty()
                val overallStatus = directCells.lastOrNull()?.text()?.trim().orEmpty()

                // Check nested SUB-CPMK rows if any have > 0 score
                val subRows = directCells.getOrNull(1)?.select("table tbody tr").orEmpty()
                var addedSub = false
                subRows.forEachIndexed { subIdx, subRow ->
                    val subCells = subRow.select("td").map { it.text().replace(Regex("\\s+"), " ").trim() }
                    val subTitle = subCells.firstOrNull().orEmpty()
                    val subScore = subCells.drop(1).firstOrNull { isPositiveNumericGrade(it) }
                        ?: subCells.lastOrNull { isPositiveNumericGrade(it) }
                        ?: ""
                    if (subTitle.isNotBlank() && subScore.isNotBlank()) {
                        addedSub = true
                        results.add(
                            GradeEntity(
                                id = "grd_subcpmk_${kelolaId}_${idx}_$subIdx",
                                title = "$cpmkTitle • $subTitle",
                                courseName = courseName,
                                meetingInfo = "Capaian Pembelajaran (SUB-CPMK)",
                                scoreText = subScore,
                                statusText = if (overallStatus.isNotBlank() && !overallStatus.contains("TIDAK", true)) overallStatus else "Sudah Dinilai",
                                sourceType = "CPMK"
                            )
                        )
                    }
                }

                if (!addedSub && isPositiveNumericGrade(overallScoreText)) {
                    results.add(
                        GradeEntity(
                            id = "grd_cpmk_${kelolaId}_$idx",
                            title = cpmkTitle,
                            courseName = courseName,
                            meetingInfo = "Capaian Pembelajaran (CPMK)",
                            scoreText = overallScoreText,
                            statusText = overallStatus.ifBlank { "Sudah Dinilai" },
                            sourceType = "CPMK"
                        )
                    )
                }
            }
            results
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }

    fun parseLaporanCapaianGrades(laporanHtml: String): List<GradeEntity> {
        if (laporanHtml.isBlank() || isLoginPage(laporanHtml)) return emptyList()
        return try {
            val doc = Jsoup.parse(laporanHtml)
            val rows = doc.select("table tbody tr")
            val results = mutableListOf<GradeEntity>()

            rows.forEachIndexed { idx, row ->
                if (row.selectFirst("th") != null) return@forEachIndexed
                val cols = row.select("td").map { it.text().replace(Regex("\\s+"), " ").trim() }
                    .filter { it.isNotBlank() }
                if (cols.size < 2) return@forEachIndexed

                val rowText = cols.joinToString(" ")
                if (rowText.contains("KRS", true) ||
                    rowText.contains("CPMK", true) && cols.firstOrNull().equals("CPMK", true)
                ) return@forEachIndexed

                val score = cols.lastOrNull { isPositiveNumericGrade(it) || isLetterGrade(it) } ?: ""
                if (score.isBlank()) return@forEachIndexed

                val courseName = cols.firstOrNull { !it.matches(Regex("^\\d+$")) && !it.equals(score, true) }
                    ?: return@forEachIndexed
                val extraInfo = cols.drop(1)
                    .firstOrNull { !it.equals(courseName, true) && !it.equals(score, true) }
                    ?.ifBlank { "Laporan Capaian" }
                    ?: "Laporan Capaian"

                results.add(
                    GradeEntity(
                        id = "grd_lap_${idx}_${courseName.hashCode()}",
                        title = extraInfo,
                        courseName = courseName,
                        meetingInfo = "Laporan Capaian",
                        scoreText = score,
                        statusText = "Sudah Dinilai",
                        sourceType = "LAPORAN"
                    )
                )
            }
            results
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }

    private fun isPositiveNumericGrade(raw: String): Boolean {
        val cleaned = raw.replace(",", ".").trim()
        val num = cleaned.toDoubleOrNull() ?: return false
        return num > 0.0 && num <= 100.0
    }

    private fun isLetterGrade(raw: String): Boolean {
        return raw.trim().matches(Regex("^(A|A-|B\\+|B|B-|C\\+|C|D|E)$"))
    }

    private fun isValidGradeValue(raw: String): Boolean {
        return isPositiveNumericGrade(raw) || isLetterGrade(raw)
    }

    private fun extractNumericOrLetterGrade(text: String): String {
        val numMatch = Regex("\\b(\\d{1,3}(?:[.,]\\d{1,2})?)\\b").find(text)
        if (numMatch != null) {
            val candidate = numMatch.groupValues[1]
            if (isPositiveNumericGrade(candidate)) return candidate
        }
        val letterMatch = Regex("\\b(A-|A|B\\+|B-|B|C\\+|C|D|E)\\b").find(text)
        return letterMatch?.groupValues?.getOrNull(1).orEmpty()
    }

    fun buildTaskEntity(
        kelolaId: String,
        courseName: String,
        activity: MeetingActivityItem,
        detail: BelajarTaskDetail?
    ): TaskEntity {
        val initials = buildCourseInitials(courseName)
        val isSubmitted = detail?.isSubmitted ?: false
        val combinedText = listOfNotNull(detail?.instruction, activity.description)
            .filter { it.isNotBlank() }
            .joinToString("\n")
        val explicitDeadline = extractDeadlineFromText(combinedText)
        val finalDueMillis = when {
            explicitDeadline > 0L -> explicitDeadline
            activity.dueTimestampMillis > 0L -> activity.dueTimestampMillis
            else -> 0L
        }

        val dueText = when {
            isSubmitted -> {
                val prev = detail?.previousAnswerText.orEmpty()
                if (prev.isNotBlank()) "Sudah Dikumpulkan ($prev)" else "Sudah Dikumpulkan"
            }
            finalDueMillis > 0L -> formatWibTimestamp(finalDueMillis)
            else -> "${activity.statusBadge} • Pertemuan ${activity.meetingWeek}"
        }

        val finalTitle = detail?.title?.takeIf { it.isNotBlank() }
            ?.let { if (activity.activityType != "TUGAS" && !it.contains(activity.activityType, true)) "[${activity.activityType}] $it" else it }
            ?: activity.title

        return TaskEntity(
            id = "task_${kelolaId}_m${activity.meetingWeek}_${activity.itemId}",
            title = finalTitle,
            subject = "$courseName • Pertemuan ${activity.meetingWeek}",
            initials = initials,
            dueText = dueText,
            dueTimestampMillis = finalDueMillis,
            isSubmitted = isSubmitted,
            submissionUrl = detail?.submissionActionUrl.orEmpty(),
            detailUrl = activity.belajarUrl,
            activityType = activity.activityType
        )
    }

    fun parseBatasAbsensiRange(batasText: String): Pair<Long, Long> {
        if (batasText.isBlank()) return 0L to 0L
        val normalized = batasText.replace(Regex("\\s+"), " ").trim()
        val match = Regex(
            "(\\d{2}-\\d{2}-\\d{4})\\s*\\|\\s*(\\d{2}:\\d{2})\\s*(?:WIB)?\\s*s/d\\s*(\\d{2}-\\d{2}-\\d{4})\\s*\\|\\s*(\\d{2}:\\d{2})",
            RegexOption.IGNORE_CASE
        ).find(normalized) ?: return 0L to 0L

        val startMillis = parseWibDateTime("${match.groupValues[1]} ${match.groupValues[2]}")
        val endMillis = parseWibDateTime("${match.groupValues[3]} ${match.groupValues[4]}")
        return startMillis to endMillis
    }

    fun extractDeadlineFromText(text: String): Long {
        if (text.isBlank()) return 0L
        val normalized = text.replace(Regex("\\s+"), " ").trim()

        // 1. Numeric dd-MM-yyyy or dd/MM/yyyy with optional HH:mm / HH.mm
        val numericPattern = Regex(
            "(?:(?:deadline|batas|tenggat|paling lambat|maksimal|dikumpulkan|s/d|sampai)\\D{0,25})?(\\d{1,2})[-/](\\d{1,2})[-/](\\d{4})(?:\\D{0,15}(\\d{1,2})[:.](\\d{2}))?",
            RegexOption.IGNORE_CASE
        )
        val numericMatches = numericPattern.findAll(normalized).toList()
        val preferredNumeric = numericMatches.firstOrNull { match ->
            match.value.contains("deadline", true) ||
                match.value.contains("batas", true) ||
                match.value.contains("tenggat", true) ||
                match.value.contains("lambat", true) ||
                match.value.contains("maksimal", true) ||
                match.value.contains("s/d", true) ||
                match.value.contains("sampai", true)
        } ?: numericMatches.firstOrNull()

        if (preferredNumeric != null) {
            val day = preferredNumeric.groupValues[1].padStart(2, '0')
            val month = preferredNumeric.groupValues[2].padStart(2, '0')
            val year = preferredNumeric.groupValues[3]
            val hour = preferredNumeric.groupValues[4].ifBlank { "23" }.padStart(2, '0')
            val minute = preferredNumeric.groupValues[5].ifBlank { "59" }.padStart(2, '0')
            val parsed = parseWibDateTime("$day-$month-$year $hour:$minute")
            if (parsed > 0L) return parsed
        }

        // 2. Indonesian month name: e.g. 15 Desember 2026 (23:59)
        val monthMap = mapOf(
            "januari" to "01", "februari" to "02", "maret" to "03", "april" to "04",
            "mei" to "05", "juni" to "06", "juli" to "07", "agustus" to "08",
            "september" to "09", "oktober" to "10", "november" to "11", "desember" to "12"
        )
        val indoPattern = Regex(
            "(\\d{1,2})\\s+(januari|februari|maret|april|mei|juni|juli|agustus|september|oktober|november|desember)\\s+(\\d{4})(?:\\D{0,15}(\\d{1,2})[:.](\\d{2}))?",
            RegexOption.IGNORE_CASE
        )
        val indoMatch = indoPattern.find(normalized)
        if (indoMatch != null) {
            val day = indoMatch.groupValues[1].padStart(2, '0')
            val month = monthMap[indoMatch.groupValues[2].lowercase(Locale.ROOT)] ?: return 0L
            val year = indoMatch.groupValues[3]
            val hour = indoMatch.groupValues[4].ifBlank { "23" }.padStart(2, '0')
            val minute = indoMatch.groupValues[5].ifBlank { "59" }.padStart(2, '0')
            return parseWibDateTime("$day-$month-$year $hour:$minute")
        }

        return 0L
    }

    private fun parseWibDateTime(dateTimeStr: String): Long {
        return try {
            val sdf = SimpleDateFormat("dd-MM-yyyy HH:mm", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("Asia/Jakarta")
                isLenient = false
            }
            sdf.parse(dateTimeStr)?.time ?: 0L
        } catch (_: Exception) {
            0L
        }
    }

    fun formatWibTimestamp(millis: Long): String {
        if (millis <= 0L) return "-"
        val sdf = SimpleDateFormat("dd-MM-yyyy HH:mm 'WIB'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("Asia/Jakarta")
        }
        return sdf.format(millis)
    }

    private fun buildCourseInitials(courseName: String): String {
        val words = courseName.split(Regex("\\s+")).filter { it.isNotBlank() }
        val initials = if (words.size >= 2) {
            words.take(2).mapNotNull { it.firstOrNull()?.uppercaseChar() }.joinToString("")
        } else {
            courseName.take(2).uppercase(Locale.ROOT)
        }
        return initials.ifBlank { "TG" }
    }

    private val MATERIAL_OR_DISCUSSION_TYPES = setOf(
        "DISKUSI", "MATERI", "MODUL", "BAHAN", "VIDEO", "REFERENSI", "FILE", "SLIDE", "LINK", "RPS"
    )

    private val IGNORED_ACTIVITY_TYPES = setOf(
        "ABSEN", "ABSENSI", "PRESENSI"
    )

    fun parseAttendances(html: String): List<AttendanceEntity> {
        val list = mutableListOf<AttendanceEntity>()
        if (html.isEmpty()) return getDemoAttendances()

        try {
            val doc = Jsoup.parse(html)
            val items = doc.select("table.table tbody tr, table.table-presensi tbody tr, div.presensi-card")

            items.forEachIndexed { index, item ->
                val textAll = item.text()
                if (textAll.contains("KRS", true) || textAll.contains("KAPRODI", true)) {
                    return@forEachIndexed
                }

                val cols = item.select("td")
                if (cols.size >= 2) {
                    val course = cols[0].text().trim()
                    val meeting = cols.getOrNull(1)?.text()?.trim()?.ifEmpty { "Pertemuan ${index + 1}" } ?: "Pertemuan ${index + 1}"
                    val dateStr = cols.getOrNull(2)?.text()?.trim()?.ifEmpty { "Hari ini" } ?: "Hari ini"
                    val statusStr = cols.getOrNull(3)?.text()?.trim() ?: ""
                    val link = item.select("a[href*=absen], a[href*=presensi]").attr("href")

                    val status = when {
                        statusStr.contains("buka", true) || statusStr.contains("aktif", true) -> "Buka"
                        statusStr.contains("hadir", true) -> "Hadir"
                        statusStr.contains("izin", true) -> "Izin"
                        else -> "Tutup"
                    }

                    if (course.isNotEmpty() && !course.equals("Mata Kuliah", true)) {
                        list.add(
                            AttendanceEntity(
                                id = "att_${course.hashCode()}_$index",
                                courseName = course,
                                meetingNumber = meeting,
                                dateText = dateStr,
                                status = status,
                                actionUrl = link
                            )
                        )
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        return if (list.isNotEmpty()) list else getDemoAttendances()
    }

    fun parseTasks(html: String): List<TaskEntity> {
        val list = mutableListOf<TaskEntity>()
        if (html.isEmpty()) return getDemoTasks()

        try {
            val doc = Jsoup.parse(html)
            val rows = doc.select("table.table tbody tr, table.table-tugas tbody tr, div.task-card")

            rows.forEachIndexed { index, row ->
                val textAll = row.text()
                if (textAll.contains("KRS", true) || textAll.contains("KAPRODI", true)) {
                    return@forEachIndexed
                }

                val cols = row.select("td")
                if (cols.size >= 2) {
                    val title = cols[0].text().trim()
                    val subject = cols.getOrNull(1)?.text()?.trim() ?: "Mata Kuliah UMRI"
                    val dueText = cols.getOrNull(2)?.text()?.trim() ?: "Besok 23:59"
                    val statusStr = cols.getOrNull(3)?.text()?.trim() ?: ""
                    val isSubmitted = statusStr.contains("selesai", true) || statusStr.contains("dikumpulkan", true)

                    if (title.isNotEmpty() && !title.equals("Judul Tugas", true)) {
                        val initials = if (subject.contains(" ")) {
                            subject.split(" ").take(2).mapNotNull { it.firstOrNull()?.uppercaseChar() }.joinToString("")
                        } else {
                            subject.take(2).uppercase()
                        }

                        list.add(
                            TaskEntity(
                                id = "task_${title.hashCode()}_$index",
                                title = title,
                                subject = subject,
                                initials = initials.ifEmpty { "TG" },
                                dueText = dueText,
                                dueTimestampMillis = parseDueToTimestamp(dueText),
                                isSubmitted = isSubmitted,
                                submissionUrl = row.select("a[href*=upload]").attr("href")
                            )
                        )
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        return if (list.isNotEmpty()) list else getDemoTasks()
    }

    private fun parseDueToTimestamp(dueText: String): Long {
        val now = System.currentTimeMillis()
        val oneHour = 3600_000L
        val oneDay = 86400_000L

        return when {
            dueText.contains("Besok", true) -> now + oneDay
            dueText.contains("hari lagi", true) -> {
                val days = dueText.filter { it.isDigit() }.toIntOrNull() ?: 1
                now + (days * oneDay)
            }
            dueText.contains("jam lagi", true) -> {
                val hours = dueText.filter { it.isDigit() }.toIntOrNull() ?: 2
                now + (hours * oneHour)
            }
            else -> now + (2 * oneDay)
        }
    }

    // Complete Comprehensive Schedule Data for Semesters 1 to 5
    fun getDemoSchedules(): List<ScheduleEntity> {
        return listOf(
            // Semester 5 (Current active semester - Boy Valen)
            ScheduleEntity("sch_v5_1", "Senin", "Manajemen Proyek Teknologi Informasi", "13:00 - 14:40", "Kelas 5-A-6", "Rahmaddeni, M.Kom", 3, 5),
            ScheduleEntity("sch_v5_2", "Senin", "Sistem Tertanam", "15:31 - 18:01", "Kelas 5-A-3", "Sunanto, S.Kom, M.Kom", 3, 5),
            ScheduleEntity("sch_v5_3", "Rabu", "Pembelajar Mesin", "09:31 - 12:00", "Kelas 5-A-5", "Assoc. Prof. Dr. Regiolina Hayami, S.T., M.Kom", 3, 5),
            ScheduleEntity("sch_v5_4", "Rabu", "Pengolahan Citra", "13:00 - 15:30", "Kelas 5-A-2", "Dr. Mitra Unik, S.Kom., M.Kom", 3, 5),
            ScheduleEntity("sch_v5_5", "Kamis", "Administrasi dan Desain Jaringan", "09:31 - 12:00", "Kelas 5-A-6", "Rahmad Gunawan, S.Kom., MT, PhD", 3, 5),
            ScheduleEntity("sch_v5_6", "Kamis", "Pemrosesan Bahasa Alami", "13:00 - 15:30", "Kelas 5-A-7", "Bayu Anugerah Putra, S.Kom., M.Cs", 3, 5),

            // Semester 1 (Complete)
            ScheduleEntity("sch_s1_1", "Senin", "Algoritma dan Pemrograman", "07:00 - 09:30", "RA 55", "Darmanta Sukrianto, M.Kom", 3, 1),
            ScheduleEntity("sch_s1_2", "Senin", "Praktikum Pengantar Teknologi Informasi", "13:00 - 15:30", "RA 49 LAB. KOMPUTER", "Fitri Handayani, S.T., M.Kom", 2, 1),
            ScheduleEntity("sch_s1_3", "Senin", "Pengantar Teknologi Informasi", "15:31 - 18:01", "GTC 01", "Fitri Handayani, S.T., M.Kom", 3, 1),
            ScheduleEntity("sch_s1_4", "Rabu", "Praktikum Algoritma dan Pemrograman", "10:00 - 12:30", "RA 49 LAB. KOMPUTER", "Darmanta Sukrianto, M.Kom", 2, 1),
            ScheduleEntity("sch_s1_5", "Rabu", "Matematika Terapan", "15:31 - 18:01", "RA 48 Lab3", "Hasanatul Fu'adah Amran, S.Pd., M.Pd", 3, 1),
            ScheduleEntity("sch_s1_6", "Jumat", "Hukum Siber", "13:30 - 16:00", "GTC 01", "Dr. Mitra Unik, S.Kom., M.Kom", 2, 1),
            ScheduleEntity("sch_s1_7", "Sabtu", "Bahasa Inggris", "07:00 - 08:40", "RM. 01", "Reza Wijayani Ervian, S.Pd., M.Pd", 2, 1),
            ScheduleEntity("sch_s1_8", "Sabtu", "Al Islam 1", "09:11 - 10:51", "GR. 703", "Dr. Radhiyatul Fithri, M.Ag", 2, 1),

            // Semester 2 (Complete)
            ScheduleEntity("sch_s2_1", "Senin", "Struktur Data & Algoritma", "08:00 - 10:30", "Lab Komputer 1", "Darmanta Sukrianto, M.Kom", 3, 2),
            ScheduleEntity("sch_s2_2", "Selasa", "Pemrograman Berorientasi Objek", "10:00 - 12:30", "Lab Komputer 2", "Budi Santoso, M.T.", 3, 2),
            ScheduleEntity("sch_s2_3", "Rabu", "Organisasi & Arsitektur Komputer", "08:00 - 10:30", "Ruang R.201", "Rahmat Hidayat, M.Kom", 3, 2),
            ScheduleEntity("sch_s2_4", "Kamis", "Kalkulus Informatika", "09:00 - 11:30", "Ruang R.202", "Dr. Nur Asik, M.Si", 3, 2),
            ScheduleEntity("sch_s2_5", "Jumat", "Kemuhammadiyahan / AIK 2", "08:00 - 09:40", "Aula Utama", "Drs. H. M. Jamil, M.Ag", 2, 2),

            // Semester 3 (Complete)
            ScheduleEntity("sch_s3_1", "Selasa", "Basis Data Relasional", "08:00 - 10:30", "Lab Komputer 1", "Siti Nurhaliza, M.Kom", 3, 3),
            ScheduleEntity("sch_s3_2", "Kamis", "Pemrograman Web Dasar", "09:30 - 12:00", "Lab Komputer 3", "Rahmat Hidayat, M.Kom", 3, 3),
            ScheduleEntity("sch_s3_3", "Jumat", "Sistem Operasi", "08:00 - 10:30", "Lab Sistem", "Agus Setiawan, M.Kom", 3, 3),
            ScheduleEntity("sch_s3_4", "Senin", "Jaringan Komputer", "13:30 - 16:00", "Lab Jaringan", "Rahmat Hidayat, M.Kom", 3, 3),
            ScheduleEntity("sch_s3_5", "Rabu", "Statistika & Probabilitas", "10:00 - 12:30", "Ruang R.302", "Dr. Nur Asik, M.Si", 3, 3),

            // Semester 4 (Complete)
            ScheduleEntity("sch_s4_1", "Selasa", "Basis Data Lanjut", "08:00 - 10:30", "Lab Komputer 1", "Siti Nurhaliza, M.Kom", 3, 4),
            ScheduleEntity("sch_s4_2", "Kamis", "Keamanan Informasi & Jaringan", "09:30 - 12:00", "Lab Komputer 3", "Rahmat Hidayat, M.Kom", 3, 4),
            ScheduleEntity("sch_s4_3", "Jumat", "Rekayasa Perangkat Lunak", "13:30 - 16:00", "Ruang R.401", "Dr. Yulia, M.Kom", 3, 4),
            ScheduleEntity("sch_s4_4", "Rabu", "Analisis & Perancangan Sistem", "10:00 - 12:30", "Ruang R.402", "Dr. Irwan, M.T.", 3, 4),
            ScheduleEntity("sch_s4_5", "Senin", "Pemrograman Mobile Dasar", "09:30 - 12:00", "Lab Komputer 2", "Budi Santoso, M.T.", 3, 4)
        )
    }

    fun getDemoAttendances(): List<AttendanceEntity> {
        return listOf(
            AttendanceEntity(
                id = "att_v5_1",
                courseName = "Manajemen Proyek Teknologi Informasi",
                meetingNumber = "Pertemuan 6",
                dateText = "Batas: 30-11-2026 | 13:30 - 15:00 WIB • [DARING]",
                status = "Buka",
                actionUrl = "https://sikuli.umri.ac.id/absen/manajemen_proyek"
            ),
            AttendanceEntity(
                id = "att_v5_2",
                courseName = "Sistem Tertanam",
                meetingNumber = "Pertemuan 8",
                dateText = "23-11-2026 | 15:31 - 18:00 WIB • [LURING]",
                status = "Hadir",
                actionUrl = ""
            ),
            AttendanceEntity(
                id = "att_v5_3",
                courseName = "Pembelajar Mesin",
                meetingNumber = "Pertemuan 8",
                dateText = "02-12-2026 | 09:50 - 10:00 WIB • [LURING]",
                status = "Hadir",
                actionUrl = ""
            ),
            AttendanceEntity(
                id = "att_v5_4",
                courseName = "Pengolahan Citra",
                meetingNumber = "Pertemuan 9",
                dateText = "25-11-2026 | 13:00 - 15:30 WIB • [LURING]",
                status = "Hadir",
                actionUrl = ""
            ),
            AttendanceEntity(
                id = "att_v5_5",
                courseName = "Administrasi dan Desain Jaringan",
                meetingNumber = "Pertemuan 8",
                dateText = "03-12-2026 | 09:30 - 10:30 WIB • [LURING]",
                status = "Hadir",
                actionUrl = ""
            ),
            AttendanceEntity(
                id = "att_v5_6",
                courseName = "Pemrosesan Bahasa Alami",
                meetingNumber = "Pertemuan 9",
                dateText = "28-11-2026 | 12:01 - 12:05 WIB • [LURING]",
                status = "Hadir",
                actionUrl = ""
            )
        )
    }

    fun getDemoTasks(): List<TaskEntity> {
        val now = System.currentTimeMillis()
        val oneDay = 86400_000L

        return listOf(
            TaskEntity(
                id = "task_v5_1",
                title = "Manajemen dan Estimasi Biaya Proyek (Diskusi Pertemuan 6)",
                subject = "Manajemen Proyek Teknologi Informasi",
                initials = "MP",
                dueText = "Aktif • Diskusikan Materi",
                dueTimestampMillis = now + (2 * oneDay),
                isSubmitted = false,
                submissionUrl = "https://sikuli.umri.ac.id/tugas/upload/manajemen_proyek"
            ),
            TaskEntity(
                id = "task_v5_2",
                title = "Ujian Tengah Semester (UTS)",
                subject = "Sistem Tertanam",
                initials = "ST",
                dueText = "Sudah Menjawab",
                dueTimestampMillis = now + (1 * oneDay),
                isSubmitted = true,
                submissionUrl = ""
            ),
            TaskEntity(
                id = "task_v5_3",
                title = "Pertemuan 8 (Diskusi Pembelajar Mesin)",
                subject = "Pembelajar Mesin",
                initials = "PM",
                dueText = "Aktif • Diskusi Kelas",
                dueTimestampMillis = now + (2 * oneDay),
                isSubmitted = false,
                submissionUrl = "https://sikuli.umri.ac.id/tugas/upload/pembelajar_mesin"
            ),
            TaskEntity(
                id = "task_v5_4",
                title = "Ujian Tengah Semester",
                subject = "Administrasi dan Desain Jaringan",
                initials = "DJ",
                dueText = "Sudah Menjawab",
                dueTimestampMillis = now + (1 * oneDay),
                isSubmitted = true,
                submissionUrl = ""
            ),
            TaskEntity(
                id = "task_v5_5",
                title = "NLP Pertemuan 9 - Klasifikasi Sentimen dengan TF-IDF",
                subject = "Pemrosesan Bahasa Alami",
                initials = "NLP",
                dueText = "Aktif • Diskusi Tugas",
                dueTimestampMillis = now + (2 * oneDay),
                isSubmitted = false,
                submissionUrl = "https://sikuli.umri.ac.id/tugas/upload/nlp"
            )
        )
    }
}
