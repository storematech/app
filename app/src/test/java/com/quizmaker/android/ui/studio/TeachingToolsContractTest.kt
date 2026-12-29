package com.quizmaker.android.ui.studio

import com.quizmaker.android.repository.GameKind
import com.quizmaker.android.repository.fields
import com.quizmaker.android.repository.importFigure
import com.quizmaker.android.repository.invitationStatus
import com.quizmaker.android.repository.with
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class TeachingToolsContractTest {
    @Test
    fun gamesUseTheSameStorageRepresentationsAsTheWebsite() {
        for (kind in GameKind.entries) {
            val entries = listOf(GameEntry("PLANT", if (kind == GameKind.WORD_SEARCH) "" else "A living organism"))
            val value = gameEntryPayload(kind, entries)
            val key = if (kind == GameKind.MATCHING) "pairs" else "words"
            assertTrue(if (kind == GameKind.WORD_SEARCH) value is JsonArray else value is JsonPrimitive && value.isString)
            assertEquals(entries, gameEntries(kind, fields().with(key, value)))
        }
    }

    @Test
    fun importedFigureBoundsAreValidatedBeforeCropping() {
        fun figure(page: Int, vararg corners: Int) = fields().with("page", page)
            .with("bounds", JsonArray(corners.map { JsonPrimitive(it) }))
        val valid = importFigure(figure(2, 100, 200, 500, 800))
        assertEquals(2, valid?.page)
        assertEquals(200, valid?.left)
        assertEquals(800, valid?.right)
        assertNull(importFigure(figure(21, 100, 200, 500, 800)))
        assertNull(importFigure(figure(2, 500, 200, 100, 800)))
        assertNull(importFigure(figure(2, 0, 0, 1000, 1000)))
    }

    @Test
    fun onlyPendingInvitationsCanBeSharedOrRevokedFromTheApp() {
        val now = Instant.parse("2026-12-22T04:30:00Z")
        val active = fields("expires_at" to "2026-12-23T04:30:00Z")
        assertEquals("Pending", invitationStatus(active, now))
        assertEquals("Accepted", invitationStatus(active.with("accepted_at", "2026-12-21T00:00:00Z"), now))
        assertEquals("Revoked", invitationStatus(active.with("revoked_at", "2026-12-21T00:00:00Z"), now))
        assertEquals("Expired", invitationStatus(active.with("expires_at", "2026-12-22T04:30:00Z"), now))
    }
}
