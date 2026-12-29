package com.quizmaker.android.ui.studio

import com.quizmaker.android.data.model.NEPAL_EXAM_SUGGESTIONS
import com.quizmaker.android.data.model.fullTestCountries
import com.quizmaker.android.data.remote.dto.FullTestDiscoverRequest
import com.quizmaker.android.data.remote.dto.FullTestGenerateConfigDto
import com.quizmaker.android.data.remote.dto.FullTestGenerateRequest
import com.quizmaker.android.data.remote.dto.FullTestResearchRequest
import com.quizmaker.android.repository.Flashcard
import com.quizmaker.android.repository.FlashcardDeck
import com.quizmaker.android.repository.MAX_FLASHCARD_DESCRIPTION
import com.quizmaker.android.repository.MAX_FLASHCARD_TITLE
import com.quizmaker.android.repository.child
import com.quizmaker.android.repository.limitFlashcardLength
import com.quizmaker.android.repository.fields
import com.quizmaker.android.repository.items
import com.quizmaker.android.repository.illustrationRequest
import com.quizmaker.android.repository.newAssignmentFrom
import com.quizmaker.android.repository.newPresentationSlide
import com.quizmaker.android.repository.studioJson
import com.quizmaker.android.repository.text
import com.quizmaker.android.repository.with
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory

class StudioContractTest {
    private fun asset(name: String) = listOf(File("src/main/assets",name),File("app/src/main/assets",name))
        .first(File::isFile)

