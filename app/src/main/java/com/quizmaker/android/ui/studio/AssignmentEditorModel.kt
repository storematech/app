package com.quizmaker.android.ui.studio

import com.quizmaker.android.repository.child
import com.quizmaker.android.repository.items
import com.quizmaker.android.repository.text
import com.quizmaker.android.repository.with
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject

internal enum class AssignmentWidth(val value: String, val label: String, val fraction: Float) {
    FULL("full", "Full width", 1f),
    COMPACT("compact", "Compact", .8f)
}

internal enum class AssignmentTextSize(val value: String, val label: String) {
    SMALL("small", "Small"), STANDARD("standard", "Standard"), LARGE("large", "Large")
}

internal fun assignmentWidth(block: JsonObject) =
    AssignmentWidth.entries.firstOrNull { it.value == block.child("appearance").text("width") } ?: AssignmentWidth.FULL

internal fun assignmentTextSize(block: JsonObject) =
    AssignmentTextSize.entries.firstOrNull { it.value == block.child("appearance").text("textSize") } ?: AssignmentTextSize.STANDARD

internal fun changeAssignmentSection(document: JsonObject, sectionId: String, change: (JsonObject) -> JsonObject): JsonObject =
    document.with("sections", JsonArray(document.items("sections").map {
        if (it.text("id") == sectionId) change(it) else it
    }))

internal fun changeAssignmentBlock(section: JsonObject, blockId: String, change: (JsonObject) -> JsonObject): JsonObject =
    section.with("blocks", JsonArray(section.items("blocks").map {
        if (it.text("id") == blockId) change(it) else it
    }))

internal fun moveAssignmentItem(items: List<JsonObject>, source: String, target: String): List<JsonObject> {
    val from = items.indexOfFirst { it.text("id") == source }
    val to = items.indexOfFirst { it.text("id") == target }
    return moveStudioItem(items, from, to)
}
