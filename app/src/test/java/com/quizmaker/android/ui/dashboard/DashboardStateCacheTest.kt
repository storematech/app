package com.quizmaker.android.ui.dashboard

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class DashboardStateCacheTest {
    private val cache = DashboardStateCache()

    @Test fun restoresEmptyDashboardOnlyForItsOwner() {
        val snapshot = DashboardSnapshot("teacher", DashboardUiState(isLoading = false), emptyList(), 100L)
        cache.lastState = snapshot
        assertSame(snapshot, cache.restore("teacher"))
        assertNull(cache.restore("other"))
        assertNull(cache.restore(null))
        cache.lastState = null
        assertNull(cache.restore("teacher"))
    }

    @Test fun skipsFreshTabReturnsButRefreshesOnChangesOrExpiry() {
        assertTrue(cache.shouldRefresh(null, 100L))
        assertFalse(cache.shouldRefresh(100L, 300099L))
        assertTrue(cache.shouldRefresh(100L, 300100L))
        cache.needsRefresh = true
        assertTrue(cache.shouldRefresh(100L, 101L))
    }
}
