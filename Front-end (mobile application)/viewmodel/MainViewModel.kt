package com.hyper.medapp.viewmodel

import android.content.Context
import android.net.Uri
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hyper.medapp.data.TokenManager
import com.hyper.medapp.network.AuthResponse
import com.hyper.medapp.network.LoginRequest
import com.hyper.medapp.network.RefreshRequest
import com.hyper.medapp.network.RegisterRequest
import com.hyper.medapp.network.RetrofitInstance
import com.hyper.medapp.network.UserResponse
import com.hyper.medapp.network.AppointmentSlot
import com.hyper.medapp.network.Doctor

import com.hyper.medapp.network.BloodTestResponse
import com.hyper.medapp.network.BloodTestRequest

import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import retrofit2.HttpException
import java.time.LocalDate
import java.time.Period
import java.io.IOException
import java.io.File
import java.io.FileOutputStream
import android.util.Base64
import androidx.annotation.RequiresApi
import com.hyper.medapp.network.BookingRequest
import com.hyper.medapp.network.MedicalTestRequest
import com.hyper.medapp.network.MedicalTestResponse
import com.hyper.medapp.network.UserUpdateRequest
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody


@RequiresApi(Build.VERSION_CODES.O)
class MainViewModel(private val tokenManager: TokenManager) : ViewModel() {

    var notificationMessage by mutableStateOf<String?>(null)
    var isLoading by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    var accessToken by mutableStateOf<String?>(null)
    var refreshToken by mutableStateOf<String?>(null)
    var tokenType by mutableStateOf<String?>(null)
    var accountName by mutableStateOf<String?>(null)
    var userProfile by mutableStateOf<UserResponse?>(null)
    var privilegeValue by mutableStateOf<Int?>(null)
    var doctorsList by mutableStateOf<List<Doctor>>(emptyList())
    var selectedDoctor by mutableStateOf<Doctor?>(null)
    var targetSpecialization by mutableStateOf<String?>(null)
    var selectedDate by mutableStateOf<LocalDate>(LocalDate.now())
    var appointmentSlots by mutableStateOf<List<AppointmentSlot>>(emptyList())
    var selectedSlot by mutableStateOf<AppointmentSlot?>(null)
    var myAppointmentsList by mutableStateOf<List<AppointmentSlot>>(emptyList())
    var bloodTestResult by mutableStateOf<BloodTestResponse?>(null)

    init {
        viewModelScope.launch {
            launch {
                tokenManager.accessToken.collect { accessToken = it }
            }
            launch {
                tokenManager.refreshToken.collect { refreshToken = it }
            }
            launch {
                tokenManager.accountName.collect { accountName = it }
            }
        }
    }

    fun clearNotification() {
        notificationMessage = null
    }

    fun logout() {
        viewModelScope.launch { tokenManager.clearTokens() }
        accessToken = null
        refreshToken = null
        tokenType = null
        accountName = null
        privilegeValue = null
        notificationMessage = "Вы вышли из аккаунта!"
    }

