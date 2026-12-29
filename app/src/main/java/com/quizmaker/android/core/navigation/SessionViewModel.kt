package com.quizmaker.android.core.navigation

import android.Manifest
import android.net.ConnectivityManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.quizmaker.android.core.analytics.AnalyticsLogger
import com.quizmaker.android.core.network.AppResult
import com.quizmaker.android.core.prefs.AppIntroPrefs
import com.quizmaker.android.core.prefs.NotificationPermissionPrefs
import com.quizmaker.android.core.prefs.TrialPrefs
import com.quizmaker.android.repository.AuthRepository
import com.quizmaker.android.util.TrialStatus
import com.quizmaker.android.util.trialStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.jan.supabase.auth.status.SessionStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject

/** Whether the initial nav graph should show the loading gate, the auth flow, the main app, or one of the one-time/recurring post-login interstitials. */
enum class SessionGate { LOADING, CONNECTING, LOGGED_OUT, LOGGED_IN, NEEDS_PHONE, NEEDS_NOTIFICATION_PERMISSION, NEEDS_APP_INTRO, TRIAL_JUST_STARTED, TRIAL_ENDED }

/** A hung network call (bad connectivity, etc.) during cold-start gate resolution should never
 *  leave the "Y" loading screen spinning forever — past this, resolution fails open the same way
 *  a profile-fetch *error* already does below. */
private const val GATE_RESOLUTION_TIMEOUT_MS = 12_000L

/** Drives which nav graph (auth vs. main) is shown, based on the restored Supabase session. */
@HiltViewModel
class SessionViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val trialPrefs: TrialPrefs,
    private val notificationPermissionPrefs: NotificationPermissionPrefs,
    private val appIntroPrefs: AppIntroPrefs,
    private val analyticsLogger: AnalyticsLogger,
    @ApplicationContext private val context: Context
) : ViewModel() {

    fun guideOwner() = authRepository.currentUserId()
    var guideCountry by androidx.compose.runtime.mutableStateOf<Pair<String,String>?>(null)
        private set

    val sessionStatus: StateFlow<SessionStatus> get() = authRepository.sessionStatus

    private val connectivity = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    val online = connectivity.observeInternet().stateIn(
        viewModelScope, SharingStarted.Eagerly, connectivity.hasInternet()
    )

    private val _gate = MutableStateFlow(SessionGate.LOADING)
    val gate: StateFlow<SessionGate> = _gate.asStateFlow()

    init {
        viewModelScope.launch {
            // Limit the native splash, never the lifetime of a saved session.
            val slowStart = launch {
                delay(4_000)
                _gate.value = SessionGate.CONNECTING
            }
            val settled = combine(sessionStatus, online) { status, connected ->
                if (canResolveSession(status, connected)) status else null
            }.first { it != null }
            val destination = if (settled is SessionStatus.NotAuthenticated) {
                SessionGate.LOGGED_OUT
            } else {
                withTimeoutOrNull(GATE_RESOLUTION_TIMEOUT_MS) { resolvePostAuthGate() } ?: SessionGate.LOGGED_IN
            }
            slowStart.cancel()
            _gate.value = destination
        }
    }

    /**
     * Single post-authentication gate check, reused for both the cold-start gate above and the
     * nav graph's live sign-in transition. Priority: phone number, then notification permission,
     * then the one-time app intro carousel, then trial state (premium accounts skip straight
     * through). Fails open to LOGGED_IN on a profile-fetch error — a network hiccup should never
     * lock a signed-in user out of the app.
     */
    suspend fun resolvePostAuthGate(): SessionGate {
        // notifyOnError = false: this fires right after every sign-in/sign-up as an internal
        // gate check, and already fails open to LOGGED_IN below — a transient hiccup here isn't
        // a real error the user needs to see (was surfacing a confusing "high demand" toast on
        // top of the CollectPhone screen for brand-new accounts).
        val profile = (authRepository.getCurrentProfile(notifyOnError = false) as? AppResult.Success)?.data
            ?: return SessionGate.LOGGED_IN
        // This is the only gate-resolution path that runs on *every* cold start once a session is
        // restored — not just a fresh interactive sign-in (AuthViewModel already calls this too,
        // redundantly but harmlessly, right when that happens). Without this, a user who just
        // reopens the app with an already-valid session — the common case — never re-identifies to
        // PostHog, so if the very first identify() for their account ever missed the email (or ran
        // before this call existed), every event since keeps showing the bare distinct_id in the UI
        // with no way to self-heal short of signing out and back in.
        guideCountry = profile.id to profile.country
        analyticsLogger.setUserId(profile.id, profile.email)
        if (profile.phoneNumber.isBlank()) return SessionGate.NEEDS_PHONE
        if (needsNotificationPermissionPrompt(profile.id)) return SessionGate.NEEDS_NOTIFICATION_PERMISSION
        if (!appIntroPrefs.hasShownIntro(profile.id)) return SessionGate.NEEDS_APP_INTRO
        return when (profile.trialStatus()) {
            TrialStatus.Premium -> SessionGate.LOGGED_IN
            TrialStatus.Expired -> SessionGate.TRIAL_ENDED
            // An admin-granted extension isn't a "new" trial start, so it skips straight to the
            // app — the Dashboard banner (see TrialExtendedBanner) is what actually breaks the news.
            is TrialStatus.Extended -> SessionGate.LOGGED_IN
            is TrialStatus.Active -> resolveActiveTrialGate(profile.id)
        }
    }

    /**
     * No "your trial has started" congrats interstitial anymore — a brand-new user goes straight
     * into the app instead of being handed a trial-days countdown before they've explored
     * anything. The very first time this resolves Active for the account, it still logs the
     * trial-start analytics event once (see TrialPrefs) and routes straight to AiQuiz (matching
     * where the old congrats screen's "Start Journey" button used to send new users) rather than
     * Dashboard; every resolution after that is a normal LOGGED_IN landing on Dashboard.
     */
    private suspend fun resolveActiveTrialGate(userId: String): SessionGate {
        if (trialPrefs.hasShownTrialStarted(userId)) return SessionGate.LOGGED_IN
        trialPrefs.markTrialStartedShown(userId)
        analyticsLogger.logTrialStarted()
        return SessionGate.TRIAL_JUST_STARTED
    }

    /** True right after phone collection for a new account, and right after sign-in for a
     *  returning one whenever the system permission isn't already granted — but only once ever
     *  per account+device (see [NotificationPermissionPrefs]), and never below API 33 where this
     *  runtime permission doesn't exist. */
    private suspend fun needsNotificationPermissionPrompt(userId: String): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) return false
        return !notificationPermissionPrefs.hasShownPrompt(userId)
    }
}
