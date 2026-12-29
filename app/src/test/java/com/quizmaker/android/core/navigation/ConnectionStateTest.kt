package com.quizmaker.android.core.navigation

import io.github.jan.supabase.auth.status.RefreshFailureCause
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.auth.user.UserSession
import java.io.IOException
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ConnectionStateTest {
    @Test fun slowRestoreAndFailedRefreshNeverResolveToLogin() {
        val failure = SessionStatus.RefreshFailure(RefreshFailureCause.NetworkError(IOException()))
        for (online in listOf(false, true)) {
            assertFalse(canResolveSession(SessionStatus.Initializing, online))
            assertFalse(canResolveSession(failure, online))
        }
    }

    @Test fun restoredSessionResumesAfterReconnect() {
        val status = SessionStatus.Authenticated(
            UserSession("test", "test", null, null, 3600L, "bearer", null, "test")
        )
        assertFalse(canResolveSession(status, false))
        assertTrue(canResolveSession(status, true))
    }

    @Test fun confirmedSignOutWorksEvenOffline() {
        assertTrue(canResolveSession(SessionStatus.NotAuthenticated(true), false))
        assertTrue(canResolveSession(SessionStatus.NotAuthenticated(), true))
    }
}
