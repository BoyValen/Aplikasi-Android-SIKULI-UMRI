package app.sikuli.umri.ui.upload

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import app.sikuli.umri.SikuliApplication
import app.sikuli.umri.data.repository.SikuliRepository
import app.sikuli.umri.databinding.ActivityUploadTaskBinding
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream

class UploadTaskActivity : AppCompatActivity() {

    private lateinit var binding: ActivityUploadTaskBinding
    private var selectedFile: File? = null
    private var taskId: String = ""
    private var detailUrl: String = ""
    private var submissionUrl: String = ""

    private val filePickerLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val uri = result.data?.data ?: return@registerForActivityResult
            handleSelectedFile(uri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityUploadTaskBinding.inflate(layoutInflater)
        setContentView(binding.root)

        taskId = intent.getStringExtra(EXTRA_TASK_ID) ?: ""
        detailUrl = intent.getStringExtra(EXTRA_DETAIL_URL) ?: ""
        submissionUrl = intent.getStringExtra(EXTRA_SUBMISSION_URL) ?: ""
        val taskTitle = intent.getStringExtra(EXTRA_TASK_TITLE) ?: "Tugas SIKULI"
        val subject = intent.getStringExtra(EXTRA_SUBJECT) ?: "Mata Kuliah"

        binding.tvTaskName.text = "$taskTitle ($subject)"
        binding.btnSelectFile.text = "Pilih File (.pdf/.docx/.xlsx/.pptx/.jpg/.png)"

        binding.btnSelectFile.setOnClickListener {
            openFilePicker()
        }

        binding.btnSubmitUpload.setOnClickListener {
            uploadFile()
        }
    }

    private fun openFilePicker() {
        val intent = Intent(Intent.ACTION_GET_CONTENT).apply {
            type = "*/*"
            putExtra(
                Intent.EXTRA_MIME_TYPES,
                arrayOf(
                    "application/pdf",
                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                    "application/msword",
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                    "application/vnd.openxmlformats-officedocument.presentationml.presentation",
                    "image/jpeg",
                    "image/png",
                    "application/zip"
                )
            )
        }
        filePickerLauncher.launch(Intent.createChooser(intent, "Pilih Berkas Tugas"))
    }

    private fun handleSelectedFile(uri: Uri) {
        val fileName = getFileName(uri)
        val ext = fileName.substringAfterLast('.', "").lowercase()
        val allowedExtensions = setOf("pdf", "docx", "xlsx", "pptx", "jpg", "jpeg", "png")
        if (ext !in allowedExtensions) {
            Toast.makeText(
                this,
                "Ekstensi harus .pdf, .docx, .xlsx, .pptx, .jpg, .jpeg, atau .png",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        val safeFileName = fileName.substringAfterLast('/').substringAfterLast('\\')
        val tempFile = File(cacheDir, safeFileName)
        val copied = contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(tempFile).use { output ->
                input.copyTo(output)
            }
            true
        } ?: false

        if (!copied) {
            Toast.makeText(this, "File tidak dapat dibaca.", Toast.LENGTH_LONG).show()
            return
        }

        if (tempFile.length() > MAX_FILE_SIZE_BYTES) {
            tempFile.delete()
            Toast.makeText(this, "Ukuran file terlalu besar (Maksimal 5 MiB).", Toast.LENGTH_LONG).show()
            return
        }

        selectedFile = tempFile
        binding.tvSelectedFile.text = "File Terpilih: $fileName (${tempFile.length() / 1024} KB)"
        binding.btnSubmitUpload.isEnabled = true
    }

    private fun getFileName(uri: Uri): String {
        var name = "tugas_file"
        contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (nameIndex != -1 && cursor.moveToFirst()) {
                name = cursor.getString(nameIndex)
            }
        }
        return name
    }

    private fun uploadFile() {
        val file = selectedFile ?: return
        val app = application as SikuliApplication
        val repository = SikuliRepository(app.database, app.preferences)

        binding.progressBar.visibility = View.VISIBLE
        binding.btnSubmitUpload.isEnabled = false

        lifecycleScope.launch {
            val result = repository.uploadTaskFile(taskId, detailUrl, submissionUrl, file)
            binding.progressBar.visibility = View.GONE

            if (result.success) {
                Toast.makeText(
                    this@UploadTaskActivity,
                    result.message,
                    Toast.LENGTH_LONG
                ).show()
                finish()
            } else {
                binding.btnSubmitUpload.isEnabled = true
                Toast.makeText(
                    this@UploadTaskActivity,
                    result.message,
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    companion object {
        const val EXTRA_TASK_ID = "extra_task_id"
        const val EXTRA_TASK_TITLE = "extra_task_title"
        const val EXTRA_SUBJECT = "extra_subject"
        const val EXTRA_DETAIL_URL = "extra_detail_url"
        const val EXTRA_SUBMISSION_URL = "extra_submission_url"
        private const val MAX_FILE_SIZE_BYTES = 5L * 1024 * 1024
    }
}
