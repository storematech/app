package com.quizmaker.android.ui.studio

import com.quizmaker.android.repository.fields
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AssignmentLibraryTest {
    private fun actions(status: String, version: String = "", share: String = "") =
        assignmentActions(fields("status" to status, "published_version" to version, "share_id" to share),
            {}, {}, {}, {}, {}, {}).map { it.label }

    @Test
    fun draftsAndTemplatesKeepEditingAndDeletion() {
        assertEquals(listOf("Edit", "Preview", "Delete"), actions("draft"))
        assertEquals(listOf("Use template", "Preview", "Edit", "Delete"), actions("template"))
    }

    @Test
    fun publishedAndScheduledCardsExposeDifferentShortcuts() {
        assertEquals(listOf("Submissions", "Share", "Preview", "Edit", "Archive"),
            actions("published", "1", "code"))
        assertEquals(listOf("Edit", "Share", "Preview", "Submissions", "Archive"),
            actions("scheduled", "1", "code"))
        assertFalse("Share" in actions("published", "1"))
        assertFalse("Submissions" in actions("scheduled", share = "code"))
    }

    @Test
    fun archivedWorkRetainsAccessToSubmissionsAndCannotBeShared() {
        assertEquals(listOf("Submissions", "Preview", "Edit"), actions("archived", "1", "code"))
        assertEquals(listOf("Edit", "Preview", "Delete"), actions("archived"))
        assertFalse("Share" in actions("closed", "2", "code"))
        assertFalse("Delete" in actions("draft", "2"))
    }

    @Test
    fun reviewFiltersIncludeResubmittedWorkInPendingCount() {
        for (status in listOf("graded", "returned", "published")) {
            assertTrue(fields("status" to status).isReviewedSubmission())
        }
        for (status in listOf("submitted", "resubmitted", "pending", "")) {
            assertFalse(fields("status" to status).isReviewedSubmission())
        }
    }
}
