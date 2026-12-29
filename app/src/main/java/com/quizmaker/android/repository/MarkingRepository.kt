package com.quizmaker.android.repository

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.postgrest.postgrest
import io.ktor.client.request.header
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.http.HttpMethod
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import java.io.File
import java.io.RandomAccessFile
import java.net.URI
import java.security.MessageDigest
import javax.inject.Inject

internal const val MAX_MARKING_FILE = 50 * 1024 * 1024

internal interface MarkingWorkspaceData {
    suspend fun request(action: String, examId: String? = null, data: JsonObject? = null): JsonObject
    suspend fun file(exam: String, file: String): ByteArray
    suspend fun upload(exam: String, uri: Uri, kind: String, mode: String, progress: (Float) -> Unit)
}

internal class MarkingRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val api: StudioApi,
    private val db: SupabaseClient
) : MarkingWorkspaceData {
    override suspend fun request(action: String, examId: String?, data: JsonObject?): JsonObject {
        val request = fields("action" to action).let { if (examId == null) it else it.with("examId", examId) }
        return api.call("/api/ai-marking", request.with("data", data)) as? JsonObject ?: obj()
    }

    suspend fun archivedIds(): Set<String>? = try {
        db.postgrest.rpc("list_archived_ai_marking_exams").decodeList<JsonObject>()
            .map { it.text("id") }.toSet()
    } catch (error: RestException) {
        if (error.statusCode == 404 && error.error.contains("PGRST202")) null else throw error
    }

    suspend fun setArchived(id: String, archived: Boolean) {
        val changed = db.postgrest.rpc(
            "set_ai_marking_exam_archived",
            fields("p_exam_id" to id).with("p_archived", archived)
        ).decodeAs<Boolean>()
        if (!changed) throw StudioFailure("This exam is no longer available. Refresh the list.")
    }

    override suspend fun file(exam: String, file: String): ByteArray {
        val url = request("file", exam, fields("id" to file)).text("url")
        return api.download(url, MAX_MARKING_FILE, allowSignedStorage = true)
    }

    override suspend fun upload(exam: String, uri: Uri, kind: String, mode: String, progress: (Float) -> Unit) {
        val file = withContext(Dispatchers.IO) { prepare(uri, kind) }
        try {
            val ticket = request("reserve", exam, fields("kind" to kind, "mode" to mode, "mime" to file.mime,
                "name" to file.name.takeLast(220), "sha256" to file.hash).with("bytes", file.temp.length()))
            if (ticket.text("status") != "uploading") {
                if (kind == "answers") throw StudioFailure("This PDF was already uploaded.")
                return
            }
            if (!ticket.flag("uploaded")) {
                withContext(Dispatchers.IO) { uploadChunks(ticket, file, progress) }
            }
            request("finish", exam, fields("id" to ticket.text("id")))
            progress(1f)
        } finally { file.temp.delete() }
    }

    private data class LocalFile(val temp: File, val name: String, val mime: String, val hash: String)

    private fun prepare(uri: Uri, kind: String): LocalFile {
        val resolver = context.contentResolver
        val name = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0) else null
        }.orEmpty().ifBlank { "Answer sheet.pdf" }
        val allowed = if (kind == "answers") listOf("application/pdf") else listOf("application/pdf","image/jpeg","image/png","image/webp")
        val mime = resolver.getType(uri).takeIf { it in allowed } ?: when (name.substringAfterLast('.', "").lowercase()) {
            "pdf" -> "application/pdf"; "jpg", "jpeg" -> "image/jpeg"; "png" -> "image/png"; "webp" -> "image/webp"; else -> ""
        }
        if (mime !in allowed) throw StudioFailure("Choose a supported PDF or image.")
        val target = File.createTempFile("marking-", ".upload", context.cacheDir)
        val hash = MessageDigest.getInstance("SHA-256")
        try {
            val source = resolver.openInputStream(uri) ?: throw StudioFailure("Couldn’t open the selected document.")
            source.use { input -> target.outputStream().use { output ->
                var sum = 0
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    sum += count
                    if (sum > MAX_MARKING_FILE) throw StudioFailure("Files must be 50 MB or smaller.")
                    hash.update(buffer, 0, count)
                    output.write(buffer, 0, count)
                }
                if (sum == 0) throw StudioFailure("This file is empty.")
            } }
        } catch (error: Exception) {
            target.delete()
            throw error
        }
        return LocalFile(target, name, mime, hash.digest().joinToString("") { "%02x".format(it) })
    }

    private suspend fun uploadChunks(ticket: JsonObject, file: LocalFile, progress: (Float) -> Unit) {
        val endpoint = URI(ticket.text("endpoint"))
        if (endpoint.scheme != "https" || !endpoint.host.orEmpty().endsWith(".supabase.co") ||
            endpoint.path != "/storage/v1/upload/resumable/sign" || ticket.text("token").isEmpty()) {
            throw StudioFailure("Couldn’t prepare a secure upload.")
        }
        val signature = ticket.text("token")
        val size = file.temp.length()
        val metadata = mapOf("bucketName" to "ai-marking-private", "objectName" to ticket.text("path"),
            "contentType" to file.mime, "cacheControl" to "0").entries.joinToString(",") { (key,value) ->
            "$key ${Base64.encodeToString(value.encodeToByteArray(), Base64.NO_WRAP)}"
        }
        val prefs = context.getSharedPreferences("marking-uploads", Context.MODE_PRIVATE)
        val id = ticket.text("id")
        fun resolve(location: String): String {
            val url = endpoint.resolve(location)
            if (url.scheme != "https" || url.host != endpoint.host || !url.path.startsWith("/storage/v1/upload/resumable/")) {
                throw StudioFailure("Couldn’t prepare a secure upload.")
            }
            return url.toString()
        }
        suspend fun offset(location: String): Long? {
            val response = api.http.request(location) {
                method = HttpMethod.Head
                header("Tus-Resumable", "1.0.0"); header("x-signature", signature)
            }
            return response.headers["Upload-Offset"]?.toLongOrNull().takeIf { response.status.isSuccess() }
        }
        var location = prefs.getString(id, null)?.let(::resolve)
        var position = location?.let { offset(it) }
        if (location == null || position == null) {
            val response = api.http.request(endpoint.toString()) {
                method = HttpMethod.Post
                header("Tus-Resumable", "1.0.0"); header("x-signature", signature)
                header("Upload-Length", size); header("Upload-Metadata", metadata)
            }
            if (!response.status.isSuccess()) throw StudioFailure("Couldn’t start the upload. Try again.")
            location = resolve(response.headers["Location"] ?: throw StudioFailure("Couldn’t open the upload session."))
            prefs.edit().putString(id, location).apply()
            position = 0L
        }
        var sent = position ?: throw StudioFailure("Couldn’t recover the upload offset.")
        val target = location ?: throw StudioFailure("Couldn’t recover the upload location.")
        RandomAccessFile(file.temp,"r").use { source ->
            var retries = 0
            while (sent < size) {
                source.seek(sent)
                val bytes = ByteArray(minOf(6 * 1024 * 1024L, size - sent).toInt())
                source.readFully(bytes)
                try {
                    val response = api.http.request(target) {
                        method = HttpMethod.Patch
                        header("Tus-Resumable","1.0.0"); header("x-signature",signature)
                        header("Content-Type","application/offset+octet-stream"); header("Upload-Offset",sent)
                        setBody(bytes)
                    }
                    val next = response.headers["Upload-Offset"]?.toLongOrNull()
                    if (!response.status.isSuccess() || next == null || next <= sent || next > size) {
                        throw StudioFailure("The upload was interrupted.")
                    }
                    sent = next
                    retries = 0
                    withContext(Dispatchers.Main) { progress(sent.toFloat() / size) }
                } catch (error: CancellationException) { throw error }
                catch (_: Exception) {
                    retries++
                    if (retries > 3) throw StudioFailure("The upload was interrupted. Select the file again to resume.")
                    delay(500L * retries)
                    val remote = offset(target)
                    if (remote != null && remote in sent..size) sent = remote
                }
            }
        }
        prefs.edit().remove(id).apply()
    }
}
