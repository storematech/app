package com.quizmaker.android.repository

import com.quizmaker.android.core.network.AppResult
import com.quizmaker.android.data.model.NewQuestionDraft
import com.quizmaker.android.data.model.QuestionImage

internal suspend fun NewQuestionDraft.prepareQuestionImage(
    upload: suspend (String) -> AppResult<String>
): AppResult<String?> = when (val attachment = image) {
    null -> AppResult.Success(null)
    is QuestionImage.Saved -> AppResult.Success(attachment.url)
    is QuestionImage.Picked -> upload(attachment.uri)
}
