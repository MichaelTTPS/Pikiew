package com.example.pikiew.data.repository

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import org.json.JSONObject
import java.io.File

object CloudinaryRepository {

    private val cloudName = ""
    private val uploadPreset = ""
    private val uploadUrl = "https://api.cloudinary.com/v1_1/$cloudName/image/upload"
    private val client = OkHttpClient()

    suspend fun subirImagen(archivo: File): Result<String> {
        return withContext(Dispatchers.IO) {
            if (cloudName.isBlank() || uploadPreset.isBlank()) {
                return@withContext Result.failure(IllegalStateException("Subida de imagenes deshabilitada hasta configurar almacenamiento separado."))
            }
            try {
                val requestBody = MultipartBody.Builder()
                    .setType(MultipartBody.FORM)
                    .addFormDataPart(
                        "file",
                        archivo.name,
                        archivo.asRequestBody("image/*".toMediaTypeOrNull())
                    )
                    .addFormDataPart("upload_preset", uploadPreset)
                    .build()

                val request = Request.Builder()
                    .url(uploadUrl)
                    .post(requestBody)
                    .build()

                val response = client.newCall(request).execute()
                val responseBody = response.body?.string()

                if (response.isSuccessful && responseBody != null) {
                    val json = JSONObject(responseBody)
                    val url = json.getString("secure_url")
                    Result.success(url)
                } else {
                    Result.failure(Exception("Error: ${response.code} - $responseBody"))
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }
}