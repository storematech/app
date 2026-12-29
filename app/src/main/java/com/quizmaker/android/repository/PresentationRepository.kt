package com.quizmaker.android.repository

import android.net.Uri
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.storage.storage
import io.ktor.http.ContentType
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import java.security.MessageDigest
import javax.inject.Inject

internal fun newPresentationSlide(layout: String = "bullets") =
    fields("id" to studioId(), "title" to "", "body" to "", "secondary" to "", "layout" to layout)

internal const val MAX_ILLUSTRATION_DESCRIPTION = 220

internal fun illustrationRequest(slide: JsonObject, description: String): JsonObject {
    val subject = description.trim().take(MAX_ILLUSTRATION_DESCRIPTION)
    if (subject.isNotEmpty()) return fields("subject" to subject)
    val context = fields("title" to slide.text("title"), "body" to slide.text("body"), "secondary" to slide.text("secondary"))
    if (context.keys.all { context.text(it).isBlank() }) {
        throw StudioFailure("Add slide text or describe the image you want.")
    }
    return obj("context" to context)
}

internal data class GeneratedPresentation(val deck: JsonObject, val notices: List<String>)

internal class PresentationRepository @Inject constructor(
    private val db: SupabaseClient,
    private val api: StudioApi,
    private val images: AssessmentImageRepository
) {
    private val columns = Columns.raw("id,title,theme,slides,updated_at")
    private val bucket get() = db.storage.from("presentation-images")

    suspend fun list(): List<JsonObject> {
        val owner = api.owner()
        val summary = Columns.raw("id,title,theme,updated_at")
        val saved = db.from("presentations").select(summary) {
            filter { eq("created_by", owner) }
            order("updated_at", Order.DESCENDING)
        }.decodeList<JsonObject>()
        val drafts = try {
            db.from("presentation_drafts").select(summary) {
                filter { eq("created_by", owner) }
                order("updated_at", Order.DESCENDING)
            }.decodeList<JsonObject>()
        } catch (error: RestException) {
            if (error.statusCode != 404) throw error
            emptyList()
        }
        return (saved + drafts.map { it.with("is_draft", true) })
            .associateBy { it.text("id") }.values.sortedByDescending { it.text("updated_at") }
    }

    suspend fun load(id: String): JsonObject {
        val owner = api.owner()
        val draft = try {
            db.from("presentation_drafts").select(Columns.raw("id,title,theme,slides,saved_at,updated_at")) {
                filter { eq("id", id); eq("created_by", owner) }
            }.decodeSingleOrNull<JsonObject>()
        } catch (error: RestException) {
            if (error.statusCode != 404) throw error
            null
        }
        if (draft != null) return draft.with("draft_updated_at", draft.text("updated_at"))
            .with("updated_at", draft["saved_at"] ?: JsonNull).with("saved_at", null)
        return db.from("presentations").select(columns) {
            filter { eq("id", id); eq("created_by", owner) }
        }.decodeSingle()
    }

    suspend fun generate(prompt: String, count: Int, theme: String, includeImages: Boolean, design: JsonObject): GeneratedPresentation {
        val data = api.call("/api/ppt-maker/generate", fields("prompt" to prompt.trim())
            .with("count", count).with("includeImages", includeImages).with("design", design), timeoutMillis = 155_000) as JsonObject
        val slides = data.items("slides").map { it.with("id", studioId()) }.toMutableList()
        if (slides.isEmpty()) throw StudioFailure("The AI returned an empty presentation.")
        val notices = mutableListOf<String>()
        if (slides.any { it.child("design").flag("fromStoryboard") }) {
            notices += "Some slides use the storyboard draft. Review those slides before presenting."
        }
        if (data.flag("sourceReviewIncomplete")) notices += "Review the supplied sources before presenting."
        if (includeImages) {
            val targets = slides.indices.filter {
                slides[it].text("layout").startsWith("image-") && slides[it].child("design").text("illustration").isNotBlank()
            }
            var failed = false
            for (index in targets.take(minOf(3, count / 3))) {
                val slide = slides[index]
                try { slides[index] = generateImage(slide, slide.child("design").text("illustration")) }
                catch (error: CancellationException) { throw error }
                catch (_: Exception) { failed = true; slides[index] = slide.with("layout", "bullets") }
            }
            if (failed) notices += "Some illustrations could not be generated. You can retry from the slide editor."
        }
        return GeneratedPresentation(data.with("id", studioId()).with("theme", theme).with("slides", JsonArray(slides)), notices)
    }

    suspend fun save(deck: JsonObject, finalize: Boolean = true): JsonObject {
        val title = deck.text("title").trim().ifBlank { if (finalize) "" else "Untitled presentation" }
        if (title.isEmpty()) throw StudioFailure("Enter a presentation name.")
        val payload = deck.with("title", title)
        try {
            return db.postgrest.rpc("write_presentation_draft", obj("p_deck" to payload).with("p_finalize", finalize)).decodeAs<JsonObject>()
        } catch (error: RestException) {
            if (error.error.contains("changed on another device")) {
                throw StudioFailure(error.error)
            }
            if (!finalize || error.statusCode != 404) {
                throw StudioFailure(if (finalize) "Could not save the presentation. Try again." else "Could not save the draft. Try again.")
            }
            return saveWithoutDrafts(payload)
        }
    }

    private suspend fun saveWithoutDrafts(deck: JsonObject): JsonObject {
        val title = deck.text("title").trim()
        val id = deck.text("id")
        val changes = obj("title" to title.jsonValue(), "theme" to deck.text("theme").jsonValue(), "slides" to JsonArray(deck.items("slides")))
        val result = if (deck.text("updated_at").isBlank()) db.from("presentations").insert(changes.with("id", id)) { select(columns) }
        else db.from("presentations").update(changes) {
            filter { eq("id", id); eq("updated_at", deck.text("updated_at")); eq("created_by", api.owner()) }
            select(columns)
        }
        return result.decodeSingleOrNull() ?: throw StudioFailure("The saved presentation changed on another device. Export your edits before reopening it.")
    }

    suspend fun discardDraft(id: String, revision: String) {
        val removed = db.from("presentation_drafts").delete {
            filter { eq("id", id); eq("created_by", api.owner()); eq("updated_at", revision) }
            select(Columns.raw("id"))
        }.decodeSingleOrNull<JsonObject>()
        if (removed == null) throw StudioFailure("The draft changed on another device. Refresh the list.")
    }

    suspend fun delete(id: String, revision: String) {
        val removed = db.from("presentations").delete {
            filter { eq("id", id); eq("created_by", api.owner()); eq("updated_at", revision) }
            select(Columns.raw("id"))
        }.decodeSingleOrNull<JsonObject>()
        if (removed == null) throw StudioFailure("The saved presentation changed on another device. Refresh the list.")
    }

    suspend fun generateImage(slide: JsonObject, description: String): JsonObject {
        val payload = illustrationRequest(slide, description)
        val generated = api.request("/api/ppt-maker/generate-image", payload.toString().encodeToByteArray(),
            "application/json", timeoutMillis = 80_000)
        return slide.with("imagePath", upload(images.prepareJpeg(generated)))
            .with("imageAlt", description.trim().ifBlank { slide.text("title") }.ifBlank { "Slide illustration" }.take(120))
    }

    suspend fun pickImage(uri: Uri): String = upload(images.prepareJpeg(uri))

    suspend fun image(path: String): ByteArray = bucket.downloadAuthenticated(path)

    private suspend fun upload(bytes: ByteArray): String {
        val hash = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
        val path = "${api.owner()}/$hash.jpg"
        try { bucket.upload(path, bytes) { contentType = ContentType.Image.JPEG } }
        catch (error: RestException) {
            if (error.statusCode != 409 && !error.error.contains("Duplicate", true) && !error.error.contains("already exists", true)) throw error
        }
        return path
    }
}
