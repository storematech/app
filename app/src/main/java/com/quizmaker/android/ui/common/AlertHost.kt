package com.quizmaker.android.ui.common

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quizmaker.android.core.alert.AlertBus
import com.quizmaker.android.core.alert.AlertType
import com.quizmaker.android.core.alert.AppAlert
import com.quizmaker.android.core.theme.PoppinsFamily
import com.quizmaker.android.core.theme.SuccessGreen
import kotlinx.coroutines.delay

private const val ALERT_DISPLAY_MS = 2800L

/**
 * Mounted once at the nav-graph root, floating above every screen — see NavGraph.kt. Collects
 * AlertBus (safeCall()'s errors + ViewModels' explicit success calls) and shows one premium strip
 * at a time; a second alert arriving mid-display simply queues behind the first via the SharedFlow
 * collector rather than interrupting it.
 */
@Composable
fun AlertHost(modifier: Modifier = Modifier) {
    var currentAlert by remember { mutableStateOf<AppAlert?>(null) }

    val accessibility = LocalAccessibilityManager.current
    LaunchedEffect(accessibility) {
        AlertBus.alerts.collect { alert ->
            currentAlert = alert
            delay(accessibility?.calculateRecommendedTimeoutMillis(ALERT_DISPLAY_MS, containsIcons = true,
                containsText = true, containsControls = alert.onAction != null) ?: ALERT_DISPLAY_MS)
            currentAlert = null
        }
    }

    // No inset padding here (unlike the old top-aligned version, which needed statusBars padding
    // of its own) — the call site in NavGraph.kt already accounts for the bottom nav bar / system
    // gesture inset, since whether that padding is needed depends on whether the app's own bottom
    // tab bar is showing, which only NavGraph knows.
    AnimatedVisibility(
        visible = currentAlert != null,
        enter = slideInVertically(tween(280)) { it } + fadeIn(tween(280)),
        exit = slideOutVertically(tween(220)) { it } + fadeOut(tween(220)),
        modifier = modifier.padding(horizontal = 20.dp, vertical = 10.dp)
    ) {
        currentAlert?.let { AlertStrip(it, onDismiss = { currentAlert = null }) }
    }
}

@Composable
private fun AlertStrip(alert: AppAlert, onDismiss: () -> Unit) {
    val isSuccess = alert.type == AlertType.SUCCESS
    val accent = if (isSuccess) SuccessGreen else MaterialTheme.colorScheme.error
    val shape = RoundedCornerShape(16.dp)
    val icon = if (isSuccess) Icons.Default.CheckCircle else Icons.Default.ErrorOutline

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(4.dp, shape)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .semantics { liveRegion = LiveRegionMode.Polite }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(36.dp).background(accent.copy(alpha = .12f), RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(10.dp))
        Text(
            alert.message,
            color = MaterialTheme.colorScheme.onSurface,
            fontFamily = PoppinsFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
            modifier = Modifier.weight(1f)
        )
        val onAction = alert.onAction
        if (alert.actionLabel != null && onAction != null) {
            Spacer(Modifier.width(12.dp))
            TextButton(onClick = { onAction(); onDismiss() }) { Text(alert.actionLabel) }
        }
    }
}
