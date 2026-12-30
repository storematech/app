package com.quizmaker.android.repository

import android.content.Context
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.storage.storage
import io.ktor.http.ContentType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.io.ByteArrayOutputStream
import kotlin.time.Duration.Companion.minutes
import java.time.Instant
import javax.inject.Inject

internal enum class GameKind(val label: String, val table: String, val path: String, val key: String) {
    WORD_SEARCH("Word search", "word_searches", "word-search", "word_search"),
    CROSSWORD("Crossword", "crossword_puzzles", "crossword", "crossword"),
    MATCHING("Matching", "matching_lists", "matching", "matching")
}

internal data class CourseAttachment(val type: String, val url: String)
internal data class CourseChoice(val id: String, val title: String, val kind: GameKind? = null)
internal data class LiveSession(val quiz: JsonObject, val questions: List<JsonObject>, val participants: List<JsonObject>)
internal const val LIVE_QUIZ_QUESTION_LIMIT = 100
internal data class LiveQuizSpec(
    val title: String,
    val description: String,
    val timed: Boolean,
    val secondsPerQuestion: Int,
    val showLeaderboard: Boolean,
    val showCorrectAnswer: Boolean
)

internal suspend fun readToolFile(context: Context, uri: Uri, maxBytes: Int): ByteArray = withContext(Dispatchers.IO) {
    context.contentResolver.openInputStream(uri)?.use { input ->
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var total = 0
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            total += count
            if (total > maxBytes) throw StudioFailure("Choose a file no larger than ${maxBytes / (1024 * 1024)} MB.")
            output.write(buffer, 0, count)
        }
        output.toByteArray().takeIf { it.isNotEmpty() }
    } ?: throw StudioFailure("Could not read this file.")
}

internal fun invitationStatus(item: JsonObject, now: Instant = Instant.now()): String = when {
    item.text("accepted_at").isNotBlank() -> "Accepted"
    item.text("revoked_at").isNotBlank() -> "Revoked"
    runCatching { Instant.parse(item.text("expires_at")) <= now }.getOrDefault(true) -> "Expired"
    else -> "Pending"
}

