package com.kalyx.app.data.local

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max

object MediaHelper {
    suspend fun compressUriToJpeg(
        context: Context,
        uri: Uri,
        maxDimension: Int = 1600,
        quality: Int = 82
    ): File? = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val decoded = resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            } ?: return@runCatching null

            val maxSide = max(decoded.width, decoded.height)
            val bitmap = if (maxSide > maxDimension) {
                val scale = maxDimension.toFloat() / maxSide
                val newW = (decoded.width * scale).toInt().coerceAtLeast(1)
                val newH = (decoded.height * scale).toInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(decoded, newW, newH, true).also {
                    if (it != decoded) decoded.recycle()
                }
            } else {
                decoded
            }

            val outFile = File(context.cacheDir, "kalyx_img_${System.currentTimeMillis()}.jpg")
            FileOutputStream(outFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, quality, fos)
            }
            bitmap.recycle()
            outFile
        }.getOrNull()
    }
}
