package com.quizmaker.android.data.model

/** Shared "new/edit question" form state — driven by Question Bank's own "New" button and Revision's "edit" tap alike. */
data class NewQuestionDraft(
    val text: String = "",
    val type: QuestionType = QuestionType.SINGLE_CHOICE,
    val options: List<String> = listOf("", "", "", ""),
    val correctOptionIndex: Int = 0,
    val correctOptionIndices: Set<Int> = setOf(0),
    val freeTextAnswer: String = "",
    val points: Double = 1.0,
    /** Points deducted for an attempted-but-wrong answer. 0 means negative marking is off — see
     *  QuestionEditSheet's "Enable Negative Marking" switch, which is what actually toggles this. */
    val negativePoints: Double = 0.0,
    val difficulty: QuestionDifficulty = QuestionDifficulty.MEDIUM,
    // A null id identifies a new question.
    val editingQuestionId: String? = null,
    val tags: List<String> = emptyList(),
    val explanation: String? = null,
    /** Excluded from scoring entirely (0 points, no correct/incorrect) — see QuestionEditSheet's
     *  "Ungraded" checkbox. A free-text question left *unchecked* here needs a human to manually
     *  award points after submission (see ManualMarkingScreen), since free text can't be
     *  auto-graded. */
    val isUngraded: Boolean = false,
    val image: QuestionImage? = null,
    val videoUrl: String? = null,
    val flashcard: Boolean = false,
    val passage: String? = null
)

/** Populates a draft for editing an existing question — used by both Question Bank and Revision. */
fun Question.toDraft(): NewQuestionDraft {
    val isChoice = type == QuestionType.SINGLE_CHOICE || type == QuestionType.MULTI_CHOICE
    val optionTexts = if (isChoice && options.isNotEmpty()) {
        options.map { it.text }
    } else {
        listOf("", "", "", "")
    }
    val correctIndex = options.indexOfFirst { it.isCorrect }.takeIf { it >= 0 } ?: 0
    val correctIndices = options.withIndex()
        .filter { (_, option) -> option.isCorrect }
        .map { (index, _) -> index }
        .toSet()
        .ifEmpty { setOf(0) }

    val video = readVideoQuestion(text)
    val reading = readPassage(text)
    val card = if (type == QuestionType.FREE_TEXT && isUngraded) readFlashcard(text) else null
    return NewQuestionDraft(
        flashcard = card != null,
        videoUrl = video?.url,
        text = video?.prompt ?: card?.front ?: reading?.prompt ?: text,
        passage = reading?.passage,
        type = type,
        options = optionTexts,
        correctOptionIndex = correctIndex,
        correctOptionIndices = correctIndices,
        freeTextAnswer = card?.back ?: correctAnswer.orEmpty(),
        points = points,
        negativePoints = negativePoints,
        difficulty = difficulty ?: QuestionDifficulty.MEDIUM,
        editingQuestionId = id,
        image = imageUrl?.takeIf { it.isNotBlank() }?.let { QuestionImage.Saved(it) },
        tags = tags,
        explanation = explanation,
        isUngraded = card == null && isUngraded
    )
}

/** Only a newly picked photo needs uploading. Null means there is no attachment. */
sealed interface QuestionImage {
    data class Saved(val url: String) : QuestionImage
    data class Picked(val uri: String) : QuestionImage
}
