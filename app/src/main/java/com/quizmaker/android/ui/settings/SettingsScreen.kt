package com.quizmaker.android.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.quizmaker.android.core.prefs.AppThemeMode
import com.quizmaker.android.core.theme.*
import com.quizmaker.android.ui.common.*
import com.quizmaker.android.ui.more.ThemeViewModel

/**
 * More → Settings — Theme sits at the top (moved here from More's own row so account-level
 * settings live in one place), then Report Design below. Its own screen (rather than folding
 * straight into More) since more account-level settings are expected to land here later.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onNavigateBack: () -> Unit,
    onOpenReportDesign: () -> Unit,
    themeViewModel: ThemeViewModel = hiltViewModel()
) {
    val themeMode by themeViewModel.themeMode.collectAsState()
    val context = LocalContext.current
    val feedback = remember(context) { context.interactionFeedbackPreferences() }
    var hapticsEnabled by remember(feedback) { mutableStateOf(feedback.getBoolean(HAPTIC_FEEDBACK, true)) }
    var soundsEnabled by remember(feedback) { mutableStateOf(feedback.getBoolean(COMPLETION_SOUNDS, false)) }

    Scaffold(
        containerColor = AppBackground,
        topBar = {
            FeatureBar("Settings", onNavigateBack)
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(20.dp)) {
            FeatureSection("Appearance")
            Text("Choose a theme for this device.", color = TextSecondary, fontSize = 14.sp)
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppThemeMode.entries.forEach { mode ->
                    val selected = themeMode == mode
                    Surface(modifier = Modifier.weight(1f).selectable(selected, role = Role.RadioButton,
                        onClick = { themeViewModel.setThemeMode(mode) }),
                        shape = RoundedCornerShape(16.dp), color = SurfaceWhite,
                        border = androidx.compose.foundation.BorderStroke(if (selected) 2.dp else 1.dp,
                            if (selected) MaterialTheme.colorScheme.primary else BorderGray)) {
                        Column(Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            ThemePreview(mode)
                            Text(if (mode == AppThemeMode.SYSTEM) "System" else mode.label(),
                                Modifier.padding(vertical = 6.dp), fontSize = 14.sp, color = TextPrimary, fontWeight = FontWeight.SemiBold)
                            RadioButton(selected, onClick = null)
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            FeatureSection("Reports")
            Row(Modifier.fillMaxWidth().elevatedSurface(elevation = 3.dp).clickable(onClick = onOpenReportDesign)
                .padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                FeatureIcon(Icons.AutoMirrored.Filled.Article)
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text("Report design", color = TextPrimary, fontWeight = FontWeight.SemiBold)
                    Text("Customize how your reports look", color = TextSecondary, fontSize = 13.sp)
                }
                Icon(Icons.Default.ChevronRight, null, tint = TextSecondary)
            }
            Spacer(Modifier.height(14.dp))
            FeatureSection("Sound and touch")
            Column(Modifier.fillMaxWidth().elevatedSurface(elevation = 3.dp)) {
                FeedbackToggle(Icons.Default.Vibration, "Haptic feedback", "Gentle vibration for key actions", hapticsEnabled) {
                    hapticsEnabled = it
                    feedback.edit().putBoolean(HAPTIC_FEEDBACK, it).apply()
                }
                HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                FeedbackToggle(Icons.Default.VolumeUp, "Completion sounds", "Play a short sound when an action succeeds", soundsEnabled) {
                    soundsEnabled = it
                    feedback.edit().putBoolean(COMPLETION_SOUNDS, it).apply()
                }
            }
        }
    }
}

@Composable
private fun FeedbackToggle(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().toggleable(checked, role = Role.Switch, onValueChange = onCheckedChange).padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        FeatureIcon(icon)
        Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
            Text(title, color = TextPrimary, fontWeight = FontWeight.Medium, fontSize = 16.sp)
            Text(subtitle, color = TextSecondary, fontSize = 13.sp)
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}

private fun AppThemeMode.label(): String = when (this) {
    AppThemeMode.LIGHT -> "Light"
    AppThemeMode.DARK -> "Dark"
    AppThemeMode.SYSTEM -> "System default"
}

@Composable
private fun ThemePreview(mode: AppThemeMode) {
    val dark = Color(0xFF162439)
    val light = Color(0xFFE9F0FF)
    Row(Modifier.fillMaxWidth().height(64.dp).clip(RoundedCornerShape(10.dp))) {
        val halves = when (mode) {
            AppThemeMode.LIGHT -> listOf(light)
            AppThemeMode.DARK -> listOf(dark)
            AppThemeMode.SYSTEM -> listOf(light, dark)
        }
        halves.forEach { background ->
            Column(Modifier.weight(1f).fillMaxHeight().background(background).padding(6.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(Modifier.fillMaxWidth().height(19.dp).background(BrandIndigo, RoundedCornerShape(5.dp)))
                repeat(2) {
                    Box(Modifier.fillMaxWidth().height(10.dp).background(
                        if (background == light) Color.White else Color(0xFF415371), RoundedCornerShape(3.dp)))
                }
            }
        }
    }
}