internal class TeachingToolsRepository @Inject constructor(
    private val db: SupabaseClient,
    private val api: StudioApi,
    @param:ApplicationContext private val context: Context
) {
    suspend fun invitations(): List<JsonObject> = try {
        // The invitation table grants column-level access. SELECT * includes restricted accepted_by.
        db.from("teacher_invitations").select(
            Columns.raw("id,invitee_email,created_at,expires_at,accepted_at,revoked_at")
        ) {
            filter { eq("created_by", api.owner()) }
            order("created_at", Order.DESCENDING)
        }.decodeList<JsonObject>()
    } catch (_: RestException) {
        throw StudioFailure("Couldn’t load teacher invitations. Tap Refresh to try again.")
    }

    suspend fun invite(email: String): JsonObject {
        val address = email.trim()
        if (address.length > 254 || !android.util.Patterns.EMAIL_ADDRESS.matcher(address).matches()) {
            throw StudioFailure("Enter a valid teacher email address.")
        }
        return try { db.postgrest.rpc("create_teacher_invitation", fields("p_email" to address)).decodeAs<JsonObject>() }
        catch (error: RestException) { throw StudioFailure(error.error.ifBlank { "Could not create this invitation." }) }
    }

    suspend fun revoke(invitation: String) {
        if (!db.postgrest.rpc("revoke_teacher_invitation", fields("p_invitation_id" to invitation)).decodeAs<Boolean>()) {
            throw StudioFailure("This invitation is no longer pending. Refresh the list.")
        }
    }

    suspend fun deleteCourse(id: String) = deleteOwned("course_builder_courses", id)

    suspend fun courses(): List<JsonObject> = ownerRows("course_builder_courses")
    suspend fun course(id: String): JsonObject = ownerRow("course_builder_courses", id)

    suspend fun saveCourse(course: JsonObject?, title: String, description: String, certificates: Boolean): JsonObject {
        val payload = fields("title" to title.trim()).with("description", description.trim().takeIf(String::isNotEmpty).jsonValue())
            .with("certification", certificates)
        return saveOwned("course_builder_courses", course, payload)
    }

    suspend fun publishCourse(course: JsonObject, publish: Boolean): JsonObject {
        if (publish) {
            val content = blocks(course.text("id"))
            if (content.isEmpty() || content.any {
                when (it.text("block_type")) {
                    "quiz" -> it.text("quiz_id").isBlank()
                    "game" -> it.text("game_id").isBlank() || it.text("game_type").isBlank()
                    else -> it.text("slide_image_url").isBlank()
                }
            }) throw StudioFailure("Attach media, a quiz, or a game to every course item before publishing.")
        }
        return saveOwned("course_builder_courses", course, obj().with("is_published", publish))
    }

    suspend fun blocks(courseId: String): List<JsonObject> = db.from("course_blocks").select {
        filter { eq("course_id", courseId) }
        order("position", Order.ASCENDING)
        order("id", Order.ASCENDING)
    }.decodeList()

    suspend fun testQuizzes(): List<JsonObject> {
        val rows = mutableListOf<JsonObject>()
        do {
            val page = db.from("quizzes").select(Columns.raw("id,title,share_id,is_closed")) {
                filter { eq("created_by", api.owner()) }
                order("id", Order.ASCENDING)
                range(rows.size.toLong(), rows.size.toLong() + 499)
            }.decodeList<JsonObject>()
            rows.addAll(page)
        } while (page.size == 500)
        return rows.filter { it.text("share_id").isNotBlank() && !it.flag("is_closed") }.sortedBy { it.text("title").lowercase() }
    }

    suspend fun testPublisher() = db.from("profiles").select(Columns.raw("name,business_name,gst_number,letterhead_phone")) {
        filter { eq("id", api.owner()) }
    }.decodeSingleOrNull<JsonObject>()

    fun testDraftOwner() = api.owner()

    suspend fun testSetupStatus() = db.postgrest.rpc("paid_test_setup_status").decodeAs<String>()

    suspend fun requestTestSetup() = db.postgrest.rpc("request_paid_test_setup").decodeAs<String>()

    suspend fun publishedTests() = ownerRows("paid_test_series", "created_at")

    suspend fun paymentQr(uri: Uri): String {
        val mime = context.contentResolver.getType(uri).orEmpty()
        if (mime !in listOf("image/png", "image/jpeg", "image/webp")) throw StudioFailure("Choose a PNG, JPEG or WebP QR code.")
        val bucket = db.storage.from("images")
        val path = "payment-qr/${api.owner()}/${studioId()}.${mime.substringAfter('/')}"
        bucket.upload(path, readToolFile(context, uri, 3 * 1024 * 1024)) { contentType = ContentType.parse(mime) }
        return bucket.publicUrl(path)
    }

    suspend fun setTestPayment(id: String, payment: JsonObject) {
        db.postgrest.rpc("set_test_payment", fields("p_id" to id).with("p_payment", payment))
    }

    suspend fun paymentReviews() = db.from("pending_test_reviews").select {
        order("submitted_at", Order.ASCENDING)
    }.decodeList<JsonObject>()

    suspend fun reviewPayment(id: String, decision: String) {
        db.postgrest.rpc("review_test_claim", fields("p_id" to id, "p_decision" to decision))
    }

    suspend fun paymentProof(path: String) = db.storage.from("test-payment-proofs").createSignedUrl(path, 5.minutes)

    suspend fun publishTest(payload: JsonObject): String = try {
        db.postgrest.rpc("publish_paid_test_v4", payload).decodeAs<String>()
    } catch (error: RestException) {
        throw StudioFailure(error.error.ifBlank { "Couldn’t publish the series. Try again." })
    }

    suspend fun choices(): List<CourseChoice> {
        val items = ownerRows("quizzes").map { CourseChoice(it.text("id"), it.text("title")) }
        return items + GameKind.entries.flatMap { kind ->
            games(kind).map { CourseChoice(it.text("id"), it.text("title"), kind) }
        }
    }

    suspend fun saveBlock(courseId: String, original: JsonObject?, payload: JsonObject): JsonObject {
        return if (original == null) {
            val position = (blocks(courseId).maxOfOrNull { it.number("position").toInt() } ?: -1) + 1
            db.from("course_blocks").insert(payload.with("course_id", courseId).with("position", position)) { select() }.decodeSingle()
        } else db.from("course_blocks").update(payload) {
            filter { eq("id", original.text("id")); eq("course_id", courseId) }
            select()
        }.decodeSingle()
    }

    suspend fun deleteBlock(courseId: String, id: String) {
        db.from("course_blocks").delete {
            filter { eq("id", id); eq("course_id", courseId) }
            select(Columns.raw("id"))
        }.decodeSingle<JsonObject>()
    }

    suspend fun uploadCourseAttachment(courseId: String, uri: Uri): CourseAttachment {
        val mime = context.contentResolver.getType(uri).orEmpty()
        val type = when {
            mime == "application/vnd.ms-powerpoint" || mime == "application/vnd.openxmlformats-officedocument.presentationml.presentation" -> "pptx"
            mime.startsWith("image/") -> "image"
            mime.startsWith("video/") -> "video"
            mime.startsWith("audio/") -> "audio"
            else -> throw StudioFailure("Choose an image, video, audio file, or PowerPoint.")
        }
        val defaultExtension = when (type) { "pptx" -> "pptx"; "image" -> "jpg"; "video" -> "mp4"; else -> "mp3" }
        val extension = android.webkit.MimeTypeMap.getSingleton().getExtensionFromMimeType(mime)?.takeIf {
            it.matches(Regex("[a-zA-Z0-9]{2,8}"))
        } ?: defaultExtension
        val bucket = db.storage.from(if (type == "image") "images" else "course-media")
        val folder = if (type == "image") "course-slides" else "course-$type"
        val path = "$folder/$courseId/${studioId()}.$extension"
        bucket.upload(path, readToolFile(context, uri, 25 * 1024 * 1024)) {
            contentType = ContentType.parse(mime)
        }
        return CourseAttachment(type, bucket.publicUrl(path))
    }

    suspend fun games(kind: GameKind): List<JsonObject> = ownerRows(kind.table)
    suspend fun saveGame(kind: GameKind, game: JsonObject?, payload: JsonObject): JsonObject = saveOwned(kind.table, game, payload)
    suspend fun deleteGame(kind: GameKind, gameId: String) = deleteOwned(kind.table, gameId)

    suspend fun renameLiveQuiz(quiz: JsonObject, title: String) =
        saveOwned("live_quizzes", quiz, fields("title" to title.trim()))

    suspend fun deleteLiveQuiz(quiz: JsonObject) {
        db.from("live_quizzes").delete {
            filter {
                eq("id", quiz.text("id"))
                eq("created_by", api.owner())
                eq("status", quiz.text("status"))
            }
            select(Columns.raw("id"))
        }.decodeSingle<JsonObject>()
    }

    suspend fun liveQuizzes(): List<JsonObject> = ownerRows("live_quizzes")

    suspend fun createLiveQuiz(spec: LiveQuizSpec, questionIds: List<String>): String {
        val orderedIds = questionIds.distinct()
        if (spec.title.isBlank() || orderedIds.size !in 1..LIVE_QUIZ_QUESTION_LIMIT) {
            throw StudioFailure("Enter a title and select 1 to $LIVE_QUIZ_QUESTION_LIMIT questions.")
        }
        val quiz = saveOwned("live_quizzes", null, fields(
            "title" to spec.title.trim(), "description" to spec.description.trim(),
            "question_release_mode" to if (spec.timed) "timed" else "host", "status" to "draft"
        ).with("time_per_question", spec.secondsPerQuestion.coerceIn(5, 120))
            .with("show_leaderboard", spec.showLeaderboard).with("show_correct_answer", spec.showCorrectAnswer))
        val id = quiz.text("id")
        try {
            db.from("live_quiz_questions").insert(orderedIds.mapIndexed { index, questionId ->
                fields("live_quiz_id" to id, "question_id" to questionId).with("question_order", index)
            })
        } catch (error: Exception) {
            val removed = withContext(NonCancellable) { runCatching { deleteOwned("live_quizzes", id) }.isSuccess }
            if (error is CancellationException) throw error
            throw StudioFailure(if (removed) "Could not attach the questions. Try again."
                else "The questions could not be attached. Check Live Quizzes for the incomplete draft.")
        }
        return id
    }

    suspend fun liveSession(id: String): LiveSession {
        val quiz = ownerRow("live_quizzes", id)
        val links = db.from("live_quiz_questions").select(Columns.raw("question_order,questions(id,text)")) {
            filter { eq("live_quiz_id", id) }
            order("question_order", Order.ASCENDING)
        }.decodeList<JsonObject>()
        return LiveSession(quiz, links.map { it.child("questions") }, liveParticipants(id))
    }

    suspend fun liveParticipants(id: String): List<JsonObject> = db.from("live_quiz_participants")
        .select(Columns.raw("id,participant_name,score")) {
            filter { eq("live_quiz_id", id) }
            order("score", Order.DESCENDING)
            order("joined_at", Order.ASCENDING)
        }.decodeList()

    suspend fun advanceLiveQuiz(session: LiveSession, action: String): JsonObject {
        val quiz = session.quiz
        val status = quiz.text("status")
        val index = quiz.text("current_question_index").toIntOrNull() ?: -1
        val change = when {
            action == "lobby" && status == "draft" && session.questions.isNotEmpty() ->
                fields("status" to "waiting").with("current_question_index", -1)
            action == "start" && status == "waiting" && session.questions.isNotEmpty() ->
                fields("status" to "active", "started_at" to Instant.now().toString()).with("current_question_index", 0)
            action == "next" && status == "active" && index < session.questions.lastIndex ->
                obj().with("current_question_index", index + 1)
            action == "end" && (status == "active" || status == "waiting") ->
                fields("status" to "completed", "ended_at" to Instant.now().toString())
            else -> throw StudioFailure("This action is unavailable for the current quiz.")
        }
        return db.from("live_quizzes").update(change) {
            filter {
                eq("id", quiz.text("id"))
                eq("created_by", api.owner())
                eq("status", status)
                if (action == "next") {
                    if (quiz.text("current_question_index").isBlank()) exact("current_question_index", null)
                    else eq("current_question_index", index)
                }
            }
            select()
        }.decodeSingleOrNull<JsonObject>() ?: throw StudioFailure("The session changed on another device. Refresh it and try again.")
    }

    private suspend fun ownerRows(table: String, sort: String = "updated_at"): List<JsonObject> = db.from(table).select {
        filter { eq("created_by", api.owner()) }
        order(sort, Order.DESCENDING)
    }.decodeList()

    private suspend fun ownerRow(table: String, id: String): JsonObject = db.from(table).select {
        filter { eq("id", id); eq("created_by", api.owner()) }
    }.decodeSingle()

    private suspend fun saveOwned(table: String, record: JsonObject?, payload: JsonObject): JsonObject {
        val owner = api.owner()
        return if (record == null) db.from(table).insert(payload.with("created_by", owner)) { select() }.decodeSingle()
        else db.from(table).update(payload.with("updated_at", Instant.now().toString())) {
            filter {
                eq("id", record.text("id"))
                eq("created_by", owner)
                record.text("updated_at").takeIf(String::isNotBlank)?.let { eq("updated_at", it) }
            }
            select()
        }.decodeSingleOrNull<JsonObject>() ?: throw StudioFailure("This item changed on another device. Refresh it and try again.")
    }

    private suspend fun deleteOwned(table: String, id: String) {
        db.from(table).delete {
            filter { eq("id", id); eq("created_by", api.owner()) }
            select(Columns.raw("id"))
        }.decodeSingle<JsonObject>()
    }
}
