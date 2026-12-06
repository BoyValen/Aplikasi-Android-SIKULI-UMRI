package app.sikuli.umri.ui.login

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import app.sikuli.umri.SikuliApplication
import app.sikuli.umri.data.repository.SikuliRepository
import java.io.IOException
import kotlinx.coroutines.launch

class LoginViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as SikuliApplication
    private val repository = SikuliRepository(app.database, app.preferences)

    private val _isLoading = MutableLiveData<Boolean>()
    val isLoading: LiveData<Boolean> = _isLoading

    private val _loginResult = MutableLiveData<Boolean>()
    val loginResult: LiveData<Boolean> = _loginResult

    private val _errorMessage = MutableLiveData<String>()
    val errorMessage: LiveData<String> = _errorMessage

    fun isLoggedIn(): Boolean = app.preferences.isLoggedIn()

    fun login(nim: String, pass: String) {
        if (nim.isBlank() || pass.isBlank()) {
            _errorMessage.value = "NIM dan Kata Sandi tidak boleh kosong."
            return
        }

        viewModelScope.launch {
            _errorMessage.value = ""
            _isLoading.value = true
            val success = try {
                repository.login(nim, pass)
            } catch (e: IOException) {
                _errorMessage.value = e.message ?: "Tidak dapat menghubungi website SIKULI."
                false
            } finally {
                _isLoading.value = false
            }

            if (success) {
                _loginResult.value = true
            } else if (_errorMessage.value.isNullOrEmpty()) {
                _errorMessage.value = "Gagal login. Periksa NIM dan Kata Sandi Anda."
            }
        }
    }
}
