package com.quizmaker.android.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.quizmaker.android.core.network.AppResult
import com.quizmaker.android.core.prefs.FeatureTourBannerPrefs
import com.quizmaker.android.data.model.Quiz
import com.quizmaker.android.data.model.QuizResponse
import com.quizmaker.android.data.model.SaleDay
import com.quizmaker.android.repository.AuthRepository
import com.quizmaker.android.repository.ProfileRepository
import com.quizmaker.android.repository.QuestionRepository
import com.quizmaker.android.repository.QuizRepository
import com.quizmaker.android.repository.ReportedQuestionsRepository
import com.quizmaker.android.repository.SaleDayRepository
import com.quizmaker.android.util.TrialStatus
import com.quizmaker.android.util.trialStatus
import com.google.firebase.messaging.FirebaseMessaging
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.math.roundToInt
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant
import javax.inject.Singleton

enum class DashboardDateRange(val label: String, val days: Int?) {
    LAST_7_DAYS("Last 7 Days", 7),
    LAST_30_DAYS("Last 30 Days", 30),
    LAST_90_DAYS("Last 90 Days", 90),
    ALL_TIME("All Time", null),
    /** [days] unused — filtering instead reads [DashboardUiState.customRangeStart]/[DashboardUiState.customRangeEnd]. */
    CUSTOM("Custom Range", null)
}

data class DashboardUiState(
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val creatorName: String = "",
    val selectedRange: DashboardDateRange = DashboardDateRange.LAST_7_DAYS,
    val totalQuizzes: Int = 0,
    val totalQuestions: Int = 0,
    val totalResponses: Int = 0,
    val weeklyResponses: Int = 0,
    val activity: List<ActivityBucket> = emptyList(),
    val averageScorePercent: Int = 0,
    val reportedQuestionsCount: Int = 0,
    val searchQuery: String = "",
    val recentSubmissions: List<QuizResponse> = emptyList(),
    val quizzes: List<Quiz> = emptyList(),
    val quizTitleById: Map<String, String> = emptyMap(),
    val recentQuizzes: List<Quiz> = emptyList(),
    val recentQuizQuestionCounts: Map<String, Int> = emptyMap(),
    /** Only meaningful when [selectedRange] is [DashboardDateRange.CUSTOM]. [customRangeEnd] is
     *  stored exclusive (start of the day *after* the picked "To" date) — see
     *  DashboardDateRangeSheet's KDoc for why. */
    val customRangeStart: Instant? = null,
    val customRangeEnd: Instant? = null,
    val activeSale: SaleDay? = null,
    val trialStatus: TrialStatus = TrialStatus.Premium,
    val showTrialPaywall: Boolean = false,
    /** Session-or-permanently dismissed via the "View Feature" banner's X — see
     *  DashboardViewModel.onDismissFeatureTourBanner's KDoc for the two-strike rule. */
    val featureTourBannerDismissed: Boolean = false
)

// Keep the source responses too, so a restored screen can change filters without a fetch.
internal data class DashboardSnapshot(
    val userId: String,
    val state: DashboardUiState,
    val responses: List<QuizResponse>,
    val loadedAt: Long
)

@Singleton
class DashboardStateCache @Inject constructor() {
    internal var lastState: DashboardSnapshot? = null

    internal fun restore(userId: String?) = lastState?.takeIf { it.userId == userId }

    internal fun shouldRefresh(loadedAt: Long?, now: Long): Boolean =
        needsRefresh || loadedAt == null || now - loadedAt >= 5 * 60_000L

    /** True once the "View Feature" banner's X has been tapped this app session — reset only by a
     *  fresh process start (this is a process-lifetime singleton, same as [lastState]), unlike the
     *  permanent dismiss which is tracked in [FeatureTourBannerPrefs]. Living here rather than in
     *  DashboardViewModel itself so it survives the ViewModel recreations described above. */
    var featureTourBannerDismissedThisSession: Boolean = false

    /**
     * Set by any ViewModel that creates/edits a quiz, question, or learner elsewhere in the app
     * (CreateQuizViewModel, QuestionBankViewModel, AiQuizViewModel, LearnersViewModel — see each
     * for exactly where) — consumed by DashboardViewModel.refreshIfNeeded() the next time the
     * Dashboard screen (re)enters composition. Since this cache (and the ViewModel that might be
     * retaining stale [lastState]) survives a bottom-nav tab switch, without this a user who
     * created a quiz elsewhere and tapped back to Dashboard would keep seeing the old counts until
     * something else happened to trigger a fetch. A plain flag rather than a SharedFlow/event
     * since "was anything dirtied since last shown" is exactly a boolean, not a stream of events —
     * and it means switching tabs back and forth with no real change in between costs nothing.
     */
    var needsRefresh: Boolean = false
}

