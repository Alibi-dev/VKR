package com.hyper.medapp.network

import android.content.Context
import com.hyper.medapp.data.TokenManager
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Header
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.Multipart
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

import com.google.gson.annotations.SerializedName


data class AuthResponse(
    val access_token: String,
    val refresh_token: String,
    val token_type: String
)

data class RegisterRequest(
    val username: String,
    val email: String,
    val password: String
)

data class LoginRequest(
    val username: String,
    val password: String
)

data class RefreshRequest(
    val refresh_token: String
)

data class UserResponse(
    val id: Int,
    val username: String,
    val email: String,
    val avatar: String?,
    val gender: String?,
    @SerializedName("birth_date")
    val birthDate: String? // "Год-месяц-день"
)

data class UserUpdateRequest(
    val gender: String?,
    @SerializedName("birth_date")
    val birthDate: String?
)

data class DeleteResponse(
    val detail: String
)


data class Doctor(
    val id: Int,
    val full_name: String,
    val specialization: String
)
data class AppointmentSlot(
    val id: Int,
    val doctor_id: Int,
    val slot_date: String, // "Год-месяц-день"
    val slot_time: String, // "Часы-минуты-секунды"
    val is_available: Boolean,
    val doctor_name: String? = null
)
data class BookingRequest(
    val slot_id: Int
)

data class BloodTestRequest(
    val hemoglobin: Float,
    val erythrocytes: Float,
    val leukocytes: Float,
    val platelets: Float
)

data class BloodTestResponse(
    val status: String,
    val message: String,
    val needs_doctor: Boolean
)

data class MedicalTestRequest(
    val test_type: String,
    val age: Int,
    val gender: String,
    val parameters: Map<String, Float>
)

data class TestParameterResult(
    val parameter_name: String,
    val user_value: Float,
    val normal_range: String,
    val status: String, //"normal", "warning", "critical"
    val interpretation: String
)

data class MedicalTestResponse(
    val status: String, //"ok", "warning", "critical"
    val message: String,
    val results: List<TestParameterResult>,
    val needs_doctor: Boolean,
    val recommended_specialists: List<String> = emptyList(),

    @SerializedName("processing_time_ms") val processingTimeMs: Double? = null
)

interface AuthService {
    @POST("/register")
    suspend fun register(@Body request: RegisterRequest): AuthResponse

    @POST("/login")
    suspend fun login(@Body request: LoginRequest): AuthResponse

    @POST("/refresh")
    suspend fun refresh(@Body request: RefreshRequest): AuthResponse

}

object RetrofitInstance {
    private const val BASE_URL = "http://10.0.2.2:8000" //адрес сервера

    private var retrofit: Retrofit? = null

    fun init(context: Context) {
        if (retrofit != null) return

        val tokenManager = TokenManager(context)
        val authenticator = AuthAuthenticator(tokenManager)

        val loggingInterceptor = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BODY
        }

        val client = OkHttpClient.Builder()
            .addInterceptor(loggingInterceptor)
            .authenticator(authenticator)
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()

        retrofit = Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }

    val auth: AuthService by lazy {
        retrofit!!.create(AuthService::class.java)
    }

    val api: ApiService by lazy {
        retrofit!!.create(ApiService::class.java)
    }
}

interface ApiService {
    @GET("/me")
    suspend fun getUserProfile(
        @Header("Authorization") authHeader: String
    ): UserResponse

    @DELETE("/me")
    suspend fun deleteAccount(
        @Header("Authorization") authHeader: String
    ): DeleteResponse

    @PUT("/me")
    suspend fun updateProfile(
        @Header("Authorization") authHeader: String,
        @Body request: UserUpdateRequest
    ): UserResponse

    @Multipart
    @POST("/avatar")
    suspend fun uploadAvatar(
        @Header("Authorization") authHeader: String,
        @Part file: MultipartBody.Part
    ): UserResponse

    @DELETE("/avatar")
    suspend fun deleteAvatar(
        @Header("Authorization") authHeader: String
    ): UserResponse


    // Reserve for doctors
    @GET("/doctors")
    suspend fun getDoctors(): List<Doctor>

    @GET("/slots")
    suspend fun getSlots(
        @Query("doctor_id") doctorId: Int,
        @Query("date") date: String
    ): List<AppointmentSlot>

    @POST("/book")
    suspend fun bookSlot(
        @Header("Authorization") authHeader: String,
        @Body request: BookingRequest
    ): AppointmentSlot

    @GET("/my-appointments")
    suspend fun getMyAppointments(
        @Header("Authorization") authHeader: String
    ): List<AppointmentSlot>



    @POST("/analyze-blood")
    suspend fun analyzeBlood(
        @Header("Authorization") authHeader: String,
        @Body request: BloodTestRequest
    ): BloodTestResponse


    @POST("/analyze-test")
    suspend fun analyzeTest(
        @Header("Authorization") authHeader: String,
        @Body request: MedicalTestRequest
    ): MedicalTestResponse

}
