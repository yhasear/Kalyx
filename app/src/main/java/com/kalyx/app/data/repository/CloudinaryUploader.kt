package com.kalyx.app.data.repository

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import org.json.JSONObject
import java.io.File

object CloudinaryConfig {
    const val CLOUD_NAME = "zmbn59eg"
    const val UPLOAD_PRESET = "kalyx_unsigned"
}

class CloudinaryUploader(
    private val client: OkHttpClient = OkHttpClient()
) {
    /**
     * Uploads audio ("video" resource type in Cloudinary) or image ("image").
     * Returns the HTTPS secure_url on success.
     */
    suspend fun uploadFile(
        file: File,
        resourceType: String, // "video" for audio/m4a, "image" for jpg/png
        mimeType: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val endpoint =
                "https://api.cloudinary.com/v1_1/${CloudinaryConfig.CLOUD_NAME}/$resourceType/upload"

            val body = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("upload_preset", CloudinaryConfig.UPLOAD_PRESET)
                .addFormDataPart(
                    "file",
                    file.name,
                    file.asRequestBody(mimeType.toMediaType())
                )
                .build()

            val request = Request.Builder()
                .url(endpoint)
                .post(body)
                .build()

            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    error("Upload failed (${response.code}): $raw")
                }
                JSONObject(raw).getString("secure_url")
            }
        }
    }
}
