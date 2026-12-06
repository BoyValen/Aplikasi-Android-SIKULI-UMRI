package app.sikuli.umri.data.remote

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import java.io.File
import java.util.concurrent.TimeUnit

data class TaskUploadResult(
    val success: Boolean,
    val message: String
)

class SikuliSessionManager {

    private val cookieStore = HashMap<String, MutableMap<String, Cookie>>()

    private val cookieJar = object : CookieJar {
        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            synchronized(cookieStore) {
                val hostCookies = cookieStore.getOrPut(url.host) { LinkedHashMap() }
                val now = System.currentTimeMillis()
                cookies.forEach { cookie ->
                    val key = "${cookie.name}|${cookie.domain}|${cookie.path}"
                    if (cookie.expiresAt < now || cookie.value.isEmpty()) {
                        hostCookies.remove(key)
                    } else {
                        hostCookies[key] = cookie
                    }
                }
                Log.d(TAG, "Saved ${cookies.size} cookies for ${url.host} (total=${hostCookies.size})")
            }
        }

        override fun loadForRequest(url: HttpUrl): List<Cookie> {
            synchronized(cookieStore) {
                val hostCookies = cookieStore[url.host] ?: return emptyList()
                val now = System.currentTimeMillis()
                val valid = hostCookies.values.filter { it.expiresAt >= now && it.matches(url) }
                Log.d(TAG, "Loaded ${valid.size} cookies for ${url.host}")
                return valid
            }
        }
    }

    private val client: OkHttpClient = OkHttpClient.Builder()
        .cookieJar(cookieJar)
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    fun hasActiveSession(): Boolean {
        synchronized(cookieStore) {
            val hostCookies = cookieStore["sikuli.umri.ac.id"] ?: return false
            val now = System.currentTimeMillis()
            return hostCookies.values.any { it.expiresAt >= now }
        }
    }

    suspend fun login(nim: String, pass: String): Boolean = withContext(Dispatchers.IO) {
        try {
            Log.d(TAG, "Attempting background login to $BASE_URL for NIM: $nim")
            synchronized(cookieStore) {
                cookieStore.clear()
            }
            val getLoginReq = Request.Builder()
                .url(BASE_URL)
                .header("User-Agent", USER_AGENT)
                .build()

            client.newCall(getLoginReq).execute().use { response ->
                val body = response.body?.string() ?: ""
                val csrfToken = SikuliScraper.extractCsrfToken(body)
                Log.d(TAG, "Extracted CSRF token: ${csrfToken.isNotEmpty()}")

                val formBuilder = FormBody.Builder()
                    .add("nim", nim)
                    .add("username", nim)
                    .add("password", pass)
                    .add("pass", pass)
                    .add("login", "Login")
                    .add("submit", "Login")

                if (csrfToken.isNotEmpty()) {
                    formBuilder.add("_token", csrfToken)
                    formBuilder.add("csrf_token", csrfToken)
                }

                // Try official SIKULI login endpoint: /auth/aksi/
                val loginUrls = listOf("$BASE_URL/auth/aksi/", "$BASE_URL/auth/aksi", "$BASE_URL/login")
                var loginSuccess = false

                for (loginUrl in loginUrls) {
                    try {
                        val postLoginReq = Request.Builder()
                            .url(loginUrl)
                            .header("User-Agent", USER_AGENT)
                            .header("Referer", BASE_URL)
                            .post(formBuilder.build())
                            .build()

                        var attemptSuccess = false
                        var finalUrl = ""
                        client.newCall(postLoginReq).execute().use { loginResponse ->
                            finalUrl = loginResponse.request.url.toString()
                            val respBody = loginResponse.body?.string() ?: ""
                            val isStillLoginPage = SikuliScraper.isLoginPage(respBody)
                            val respDoc = org.jsoup.Jsoup.parse(respBody)
                            val loginNotice = respDoc.select(
                                ".login-notification, .alert-danger, .invalid-feedback"
                            ).text().trim()
                            val hasErrorNotice = loginNotice.isNotBlank() && Regex(
                                "\\b(salah|gagal|invalid)\\b|tidak\\s+(terdaftar|ditemukan|sesuai)",
                                RegexOption.IGNORE_CASE
                            ).containsMatchIn(loginNotice)

                            attemptSuccess = loginResponse.isSuccessful && !isStillLoginPage && !hasErrorNotice
                            Log.d(
                                TAG,
                                "Login attempt to $loginUrl -> finalUrl=$finalUrl, code=${loginResponse.code}, isLoginPage=$isStillLoginPage, hasErrorNotice=$hasErrorNotice, success=$attemptSuccess"
                            )
                        }
                        if (attemptSuccess) {
                            if (finalUrl.contains("/mahasiswa", ignoreCase = true)) {
                                loginSuccess = true
                                break
                            }
                            val homeHtml = fetchHtml("mahasiswa/home")
                            if (homeHtml.isNotBlank() && !SikuliScraper.isLoginPage(homeHtml)) {
                                loginSuccess = true
                                break
                            }
                        }
                    } catch (e: Exception) {
                        Log.e(TAG, "Failed login request to $loginUrl", e)
                    }
                }

                return@withContext loginSuccess
            }
        } catch (e: Exception) {
            Log.e(TAG, "Login exception", e)
            return@withContext false
        }
    }

    suspend fun fetchHtml(endpoint: String): String = withContext(Dispatchers.IO) {
        try {
            val url = if (endpoint.startsWith("http")) endpoint else "$BASE_URL/$endpoint"
            Log.d(TAG, "Fetching HTML from background URL: $url")
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .build()

            client.newCall(request).execute().use { response ->
                val html = response.body?.string() ?: ""
                Log.d(TAG, "Fetched HTML length from $url: ${html.length}")
                return@withContext html
            }
        } catch (e: Exception) {
            Log.e(TAG, "Fetch HTML exception for $endpoint", e)
            return@withContext ""
        }
    }

    suspend fun fetchScheduleByTahunAjaran(tahunAjaran: String): String = withContext(Dispatchers.IO) {
        try {
            val url = "$BASE_URL/mahasiswa/jadwal/"
            val formBody = FormBody.Builder()
                .add("mata_kuliah", "")
                .add("tahun_ajaran", tahunAjaran)
                .add("hari", "")
                .build()

            val request = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .header("X-Requested-With", "XMLHttpRequest")
                .post(formBody)
                .build()

            client.newCall(request).execute().use { response ->
                val html = response.body?.string() ?: ""
                Log.d(TAG, "Fetched schedule tahun_ajaran=$tahunAjaran length: ${html.length}")
                return@withContext html
            }
        } catch (e: Exception) {
            Log.e(TAG, "Fetch schedule exception for tahun_ajaran=$tahunAjaran", e)
            return@withContext ""
        }
    }

    suspend fun visitAttendanceUrl(cekUrl: String): Boolean = withContext(Dispatchers.IO) {
        if (cekUrl.isBlank()) return@withContext false
        try {
            val url = SikuliScraper.normalizeUrl(cekUrl)
            Log.d(TAG, "Visiting attendance meeting URL: $url")
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .build()

            client.newCall(request).execute().use { response ->
                val html = response.body?.string() ?: ""
                val valid = response.isSuccessful && !SikuliScraper.isLoginPage(html)
                Log.d(TAG, "Attendance visit $url -> code=${response.code}, valid=$valid")
                return@withContext valid
            }
        } catch (e: Exception) {
            Log.e(TAG, "Visit attendance exception for $cekUrl", e)
            return@withContext false
        }
    }

    suspend fun uploadTaskFile(
        detailUrl: String,
        submissionUrl: String,
        file: File
    ): TaskUploadResult = withContext(Dispatchers.IO) {
        try {
            val targetDetailUrl = when {
                detailUrl.isNotBlank() -> SikuliScraper.normalizeUrl(detailUrl)
                submissionUrl.contains("/mahasiswa/jadwal/belajar/") -> SikuliScraper.normalizeUrl(submissionUrl)
                else -> ""
            }

            var resolvedActionUrl = if (submissionUrl.isNotBlank() && !submissionUrl.contains("/mahasiswa/jadwal/belajar/")) {
                SikuliScraper.normalizeUrl(submissionUrl)
            } else {
                ""
            }
            var hiddenFields = emptyMap<String, String>()

            if (targetDetailUrl.isNotBlank()) {
                val detailHtml = fetchHtml(targetDetailUrl)
                if (SikuliScraper.isLoginPage(detailHtml)) {
                    Log.w(TAG, "Session expired while loading task detail page $targetDetailUrl")
                    return@withContext TaskUploadResult(false, "Sesi login SIKULI berakhir. Silakan login kembali.")
                }
                val parsed = SikuliScraper.parseBelajarTaskDetail(detailHtml)
                if (parsed != null) {
                    if (parsed.submissionActionUrl.isNotBlank()) {
                        resolvedActionUrl = parsed.submissionActionUrl
                    }
                    hiddenFields = parsed.hiddenFields
                }
            }

            if (resolvedActionUrl.isBlank()) {
                Log.w(TAG, "No submission action URL found for detailUrl=$detailUrl submissionUrl=$submissionUrl")
                return@withContext TaskUploadResult(false, "Form pengumpulan tugas tidak ditemukan di SIKULI.")
            }

            val mimeType = when (file.extension.lowercase()) {
                "pdf" -> "application/pdf"
                "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                "doc" -> "application/msword"
                "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                "pptx" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
                "jpg", "jpeg" -> "image/jpeg"
                "png" -> "image/png"
                "zip" -> "application/zip"
                else -> "application/octet-stream"
            }

            val fileRequestBody = file.asRequestBody(mimeType.toMediaTypeOrNull())
            val multipartBuilder = MultipartBody.Builder()
                .setType(MultipartBody.FORM)

            hiddenFields.forEach { (key, value) ->
                multipartBuilder.addFormDataPart(key, value)
            }

            multipartBuilder
                .addFormDataPart("jenis", "data_file")
                .addFormDataPart("text", "")
                .addFormDataPart("url", "")
                .addFormDataPart("userfile", file.name, fileRequestBody)

            val request = Request.Builder()
                .url(resolvedActionUrl)
                .header("User-Agent", USER_AGENT)
                .header("Referer", targetDetailUrl.ifBlank { BASE_URL })
                .post(multipartBuilder.build())
                .build()

            client.newCall(request).execute().use { response ->
                val respBody = response.body?.string() ?: ""
                val responseDoc = org.jsoup.Jsoup.parse(respBody)
                val feedback = responseDoc.select(
                    ".alert-danger, .text-danger, .invalid-feedback, [role=alert]"
                ).text().replace(Regex("\\s+"), " ").trim()
                val responseText = responseDoc.text().replace(Regex("\\s+"), " ").trim()
                val rejectionText = feedback.ifBlank { responseText }
                val rejectionPattern = Regex(
                    "gagal|ditolak|tidak berhasil|ukuran file|ekstensi|format file|wajib diisi|file harus",
                    RegexOption.IGNORE_CASE
                )
                val isLoginPage = SikuliScraper.isLoginPage(respBody)
                val isRejected = rejectionPattern.containsMatchIn(rejectionText)
                val success = response.isSuccessful && !isLoginPage && !isRejected
                val message = when {
                    isLoginPage -> "Sesi login SIKULI berakhir. Silakan login kembali."
                    isRejected -> rejectionText.take(MAX_UPLOAD_FEEDBACK_LENGTH)
                    !response.isSuccessful -> "SIKULI menolak unggahan (HTTP ${response.code})."
                    else -> "Berkas berhasil diunggah ke SIKULI."
                }
                Log.d(TAG, "Upload task to $resolvedActionUrl -> code=${response.code}, success=$success")
                return@withContext TaskUploadResult(success, message)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Upload task exception", e)
            return@withContext TaskUploadResult(false, "Unggah gagal: ${e.localizedMessage ?: "kesalahan jaringan"}.")
        }
    }

    companion object {
        private const val TAG = "SikuliSessionManager"
        private const val MAX_UPLOAD_FEEDBACK_LENGTH = 240
        const val BASE_URL = "https://sikuli.umri.ac.id"
        private const val USER_AGENT = "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
    }
}