    fun register(username: String, email: String, password: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            isLoading = true
            error = null
            try {
                val response = RetrofitInstance.auth.register(
                    RegisterRequest(username, email, password)
                )
                handleAuthSuccess(response, username)
                notificationMessage = "Регистрация успешна! Добро пожаловать, $username."
                onSuccess()
            } catch (e: Exception) {
                error = parseError(e)
            } finally {
                isLoading = false
            }
        }
    }

    fun login(username: String, password: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            isLoading = true
            error = null
            try {
                val response = RetrofitInstance.auth.login(
                    LoginRequest(username, password)
                )
                handleAuthSuccess(response, username)
                notificationMessage = "Успешный вход!"
                onSuccess()
            } catch (e: Exception) {
                error = parseError(e)
            } finally {
                isLoading = false
            }
        }
    }

    fun refresh(onSuccess: () -> Unit) {
        viewModelScope.launch {
            isLoading = true
            error = null
            try {
                val username = accountName ?: tokenManager.accountName.first() ?: ""
                val response = RetrofitInstance.auth.refresh(
                    RefreshRequest(refreshToken ?: "")
                )
                handleAuthSuccess(response, username)
                onSuccess()
            } catch (e: Exception) {
                error = parseError(e)
                if (e is HttpException && e.code() == 401) {
                    logout()
                }
            } finally {
                isLoading = false
            }
        }
    }

    fun deleteAccount(onSuccess: () -> Unit) {
        viewModelScope.launch {
            isLoading = true
            error = null
            try {
                val token = accessToken ?: ""
                val authHeader = "Bearer $token"

                RetrofitInstance.api.deleteAccount(authHeader)

                tokenManager.clearTokens()

                accessToken = null
                refreshToken = null
                accountName = null
                userProfile = null

                notificationMessage = "Аккаунт и все данные успешно удалены."

                onSuccess()

            } catch (e: Exception) {
                error = parseError(e)
            } finally {
                isLoading = false
            }
        }
    }

    private suspend fun handleAuthSuccess(response: AuthResponse, username: String) {
        accessToken = response.access_token
        refreshToken = response.refresh_token
        tokenType = response.token_type
        accountName = username
        tokenManager.saveTokens(response.access_token, response.refresh_token, username)
    }

    fun uploadAvatar(context: Context, uri: Uri) {
        viewModelScope.launch {
            isLoading = true
            error = null
            try {
                val file = uriToFile(context, uri) ?: return@launch
                val requestFile = file.asRequestBody("image/*".toMediaTypeOrNull())
                val body = MultipartBody.Part.createFormData("file", file.name, requestFile)

                val authHeader = "Bearer ${accessToken ?: ""}"
                userProfile = RetrofitInstance.api.uploadAvatar(authHeader, body)
                notificationMessage = "Аватар обновлен!"
            } catch (e: Exception) {
                error = parseError(e)
                // Если сервер нас не узнал с кодом ошибки 401, то - принудительно разлогиниваем:
                if (e is HttpException && e.code() == 401) {
                    logout()
                }
            } finally {
                isLoading = false
            }
        }
    }

    fun deleteAvatar() {
        viewModelScope.launch {
            isLoading = true
            error = null
            try {
                val authHeader = "Bearer ${accessToken ?: ""}"
                userProfile = RetrofitInstance.api.deleteAvatar(authHeader)
                notificationMessage = "Аватар удален!"
            } catch (e: Exception) {
                error = parseError(e)
            } finally {
                isLoading = false
            }
        }
    }

    // Функция для обновления данных профиля
    fun updateProfile(gender: String, birthDate: String) {
        viewModelScope.launch {
            try {
                val authHeader = "Bearer ${accessToken ?: ""}"
                val response = RetrofitInstance.api.updateProfile(authHeader, UserUpdateRequest(gender, birthDate))

                userProfile = response.copy()

                notificationMessage = "Данные успешно сохранены!"
            } catch (e: Exception) {
                error = parseError(e)
            }
        }
    }

    fun calculateAge(birthDateStr: String?): String {
        if (birthDateStr.isNullOrEmpty()) return "30" // по умолчанию
        return try {
            val birthDate = LocalDate.parse(birthDateStr)
            Period.between(birthDate, LocalDate.now()).years.toString()
        } catch (e: Exception) {
            "30"
        }
    }


    private fun parseError(e: Exception): String {
        return when (e) {
            is HttpException -> {
                when (e.code()) {
                    400 -> "Неверные данные запроса."
                    401 -> "Ошибка авторизации. Проверьте пароль или перезайдите в аккаунт (сессия истекла)."
                    403 -> "Доступ запрещен."
                    404 -> "Ресурс не найден."
                    409 -> "Опа, такой пользователь уже у нас есть или слот занят."
                    500 -> "Ошибка сервера. Попробуйте позже."
                    else -> "Ошибка сети: ${e.code()}"
                }
            }
            is IOException -> "Нет подключения к интернету. Проверьте интернет соединение."
            else -> e.localizedMessage ?: "Произошла неизвестная ошибка"
        }
    }


    fun fetchUserProfile() {
        viewModelScope.launch {
            if (accessToken.isNullOrEmpty()) return@launch

            isLoading = true
            try {
                val token = accessToken ?: ""
                val authHeader = "Bearer $token"

                val response = RetrofitInstance.api.getUserProfile(authHeader)

                userProfile = response

                if (accountName != response.username) {
                    accountName = response.username
                }

            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                isLoading = false
            }
        }
    }


    private fun uriToFile(context: Context, uri: Uri): File? {
        return try {
            val contentResolver = context.contentResolver
            val myFile = File(context.cacheDir, "temp_image.jpg")

            val inputStream = contentResolver.openInputStream(uri)
            val outputStream = FileOutputStream(myFile)

            inputStream?.use { input ->
                outputStream.use { output ->
                    input.copyTo(output)
                }
            }
            myFile
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }
    
    fun fetchDoctors() {
        viewModelScope.launch {
            isLoading = true
            error = null
            try {
                doctorsList = RetrofitInstance.api.getDoctors()
            } catch (e: Exception) {
                error = parseError(e)
            } finally {
                isLoading = false
            }
        }
    }

    fun fetchSlots() {
        val doctor = selectedDoctor ?: return
        viewModelScope.launch {
            isLoading = true
            error = null
            appointmentSlots = emptyList()
            selectedSlot = null

            try {
                val dateString = selectedDate.toString()
                val slots = RetrofitInstance.api.getSlots(doctor.id, dateString)
                appointmentSlots = slots
            } catch (e: Exception) {
                error = parseError(e)
            } finally {
                isLoading = false
            }
        }
    }

    fun bookAppointment(onSuccess: () -> Unit) {
        val slot = selectedSlot ?: return
        val doctor = selectedDoctor ?: return

        viewModelScope.launch {
            isLoading = true
            error = null
            try {
                val token = accessToken ?: ""
                val authHeader = "Bearer $token"

                RetrofitInstance.api.bookSlot(authHeader, BookingRequest(slot.id))

                notificationMessage = "Вы успешно записаны к ${doctor.full_name} на ${slot.slot_time} (${selectedDate})"
                onSuccess()

                selectedDoctor = null
                selectedSlot = null
                appointmentSlots = emptyList()

            } catch (e: Exception) {
                error = parseError(e)
                if (e is HttpException && e.code() == 409) {
                    fetchSlots()
                }
            } finally {
                isLoading = false
            }
        }
    }


    fun fetchMyAppointments(onUnauthorized: () -> Unit) {
        viewModelScope.launch {
            isLoading = true
            error = null
            try {
                val token = accessToken ?: ""
                val authHeader = "Bearer $token"

                val response = RetrofitInstance.api.getMyAppointments(authHeader)
                myAppointmentsList = response

            } catch (e: Exception) {
                error = parseError(e)
                if (e is HttpException && e.code() == 401) {
                    logout()
                    onUnauthorized()
                }
            } finally {
                isLoading = false
            }
        }
    }






    fun clearBloodTestState() {
        bloodTestResult = null
        error = null
    }

    fun analyzeBlood(hemoglobin: Float, erythrocytes: Float, leukocytes: Float, platelets: Float) {
        viewModelScope.launch {
            isLoading = true
            error = null
            bloodTestResult = null

            try {
                val token = accessToken ?: ""
                val authHeader = "Bearer $token"

                val request = BloodTestRequest(hemoglobin, erythrocytes, leukocytes, platelets)
                val response = RetrofitInstance.api.analyzeBlood(authHeader, request)

                bloodTestResult = response
            } catch (e: Exception) {
                error = parseError(e)
            } finally {
                isLoading = false
            }
        }
    }


    var testResult by mutableStateOf<MedicalTestResponse?>(null)
    fun analyzeTest(type: String, age: Int, gender: String, params: Map<String, Float>) {
        viewModelScope.launch {
            isLoading = true
            error = null
            testResult = null
            try {
                val authHeader = "Bearer ${accessToken ?: ""}"
                val request = MedicalTestRequest(type, age, gender, params)
                testResult = RetrofitInstance.api.analyzeTest(authHeader, request)
            } catch (e: Exception) {
                error = parseError(e)
            } finally {
                isLoading = false
            }
        }
    }
}


