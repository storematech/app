package com.quizmaker.android.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.net.Uri
import com.quizmaker.android.core.network.AppResult
import com.quizmaker.android.core.network.safeCall
import com.quizmaker.android.util.AiAttachmentUtils
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.storage.storage
import io.ktor.client.request.header
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AssessmentImageRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val supabase: SupabaseClient
) {
    suspend fun upload(userId: String, uri: Uri): AppResult<String> {
        val bytes = withContext(Dispatchers.IO) { runCatching { compress(uri) }.getOrNull() }
            ?: return AppResult.Error("Couldn’t prepare this image. Choose a different photo.")
        return uploadPreparedJpeg(userId, bytes)
    }

    internal suspend fun uploadPreparedJpeg(userId: String, bytes: ByteArray): AppResult<String> {
        return safeCall(notifyOnError = false) {
            val hash = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
            val path = "$userId/$hash.jpg"
            val bucket = supabase.storage.from("quiz-media")
            try {
                bucket.upload(path, bytes) {
                    contentType = ContentType.Image.JPEG
                    httpOverride { header(HttpHeaders.CacheControl, "31536000") }
                }
            } catch (error: RestException) {
                // Using the same content-addressed paths as the website makes a duplicate a valid result.
                if (error.statusCode != 409 && !error.error.contains("Duplicate", ignoreCase = true) &&
                    !error.error.contains("already exists", ignoreCase = true)
                ) throw error
            }
            bucket.publicUrl(path)
        }
    }

    internal suspend fun prepareJpeg(uri: Uri, maxBytes: Int = 256 * 1024): ByteArray = withContext(Dispatchers.IO) {
        runCatching { compress(uri, maxBytes) }.getOrNull() ?: throw StudioFailure("Couldn’t prepare this image.")
    }

    internal suspend fun prepareJpeg(bytes: ByteArray): ByteArray = withContext(Dispatchers.IO) {
        val file = java.io.File.createTempFile("slide-image-", ".jpg", context.cacheDir)
        try {
            file.writeBytes(bytes)
            prepareJpeg(Uri.fromFile(file))
        } finally { file.delete() }
    }

    private fun compress(uri: Uri, maxBytes: Int = 256 * 1024): ByteArray? {
        val decoded = runCatching { AiAttachmentUtils.decodeSampledBitmap(context, uri, 1440) }.getOrNull()
            ?: return null
        val source = runCatching { AiAttachmentUtils.applyExifRotation(context, uri, decoded) }.getOrDefault(decoded)
        if (source !== decoded) decoded.recycle()
        val output = ByteArrayOutputStream()
        val paint = Paint(Paint.FILTER_BITMAP_FLAG)
        var width = source.width
        var height = source.height
        try {
            repeat(5) { attempt ->
                val scaled = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                try {
                    Canvas(scaled).apply {
                        drawColor(android.graphics.Color.WHITE)
                        drawBitmap(source, null, Rect(0, 0, width, height), paint)
                    }
                    output.reset()
                    if (scaled.compress(Bitmap.CompressFormat.JPEG, if (attempt == 0) 86 else 80, output) && output.size() <= maxBytes) {
                        return output.toByteArray()
                    }
                } finally {
                    scaled.recycle()
                }
                width = (width * 0.8).toInt().coerceAtLeast(1)
                height = (height * 0.8).toInt().coerceAtLeast(1)
            }
            return null
        } finally {
            source.recycle()
        }
    }
}