    @Test
    fun exportsSeparateEditableSlidesUsingWebsiteLayout() = runBlocking {
        val definitions = studioJson.parseToJsonElement(asset("presentation-designs.json").readText()) as JsonObject
        assertEquals(40,definitions.items("themes").size)
        val theme = definitions.items("themes").first { it.text("id") == "notebook" }
        val cover = newPresentationSlide("hero").with("title","Science <Lab>").with("body","Plants & light")
            .with("design", fields("notes" to "Ask a question.\nReview the process.", "job" to "Learning goals"))
        val image = newPresentationSlide("image-left").with("title","Observation").with("imagePath","sample.jpg")
        val deck = fields("title" to "Science").with("slides",JsonArray(listOf(cover,image)))
        val output = ByteArrayOutputStream()
        writePowerPoint(asset("presentation-base.pptx").inputStream(),output,deck,theme,definitions) { byteArrayOf(1,2,3) }

        val parts = mutableMapOf<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(output.toByteArray())).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                parts[entry.name] = zip.readBytes()
            }
        }
        val parser = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }.newDocumentBuilder()
        parts.filterKeys { it.endsWith(".xml") || it.endsWith(".rels") }.values.forEach { parser.parse(ByteArrayInputStream(it)) }
        val first = parts.getValue("ppt/slides/slide1.xml").decodeToString()
        val second = parts.getValue("ppt/slides/slide2.xml").decodeToString()
        assertTrue(first.contains("<a:t xml:space=\"preserve\">Science &lt;Lab&gt;</a:t>"))
        assertTrue(first.contains("Plants &amp; light"))
        assertTrue(first.contains("Learning goals"))
        assertTrue(parts.getValue("ppt/notesSlides/notesSlide1.xml").decodeToString().contains("Review the process."))
        assertTrue(parts.getValue("ppt/slides/_rels/slide1.xml.rels").decodeToString().contains("notesSlide1.xml"))
        assertTrue(second.contains("<p:pic>"))
        assertTrue(parts.getValue("ppt/_rels/presentation.xml.rels").decodeToString().contains("slides/slide2.xml"))
        assertTrue(parts.getValue("ppt/media/image2.jpeg").contentEquals(byteArrayOf(1,2,3)))
    }

    @Test
    fun illustrationGenerationSendsOnlyTheSceneOrSlideContext() {
        val slide = newPresentationSlide("image-right")
            .with("title", "Bedside care")
            .with("body", "An example of active listening")
        assertEquals(fields("subject" to "A nurse listening to a patient"), illustrationRequest(slide, " A nurse listening to a patient "))
        val fallback = illustrationRequest(slide, "")
        assertEquals(setOf("context"), fallback.keys)
        assertEquals("Bedside care", fallback.child("context").text("title"))
        assertEquals(setOf("title", "body", "secondary"), fallback.child("context").keys)
    }

    @Test
    fun fullTestKeepsTheSelectedCountryAcrossItsBackendRequests() {
        assertEquals(listOf("IN", "NP"), fullTestCountries.take(2))
        assertTrue(NEPAL_EXAM_SUGGESTIONS.any { it.name.startsWith("Lok Sewa Aayog") })
        val discover = studioJson.encodeToJsonElement(FullTestDiscoverRequest.serializer(), FullTestDiscoverRequest(countryCode = "NP"))
        val research = studioJson.encodeToJsonElement(FullTestResearchRequest.serializer(),
            FullTestResearchRequest(examName = "Lok Sewa", countryCode = "NP"))
        val generate = studioJson.encodeToJsonElement(FullTestGenerateRequest.serializer(),
            FullTestGenerateRequest(examName = "Lok Sewa", countryCode = "NP",
                config = FullTestGenerateConfigDto(1, emptyList(), listOf("mcq"), null)))
        assertEquals(listOf("discover", "research", "generate"), listOf(discover, research, generate).map { (it as JsonObject).text("phase") })
        assertTrue(listOf(discover, research, generate).all { (it as JsonObject).text("countryCode") == "NP" })
    }

    @Test
    fun draggingAndResizingKeepBoxesOnSlideAndFeedTheExportScene() {
        val definitions = studioJson.parseToJsonElement(asset("presentation-designs.json").readText()) as JsonObject
        val theme = definitions.items("themes").first()
        val original = SlideBox(10.0, 20.0, 40.0, 25.0)
        val atEdge = original.moved(100.0, -200.0)
        assertEquals(SlideBox(60.0, 0.0, 40.0, 25.0), atEdge)
        val expanded = original.resized(SlideHandle.BOTTOM_RIGHT, 100.0, 100.0)
        assertEquals(SlideBox(10.0, 20.0, 90.0, 80.0), expanded)
        val smaller = original.resized(SlideHandle.TOP_LEFT, 100.0, 100.0)
        assertEquals(SlideBox(45.0, 40.0, 5.0, 5.0), smaller)
        val slide = editSlideBounds(newPresentationSlide("cover"), "title", expanded)
        assertEquals(expanded, slideScene(slide, theme, definitions).bounds("title"))
    }

    @Test
    fun editingTextAndChangingFontSizePreserveInlineStyles() {
        val accent = fields("color" to "3F50B5").with("bold", true)
        val original = newPresentationSlide("cover").with("title", "First lesson")
            .with("textStyles", fields().with("title", JsonArray(listOf(
                fields().with("from", 0).with("to", 5).with("style", accent)
            ))))
        val edited = editSlideText(original, "title", "Second lesson")
        val resized = formatSlideText(edited, "title") { it.with("fontSize", 48) }
        val runs = slideRuns(resized, "title")
        assertEquals("Second lesson", runs.joinToString("") { it.text })
        assertEquals("3F50B5", runs.first().style.text("color"))
        assertTrue(runs.all { it.style.text("fontSize") == "48" })
        assertEquals("First lesson", original.text("title"))
    }

    @Test
    fun everyPresentationThemePreviewsADifferentLessonCover() {
        val definitions = studioJson.parseToJsonElement(asset("presentation-designs.json").readText()) as JsonObject
        val themes = definitions.items("themes")
        val titles = themes.map { theme ->
            val slide = presentationThemeCover(theme.text("id"))
            assertEquals("cover", slide.text("layout"))
            assertTrue(slide.text("body").isNotBlank())
            assertNotEquals(theme.text("name"), slide.text("title"))
            assertEquals(listOf("title", "body"), slideScene(slide, theme, definitions).text.map { it.field })
            slide.text("title")
        }
        assertEquals(themes.size, titles.distinct().size)
    }

    @Test
    fun introductionsAppearOnlyForLoadedEmptyLibrariesOnFirstVisit() {
        assertTrue(showStudioIntro(listLoaded = true, itemCount = 0, seen = false))
        assertFalse(showStudioIntro(listLoaded = false, itemCount = 0, seen = false))
        assertFalse(showStudioIntro(listLoaded = true, itemCount = 0, seen = true))
        assertFalse(showStudioIntro(listLoaded = true, itemCount = 2, seen = false))
    }

    @Test
    fun markingQuestionsRequireDistinctNumbersAndPositiveTotal() {
        val first = fields("id" to "a", "number" to "1a", "text" to "Explain evaporation.").with("maxMarks", 2)
        val second = fields("id" to "b", "number" to "1B", "text" to "Give an example.").with("maxMarks", 1)
        assertEquals(null, questionSubmissionError(listOf(first, second)))
        assertTrue(questionSubmissionError(listOf(first, second.with("number", " 1A ")))!!.contains("distinct"))
        assertTrue(questionSubmissionError(listOf(first.with("maxMarks", 0)))!!.contains("greater than zero"))
    }

    @Test
    fun markingMappingRequiresEveryPdfAndRejectsOverlappingPageRanges() {
        val file = fields("id" to "sheet", "status" to "ready").with("pages", 4)
        val first = markingMappingRow("sheet", 1, 2, "first")
        val second = markingMappingRow("sheet", 3, 4, "second")
        assertEquals(null, markingMappingError(listOf(file), listOf(first, second)))
        assertTrue(markingMappingError(listOf(file), listOf(first, second.with("pageStart", 2)))!!.contains("overlap"))
        assertTrue(markingMappingError(listOf(file), listOf(first, second.with("pageEnd", 5)))!!.contains("inside"))
        val other = file.with("id", "other")
        assertTrue(markingMappingError(listOf(file, other), listOf(first, second))!!.contains("every PDF"))
        assertTrue(markingMappingError(listOf(file.with("status", "processing")), listOf(first))!!.contains("detection"))
    }

    @Test
    fun flashcardEditorPersistsOrderedCardsWithTheExistingDeckFormat() {
        val original = listOf(Flashcard("First", "One"), Flashcard("Second", "Two"), Flashcard("First", "One"))
        val reordered = moveStudioItem(original, 1, 2)
        val deck = FlashcardDeck(title = "Revision", cards = reordered)
        assertTrue(deck.isComplete)
        assertEquals(listOf("First", "First", "Second"), deck.cards.map { it.front })
        val encoded = studioJson.encodeToJsonElement(FlashcardDeck.serializer(), deck) as JsonObject
        assertTrue(encoded.items("cards").all { it.keys == setOf("front", "back") })
        assertFalse(deck.copy(title = "x".repeat(MAX_FLASHCARD_TITLE + 1)).isComplete)
        assertFalse(deck.copy(description = "x".repeat(MAX_FLASHCARD_DESCRIPTION + 1)).isComplete)
        assertFalse(deck.copy(cards = reordered + Flashcard()).isComplete)
        assertEquals("🌱", "🌱x".limitFlashcardLength(1))
    }

    @Test
    fun assignmentBlockMovementPreservesIdsAndAppearance() {
        val first = fields("id" to "first", "body" to "Original content")
        val second = fields("id" to "second", "body" to "Other content")
        val section = fields("id" to "section").with("blocks", JsonArray(listOf(first, second)))
        val document = fields().with("sections", JsonArray(listOf(section)))
        val edited = changeAssignmentSection(document, "section") { entry ->
            val reordered = entry.with("blocks", JsonArray(moveAssignmentItem(entry.items("blocks"), "second", "first")))
            changeAssignmentBlock(reordered, "second") {
                it.with("appearance", fields("width" to "compact", "textSize" to "large"))
            }
        }
        val blocks = edited.items("sections").single().items("blocks")
        assertEquals(listOf("second", "first"), blocks.map { it.text("id") })
        assertEquals(AssignmentWidth.COMPACT, assignmentWidth(blocks.first()))
        assertEquals(AssignmentTextSize.LARGE, assignmentTextSize(blocks.first()))
        assertEquals("Other content", blocks.first().text("body"))
        assertEquals(first, blocks.last())
        assertEquals(AssignmentWidth.FULL, assignmentWidth(first))
        assertEquals(AssignmentTextSize.STANDARD, assignmentTextSize(first))
    }

    @Test
    fun assignmentTemplatesRetainWebsiteContentButCreateIndependentSectionsAndBlocks() {
        val catalog = studioJson.parseToJsonElement(asset("assignment-templates.json").readText()) as JsonObject
        assertEquals(14,catalog.items("templates").size)
        val template = catalog.items("templates").first().child("document")
        val copy = newAssignmentFrom(template)
        assertEquals(template.text("title"),copy.text("title"))
        assertEquals(template.child("settings"),copy.child("settings"))
        val originalSection = template.items("sections").first()
        val copySection = copy.items("sections").first()
        assertNotEquals(originalSection.text("id"),copySection.text("id"))
        assertEquals(originalSection.text("title"),copySection.text("title"))
        assertNotEquals(originalSection.items("blocks").first().text("id"),copySection.items("blocks").first().text("id"))
        assertFalse(copySection.items("blocks").isEmpty())
    }
}
