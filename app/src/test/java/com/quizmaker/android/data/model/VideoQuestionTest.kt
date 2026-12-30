package com.quizmaker.android.data.model

import org.junit.Assert.*
import org.junit.Test

class VideoQuestionTest {
    private val id = "RWsXexhQO0U"
    private val url = "https://www.youtube.com/watch?v=$id"

    @Test fun supportsYouTubeShareFormats() {
        listOf(url, "https://youtu.be/$id?si=123", "https://m.youtube.com/watch?list=x&v=$id",
            "https://youtube.com/shorts/$id", "https://www.youtube.com/embed/$id",
            "https://youtube.com/live/$id").forEach { assertEquals(id, youtubeVideoId(it)) }
    }

    @Test fun ignoresOtherDomainsAndMalformedIds() {
        listOf("https://example.org/watch?v=$id", "https://youtu.be.evil.test/$id",
            "https://foo@youtube.com/watch?v=$id", "https://youtu.be/short", "javascript:alert(1)",
            "$url+", "", "https://youtu.be/$id/more").forEach { assertNull(youtubeVideoId(it)) }
        assertNull(readVideoQuestion("Video: $url\n\nQuestion:\n"))
    }

    @Test fun editingKeepsVideoAndAnswerType() {
        val prompt = "क्या हुआ?\n\nQuestion:\nDescribe the clip."
        val text = videoQuestionText("https://youtu.be/$id?si=test", prompt)
        assertEquals("Video: $url\n\nQuestion:\n$prompt", text)
        assertEquals("Video · $prompt", questionSummary(text))
        for (type in QuestionType.entries) {
            val question = Question("id", text, type, emptyList(), "Answer", null, null, emptyList(),
                2.0, 0.25, null, false, null)
            val draft = question.toDraft()
            assertEquals(url, draft.videoUrl)
            assertEquals(prompt, draft.text)
            assertEquals(type, draft.type)
            assertEquals("Answer", draft.freeTextAnswer)
            assertFalse(draft.flashcard)
            assertNull(draft.passage)
        }
    }
}
