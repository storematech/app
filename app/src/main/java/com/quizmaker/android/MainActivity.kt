package com.quizmaker.android

import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import androidx.lifecycle.lifecycleScope
import androidx.navigation.compose.rememberNavController
import com.quizmaker.android.core.messaging.EXTRA_RESPONSE_ID
import com.quizmaker.android.core.navigation.QuizMakerNavGraph
import com.quizmaker.android.core.navigation.SessionGate
import com.quizmaker.android.core.navigation.SessionViewModel
import com.quizmaker.android.core.navigation.quizShareIdFromLink
import com.quizmaker.android.core.navigation.flashcardShareIdFromLink
import com.quizmaker.android.core.payment.RazorpayResult
import com.quizmaker.android.core.payment.RazorpayResultBus
import com.quizmaker.android.core.prefs.AppThemeMode
import com.quizmaker.android.core.prefs.ThemePrefs
import com.quizmaker.android.core.theme.QuizMakerTheme
import com.razorpay.PaymentData
import com.razorpay.PaymentResultWithDataListener
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity(), PaymentResultWithDataListener {

    private var pendingQuizShareId by mutableStateOf<String?>(null)
    private var pendingFlashcardShareId by mutableStateOf<String?>(null)

    // Set from a quiz-submission notification tap (see QuizFcmService) — read once by NavGraph to
    // deep-link straight to that response, then cleared via onConsumedPendingResponse.
    private var pendingResponseId by mutableStateOf<String?>(null)

    // Razorpay's Checkout SDK calls back to whichever Activity launched it — this app is
    // single-Activity, so MainActivity implements that interface and just forwards the result
    // into a shared bus that PricingViewModel (wherever the checkout was actually started) reacts to.
    @Inject
    lateinit var razorpayResultBus: RazorpayResultBus

    @Inject
    lateinit var themePrefs: ThemePrefs

    // Same instance NavGraph's own hiltViewModel() call resolves to (both default to this
    // Activity's ViewModelStore) — grabbed here too just to read [SessionViewModel.gate] for the
    // splash screen's keep-on-screen condition below, before Compose has even run once.
    private val sessionViewModel: SessionViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        // Must run before super.onCreate() — applies Theme.QuizMaker.Splash's branded splash
        // (blue background + the "Y" mark) and then switches to Theme.QuizMaker once ready.
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)
        // Held up through the whole session/profile gate check (SessionGate.LOADING) instead of
        // dismissing after the first Compose frame — without this, the OS splash handed off
        // almost immediately to AppLoadingScreen, a second near-identical "Y + Yuno LMS + spinner"
        // screen, which read as a jarring double-loading flicker (and on a slow resolve, briefly
        // showed a bare background with no logo at all in the gap between the two). Now there's
        // only ever one loading screen — the system-rendered splash, which paints reliably and
        // immediately — for either a fresh sign-out (fast) or an existing session's gate check.
        splashScreen.setKeepOnScreenCondition { sessionViewModel.gate.value == SessionGate.LOADING }
        // Default enableEdgeToEdge() draws a translucent white/dark scrim behind the status bar
        // for contrast, which washes out full-bleed colored headers like Dashboard's banner into
        // a muddy gray strip. Screens that go under the status bar (Dashboard) provide their own
        // contrast via their background color + light/dark icon toggling, so no scrim is needed.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
        )
        // Belt-and-braces: on API 29+ the system can still paint its own translucent contrast
        // scrim behind a transparent status/nav bar regardless of the style above, which is
        // exactly what was washing Dashboard's colored banner out to white/gray on some devices.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isStatusBarContrastEnforced = false
            window.isNavigationBarContrastEnforced = false
        }
        pendingResponseId = intent?.getStringExtra(EXTRA_RESPONSE_ID)
        pendingQuizShareId = if (savedInstanceState == null) {
            quizShareIdFromLink(intent?.dataString)
        } else {
            savedInstanceState.getString("pendingQuizShareId")
        }
        pendingFlashcardShareId = if (savedInstanceState == null) flashcardShareIdFromLink(intent?.dataString)
            else savedInstanceState.getString("pendingFlashcardShareId")
        setContent {
            val themeMode by themePrefs.themeMode.collectAsState(initial = AppThemeMode.SYSTEM)
            val darkTheme = when (themeMode) {
                AppThemeMode.LIGHT -> false
                AppThemeMode.DARK -> true
                AppThemeMode.SYSTEM -> isSystemInDarkTheme()
            }
            SideEffect {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !darkTheme
                    isAppearanceLightNavigationBars = !darkTheme
                }
            }
            QuizMakerTheme(darkTheme = darkTheme) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    val controller = rememberNavController()
                    QuizMakerNavGraph(
                        navController = controller,
                        pendingResponseId = pendingResponseId,
                        onConsumedPendingResponse = { pendingResponseId = null },
                        pendingQuizShareId = pendingQuizShareId,
                        onConsumedQuizShareLink = { pendingQuizShareId = null },
                        pendingFlashcardShareId = pendingFlashcardShareId,
                        onConsumedFlashcardShareLink = { pendingFlashcardShareId = null }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        quizShareIdFromLink(intent.dataString)?.let { pendingQuizShareId = it }
        flashcardShareIdFromLink(intent.dataString)?.let { pendingFlashcardShareId = it }
        intent.getStringExtra(EXTRA_RESPONSE_ID)?.let { pendingResponseId = it }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("pendingQuizShareId", pendingQuizShareId)
        outState.putString("pendingFlashcardShareId", pendingFlashcardShareId)
        super.onSaveInstanceState(outState)
    }

    override fun onPaymentSuccess(razorpayPaymentId: String?, paymentData: PaymentData?) {
        val paymentId = razorpayPaymentId ?: paymentData?.paymentId
        if (paymentId.isNullOrBlank()) {
            onPaymentError(0, "Razorpay reported success without a payment id.", paymentData)
            return
        }
        lifecycleScope.launch {
            razorpayResultBus.emit(
                RazorpayResult.Success(orderId = paymentData?.orderId, paymentId = paymentId, signature = paymentData?.signature)
            )
        }
    }

    override fun onPaymentError(code: Int, description: String?, paymentData: PaymentData?) {
        lifecycleScope.launch {
            razorpayResultBus.emit(RazorpayResult.Failure(code = code, description = description))
        }
    }
}
