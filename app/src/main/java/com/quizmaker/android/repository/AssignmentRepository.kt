package com.quizmaker.android.repository

import com.quizmaker.android.core.network.AppResult
import com.quizmaker.android.data.model.QuestionType
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import io.ktor.http.HttpMethod
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import javax.inject.Inject

internal val assignmentTasks = setOf("short", "long", "rich", "number", "file", "audio", "videoLink", "url", "code", "checklist")
internal val assignmentSources = setOf("quiz", "question", "flashcards")
internal val assignmentLinks = setOf("image", "pdf", "word", "powerpoint", "excel", "resource", "link", "video")

internal fun assignmentBlock(type: String): JsonObject = fields(
    "id" to studioId(), "type" to type, "title" to "", "body" to "", "url" to "", "ref" to "",
    "formats" to "", "rubric" to "", "modelAnswer" to ""
).with("required", true).with("marks", if (type in assignmentTasks) 5 else 0)
    .with("minWords", 0).with("maxWords", 1000).with("maxFiles", 1).with("maxMb", 3).with("penalty", 0)

internal fun assignmentSection(title: String, blocks: List<JsonObject> = emptyList()) =
    fields("id" to studioId(), "title" to title).with("optional", false).with("blocks", JsonArray(blocks))

internal fun newAssignmentFrom(source: JsonObject): JsonObject = source.with("sections",
    JsonArray(source.items("sections").map { section ->
        assignmentSection(section.text("title"), section.items("blocks").map { it.with("id", studioId()) })
            .with("optional", section.flag("optional"))
    }))

internal class AssignmentRepository @Inject constructor(private val db: SupabaseClient, private val api: StudioApi, private val questions: QuestionRepository) {
    suspend fun list(): List<JsonObject> = db.from("studio_assignments").select {
        order("updated_at", Order.DESCENDING)
    }.decodeList()

    suspend fun save(record: JsonObject?, document: JsonObject, action: String): JsonObject {
        if (document.text("title").isBlank()) throw StudioFailure("Enter an assignment title.")
        val existing = record?.takeUnless { action == "template" && it.text("status") != "template" }
        val data = obj("document" to document).let {
            if (existing == null) it else it.with("expected", existing.text("updated_at"))
        }
        return teacher(action, existing?.text("id"), data)
    }

    suspend fun deleteDraft(id: String, revision: String) {
        val removed = db.from("studio_assignments").delete {
            filter { eq("id", id); eq("created_by", api.owner()); eq("updated_at", revision) }
            select(io.github.jan.supabase.postgrest.query.Columns.raw("id"))
        }.decodeSingleOrNull<JsonObject>()
        if (removed == null) throw StudioFailure("The assignment changed or was published. Refresh the list.")
    }

    suspend fun teacher(action: String, id: String?, payload: JsonObject): JsonObject =
        db.postgrest.rpc("studio_assignment_teacher", obj(
            "action" to action.jsonValue(), "assignment" to id.jsonValue(), "payload" to payload
        )).decodeAs()

    suspend fun review(id: String, action: String, payload: JsonObject = obj()) =
        db.postgrest.rpc("studio_assignment_review", obj(
            "assignment" to id.jsonValue(), "action" to action.jsonValue(), "payload" to payload
        )).decodeAs<kotlinx.serialization.json.JsonElement>()

    suspend fun submissions(id: String): List<JsonObject> = buildList {
        var offset = 0
        do {
            val page = jsonObjects(review(id, "list", obj().with("offset", offset)))
            addAll(page)
            offset += page.size
        } while (page.size == 500)
    }

    suspend fun choices(type: String): List<Pair<String, String>> = when (type) {
        "quiz" -> db.from("quizzes").select(io.github.jan.supabase.postgrest.query.Columns.raw("id,title")) {
            filter { eq("created_by", api.owner()); eq("is_offline_exam", false) }
        }.decodeList<JsonObject>().map { it.text("id") to it.text("title") }
        "flashcards" -> db.from("flashcard_decks").select(io.github.jan.supabase.postgrest.query.Columns.raw("id,title")) {
            filter { eq("created_by", api.owner()) }
        }.decodeList<JsonObject>().map { it.text("id") to it.text("title") }
        "group" -> db.from("groups").select(io.github.jan.supabase.postgrest.query.Columns.raw("id,name")) {
            filter { eq("created_by", api.owner()) }
        }.decodeList<JsonObject>().map { it.text("id") to it.text("name") }
        "class" -> db.from("courses").select(io.github.jan.supabase.postgrest.query.Columns.raw("id,title")) {
            filter { eq("created_by", api.owner()) }
        }.decodeList<JsonObject>().map { it.text("id") to it.text("title") }
        "question" -> db.from("questions").select(io.github.jan.supabase.postgrest.query.Columns.raw("id,text")) {
            filter { eq("created_by", api.owner()) }
        }.decodeList<JsonObject>().map { it.text("id") to it.text("text") }
        else -> emptyList()
    }

    suspend fun generate(prompt: String, blank: JsonObject): JsonObject {
        val response = api.call("/api/assignment-studio/generate", fields("kind" to "assignment", "prompt" to prompt)) as JsonObject
        val source = response.child("assignment").ifEmpty { response }
        val draft = JsonObject(source)
        val sections = draft.items("sections").map { section ->
            val content = buildList {
                if (section.text("reading").isNotBlank()) add(assignmentBlock("text").with("title", "Read").with("body", section.text("reading")))
                if (section.text("task").isNotBlank()) add(assignmentBlock("long").with("title", section.text("task"))
                    .with("body", section.text("instructions")).with("rubric", section.text("rubric")))
                val question = section.child("question")
                if (question.isNotEmpty()) {
                    val options = (question["options"] as? JsonArray).orEmpty().mapIndexed { i, text ->
                        obj("id" to studioId().jsonValue(), "text" to text).with("correct", i == question.number("correct").toInt())
                    }
                    val choices = options.map { it.text("text") to it.flag("correct") }
                    val saved = questions.createQuestion(api.owner(), question.text("text"), QuestionType.SINGLE_CHOICE,
                        points = 1.0, difficulty = null, explanation = question.text("explanation"), tags = emptyList(),
                        options = choices, freeTextAnswer = null, imageUrl = null, isUngraded = false)
                    if (saved is AppResult.Success) add(assignmentBlock("question").with("title", question.text("text"))
                        .with("ref", saved.data.id).with("marks", 1))

                }
            }
            assignmentSection(section.text("title"), content)
        }
        if (sections.isEmpty()) throw StudioFailure("The AI returned an empty draft.")
        return blank.with("title", draft.text("title")).with("description", draft.text("description"))
            .with("instructions", draft.text("instructions")).with("objectives", draft.text("objectives")).with("sections", JsonArray(sections))
    }

    suspend fun feedback(prompt: String) =
        (api.call("/api/assignment-studio/generate", fields("kind" to "feedback", "prompt" to prompt)) as JsonObject).text("feedback")

    suspend fun attachment(path: String): ByteArray {
        val ticket = api.call("/api/assignment-studio/files", fields("path" to path), HttpMethod.Patch) as JsonObject
        return api.download(ticket.text("url"), 4 * 1024 * 1024)
    }
}