@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val quizRepository: QuizRepository,
    private val questionRepository: QuestionRepository,
    private val saleDayRepository: SaleDayRepository,
    private val profileRepository: ProfileRepository,
    private val reportedQuestionsRepository: ReportedQuestionsRepository,
    private val featureTourBannerPrefs: FeatureTourBannerPrefs,
    private val stateCache: DashboardStateCache
) : ViewModel() {

    private val userId = authRepository.currentUserId()
    private val restored = stateCache.restore(userId)
    private val _uiState = MutableStateFlow(restored?.state?.copy(
        showTrialPaywall = false,
        featureTourBannerDismissed = stateCache.featureTourBannerDismissedThisSession ||
            restored.state.featureTourBannerDismissed
    ) ?: DashboardUiState())
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    private var allQuizzes = _uiState.value.quizzes
    private var recentQuizQuestionCounts = _uiState.value.recentQuizQuestionCounts
    private var allCompletedResponses = restored?.responses.orEmpty()
    private var creatorName = _uiState.value.creatorName
    private var totalQuestions = _uiState.value.totalQuestions
    private var reportedQuestionsCount = _uiState.value.reportedQuestionsCount
    private var activeSale = _uiState.value.activeSale
    private var trialStatus = _uiState.value.trialStatus
    private var featureTourBannerDismissCount = 0
    private var loadedAt = restored?.loadedAt
    private var refreshJob: kotlinx.coroutines.Job? = null

    init {
        refreshIfNeeded()
        uploadFcmToken()
    }

    /**
     * Fire-and-forget, once per ViewModel lifetime (roughly "once per Dashboard visit/session" —
     * matches hiltViewModel()'s NavBackStackEntry scoping). Also re-run from QuizFcmService's own
     * onNewToken() whenever FCM rotates the token, so this call is a belt-and-braces top-up, not
     * the only path.
     */
    private fun uploadFcmToken() {
        val userId = authRepository.currentUserId() ?: return
        FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
            viewModelScope.launch { profileRepository.updateFcmToken(userId, token) }
        }
    }

    // Pick up remote submissions on re-entry after five minutes, without blocking the UI.
    fun refreshIfNeeded() {
        if (stateCache.shouldRefresh(loadedAt, android.os.SystemClock.elapsedRealtime())) refresh()
    }

    fun refresh() {
        val userId = userId ?: return
        if (refreshJob?.isActive == true || authRepository.currentUserId() != userId) return
        if (stateCache.needsRefresh) stateCache.lastState = null
        stateCache.needsRefresh = false
        refreshJob = viewModelScope.launch {
            val showSkeleton = loadedAt == null && _uiState.value.isLoading
            _uiState.value = _uiState.value.copy(isLoading = showSkeleton, errorMessage = null)

            val profileResult = authRepository.getCurrentProfile()
            val quizzesResult = quizRepository.getQuizzesForUser(userId)
            val responsesResult = quizRepository.getResponsesForUser(userId)
            val questionsResult = questionRepository.getQuestionsForUser(userId)
            val saleDaysResult = saleDayRepository.getSaleDays()
            // Keep the rest of the dashboard available if the report count fails.
            val reportedCountResult = reportedQuestionsRepository.getPendingCount(userId)

            if (quizzesResult is AppResult.Error) {
                _uiState.value = _uiState.value.copy(isLoading = false, errorMessage = quizzesResult.message)
                return@launch
            }

            val questions = (questionsResult as? AppResult.Success)?.data.orEmpty()

            allQuizzes = (quizzesResult as AppResult.Success).data
            val recentQuizIds = allQuizzes.sortedByDescending { it.createdAt }.take(RECENT_QUIZZES_LIMIT).map { it.id }
            recentQuizQuestionCounts = (quizRepository.getQuestionCountsForQuizzes(recentQuizIds) as? AppResult.Success)?.data.orEmpty()
            // A responses-fetch failure (e.g. a slow "all my quiz ids, then all their responses"
            // query timing out) shouldn't blank out quizzes/questions data that already loaded fine —
            // fall back to no responses and surface the error inline instead of hard-failing the page.
            allCompletedResponses = (responsesResult as? AppResult.Success)?.data
                ?.filter { it.completed && !it.cancelled }
                .orEmpty()
            totalQuestions = questions.size
            reportedQuestionsCount = (reportedCountResult as? AppResult.Success)?.data ?: 0
            creatorName = when (profileResult) {
                is AppResult.Success -> profileResult.data.name
                is AppResult.Error -> ""
            }
            trialStatus = (profileResult as? AppResult.Success)?.data?.trialStatus() ?: TrialStatus.Premium
            featureTourBannerDismissCount = featureTourBannerPrefs.getDismissCount(userId)

            val now = Clock.System.now()
            activeSale = (saleDaysResult as? AppResult.Success)?.data?.firstOrNull { sale ->
                val start = sale.startedAt
                val end = sale.endAt
                start != null && end != null && now >= start && now <= end
            }

            val partialError = (responsesResult as? AppResult.Error)?.message
            loadedAt = if (partialError == null) android.os.SystemClock.elapsedRealtime() else null
            applyRange(_uiState.value.selectedRange, partialErrorMessage = partialError)
        }
    }

    fun onRangeSelected(range: DashboardDateRange) {
        applyRange(range)
    }

    /** [end] is exclusive (start of the day *after* the picked "To" date) — see
     *  DashboardDateRangeSheet's KDoc for why. */
    fun onCustomRangeSelected(start: Instant, end: Instant) {
        _uiState.value = _uiState.value.copy(customRangeStart = start, customRangeEnd = end)
        applyRange(DashboardDateRange.CUSTOM)
    }

    fun onSearchQueryChange(query: String) {
        _uiState.value = _uiState.value.copy(searchQuery = query)
        applyRange(_uiState.value.selectedRange)
    }

    private fun applyRange(range: DashboardDateRange, partialErrorMessage: String? = null) {
        val now = Clock.System.now()
        val cutoff = range.days?.let { now - it.days }
        val completed = if (range == DashboardDateRange.CUSTOM) {
            val start = _uiState.value.customRangeStart
            val end = _uiState.value.customRangeEnd
            if (start != null && end != null) {
                allCompletedResponses.filter { r -> r.completedAt != null && r.completedAt >= start && r.completedAt < end }
            } else {
                allCompletedResponses
            }
        } else {
            if (cutoff == null) {
                allCompletedResponses
            } else {
                allCompletedResponses.filter { r -> r.completedAt != null && r.completedAt >= cutoff }
            }
        }

        // quiz_responses.score is already a 0-100 percentage (matching the web app's convention),
        // so this is a plain average — no maxPoints conversion needed.
        val averageScore = if (completed.isNotEmpty()) completed.map { it.score }.average().roundToInt() else 0

        val query = _uiState.value.searchQuery.trim()
        val submissions = if (query.isBlank()) {
            completed.sortedByDescending { it.completedAt }.take(8)
        } else {
            completed
                .filter {
                    it.userEmail.contains(query, ignoreCase = true) ||
                        it.userName?.contains(query, ignoreCase = true) == true
                }
                .sortedByDescending { it.completedAt }
        }

        val custom = range == DashboardDateRange.CUSTOM
        val weekStart = now - 7.days
        val newState = _uiState.value.copy(
            weeklyResponses = allCompletedResponses.count { it.completedAt != null && it.completedAt >= weekStart },
            activity = activityBuckets(
                completed,
                if (custom) _uiState.value.customRangeStart else cutoff,
                if (custom) _uiState.value.customRangeEnd?.minus(1.days) ?: now else now
            ),
            isLoading = false,
            errorMessage = partialErrorMessage,
            creatorName = creatorName,
            selectedRange = range,
            totalQuizzes = allQuizzes.size,
            totalQuestions = totalQuestions,
            totalResponses = completed.size,
            averageScorePercent = averageScore,
            reportedQuestionsCount = reportedQuestionsCount,
            recentSubmissions = submissions,
            quizzes = allQuizzes,
            quizTitleById = allQuizzes.associate { it.id to it.title },
            recentQuizzes = allQuizzes.sortedByDescending { it.createdAt }.take(RECENT_QUIZZES_LIMIT),
            recentQuizQuestionCounts = recentQuizQuestionCounts,
            activeSale = activeSale,
            trialStatus = trialStatus,
            featureTourBannerDismissed = _uiState.value.featureTourBannerDismissed || stateCache.featureTourBannerDismissedThisSession ||
                featureTourBannerDismissCount >= FeatureTourBannerPrefs.PERMANENT_DISMISS_THRESHOLD
        )
        _uiState.value = newState
        val timestamp = loadedAt ?: return
        if (userId != null && authRepository.currentUserId() == userId) {
            stateCache.lastState = DashboardSnapshot(userId, newState, allCompletedResponses, timestamp)
        }
    }

    /**
     * The banner's X: hides it for the rest of this app session every time (see
     * DashboardStateCache.featureTourBannerDismissedThisSession — reset only by a fresh process
     * start), while the persisted count in [featureTourBannerPrefs] only crosses
     * [FeatureTourBannerPrefs.PERMANENT_DISMISS_THRESHOLD] — and so only hides it for good — on the
     * *second* time this is ever called for the account, which naturally happens in some later
     * session since the first close already hid it for the rest of this one.
     */
    fun onDismissFeatureTourBanner() {
        stateCache.featureTourBannerDismissedThisSession = true
        _uiState.value = _uiState.value.copy(featureTourBannerDismissed = true)
        val userId = authRepository.currentUserId() ?: return
        viewModelScope.launch { featureTourBannerPrefs.incrementDismissCount(userId) }
    }

    /** Gate for the quick-action "Create Quiz"/"Scanner" buttons — shows the paywall sheet instead
     *  of navigating when the trial's expired, same rule QuizList/QuestionBank already enforce. */
    fun onCreateQuizClick(onAllowed: () -> Unit) = gateOnTrial(onAllowed)

    private fun gateOnTrial(onAllowed: () -> Unit) {
        if (_uiState.value.trialStatus is TrialStatus.Expired) {
            _uiState.value = _uiState.value.copy(showTrialPaywall = true)
        } else {
            onAllowed()
        }
    }

    fun dismissTrialPaywall() {
        _uiState.value = _uiState.value.copy(showTrialPaywall = false)
    }

    private companion object {
        const val RECENT_QUIZZES_LIMIT = 3
    }
}
