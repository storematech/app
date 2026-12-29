package com.quizmaker.android.repository

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerialName
import kotlinx.serialization.json.JsonObject
import javax.inject.Inject

internal const val MAX_FLASHCARDS = 100
internal const val MAX_FLASHCARD_TEXT = 1000
internal const val MAX_FLASHCARD_TITLE = 120
internal const val MAX_FLASHCARD_DESCRIPTION = 1000
internal const val MAX_FLASHCARD_TOPIC = 300

internal fun String.limitFlashcardLength(max: Int): String =
    if (codePointCount(0, length) <= max) this else substring(0, offsetByCodePoints(0, max))

private fun String.fitsFlashcardLimit(max: Int): Boolean = codePointCount(0, length) <= max

@Serializable
internal data class Flashcard(val front: String = "", val back: String = "") {
    val isComplete: Boolean
        get() = front.isNotBlank() && back.isNotBlank() &&
            front.trim().fitsFlashcardLimit(MAX_FLASHCARD_TEXT) && back.trim().fitsFlashcardLimit(MAX_FLASHCARD_TEXT)
}

@Serializable
internal data class FlashcardDeck(
    val id: String = "",
    val title: String = "",
    val description: String = "",
    val cards: List<Flashcard> = emptyList(),
    @SerialName("card_count") val count: Int = 0,
    @SerialName("share_id") val shareId: String = "",
    @SerialName("is_published") val published: Boolean = false,
    @SerialName("updated_at") val revision: String = ""
) {
    val validationMessage: String?
        get() = when {
            title.isBlank() -> "Enter a deck title."
            !title.trim().fitsFlashcardLimit(MAX_FLASHCARD_TITLE) -> "Use up to $MAX_FLASHCARD_TITLE characters in the title."
            !description.trim().fitsFlashcardLimit(MAX_FLASHCARD_DESCRIPTION) -> "Use up to $MAX_FLASHCARD_DESCRIPTION characters in the description."
            cards.size !in 1..MAX_FLASHCARDS -> "Add between 1 and $MAX_FLASHCARDS cards."
            cards.any { !it.isComplete } -> "Fill in both sides of every card, using up to $MAX_FLASHCARD_TEXT characters per side."
            else -> null
        }

    val isComplete: Boolean
        get() = validationMessage == null
}

internal class FlashcardRepository @Inject constructor(private val db: SupabaseClient, private val api: StudioApi) {
    private val columns = Columns.raw("id,title,description,cards,card_count,share_id,is_published,updated_at")
    suspend fun list(): List<FlashcardDeck> = db.from("flashcard_decks")
        .select(Columns.raw("id,title,description,card_count,share_id,is_published,updated_at")) {
            filter { eq("created_by", api.owner()) }
            order("updated_at", Order.DESCENDING)
        }.decodeList()

    suspend fun load(id: String): FlashcardDeck? = db.from("flashcard_decks").select(columns) {
        filter { eq("id", id); eq("created_by", api.owner()) }
    }.decodeSingleOrNull()

    suspend fun study(shareId: String): FlashcardDeck? =
        db.postgrest.rpc("get_shared_flashcard_deck", fields("_share_id" to shareId)).decodeSingleOrNull()

    suspend fun generate(topic: String, count: Int): FlashcardDeck {
        val payload = fields("topic" to topic.trim()).with("count", count)
        val response = api.call("/api/flashcards/generate", payload, timeoutMillis = 155_000)
        val deck = studioJson.decodeFromJsonElement(FlashcardDeck.serializer(), response)
        if (deck.cards.size !in 1..count || !deck.isComplete) {
            throw StudioFailure("AI couldn’t draft these flashcards. Try a more specific topic.")
        }
        return deck
    }

    suspend fun save(deck: FlashcardDeck): FlashcardDeck {
        deck.validationMessage?.let { throw StudioFailure(it) }
        val cards = deck.cards.map { Flashcard(it.front.trim(), it.back.trim()) }
        val payload = fields("title" to deck.title.trim(), "description" to deck.description.trim())
            .with("is_published", deck.published).with("cards", studioJson.encodeToJsonElement(kotlinx.serialization.builtins.ListSerializer(Flashcard.serializer()), cards))
        val result = if (deck.id.isBlank()) db.from("flashcard_decks").insert(payload.with("created_by", api.owner())) {
            select(columns)
        } else db.from("flashcard_decks").update(payload) {
            filter { eq("id", deck.id); eq("created_by", api.owner()); eq("updated_at", deck.revision) }
            select(columns)
        }
        return result.decodeSingleOrNull() ?: throw StudioFailure("This deck changed on another device. Reopen it before saving.")
    }

    suspend fun delete(deck: FlashcardDeck) {
        val removed = db.from("flashcard_decks").delete {
            filter { eq("id", deck.id); eq("created_by", api.owner()); eq("updated_at", deck.revision) }
            select(Columns.raw("id"))
        }.decodeSingleOrNull<JsonObject>()
        if (removed == null) throw StudioFailure("This deck changed on another device. Refresh the list.")
    }
}
