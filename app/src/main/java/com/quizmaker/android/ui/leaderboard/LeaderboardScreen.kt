package com.quizmaker.android.ui.leaderboard

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.quizmaker.android.core.theme.*
import com.quizmaker.android.data.model.LeaderboardEntry
import com.quizmaker.android.ui.common.*
import com.quizmaker.android.util.GenericCsvExporter
import com.quizmaker.android.util.LeaderboardPdfExporter
import kotlinx.coroutines.launch

private val GoldColor = Color(0xFFF5B700)
private val SilverColor = Color(0xFF94A3B8)
private val BronzeColor = Color(0xFFB45309)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LeaderboardScreen(
    onNavigateBack: () -> Unit,
    viewModel: LeaderboardViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    Scaffold(
        containerColor = AppBackground,
        topBar = {
            FeatureBar("Leaderboard", onNavigateBack) {
                IconButton(onClick = viewModel::refresh) {
                    Icon(Icons.Default.Refresh, contentDescription = "Refresh")
                }
                val data = uiState.data
                if (data != null && data.entries.isNotEmpty()) {
                    IconButton(onClick = {
                        scope.launch {
                            val branding = viewModel.getPdfBranding()
                            val intent = LeaderboardPdfExporter.export(context, data.quizTitle, data, branding)
                            context.startActivity(Intent.createChooser(intent, "Export leaderboard"))
                        }
                    }) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = "Export PDF", tint = PdfRed)
                    }
                    IconButton(onClick = {
                        val intent = GenericCsvExporter.export(
                            context = context,
                            fileName = "leaderboard.csv",
                            headers = listOf("Rank", "Name", "Email", "Score", "Points", "Time"),
                            rows = data.entries.map { leaderboardEntryRow(it, data.maxPoints) }
                        )
                        context.startActivity(Intent.createChooser(intent, "Export leaderboard (CSV)"))
                    }) {
                        CsvFileIcon(contentDescription = "Export CSV")
                    }
                }
            }
        }
    ) { padding ->
        LoadingCrossfade(
            isLoading = uiState.isLoading,
            modifier = Modifier.padding(padding),
            loadingContent = { ListScreenSkeleton(statTileCount = 3, rowCount = 6, rowLineWidths = listOf(150.dp, 200.dp)) }
        ) {
            when {
                uiState.errorMessage != null -> Box(Modifier.fillMaxSize().padding(16.dp)) {
                    ErrorBanner(message = uiState.errorMessage!!, onRetry = viewModel::refresh)
                }
                uiState.data != null -> {
                    val data = uiState.data!!
                    LazyColumn(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
                        item {
                            QuizReportHeader(data.quizTitle,
                                "Entries" to (data.totalAttempts.toString()),
                                "Avg Score" to ("${data.averageScore}%"),
                                "Top Score" to (data.entries.firstOrNull()?.let { "${percentFor(it, data.maxPoints)}%" } ?: "0%"))
                            Spacer(Modifier.height(12.dp))
                            if (data.entries.isNotEmpty()) FeatureSection("Rankings")
                        }

                        if (data.entries.isEmpty()) {
                            item {
                                EmptyState(
                                    icon = Icons.Default.EmojiEvents,
                                    title = "No completed attempts yet",
                                    subtitle = "Once people take this quiz, rankings will show up here."
                                )
                            }
                        } else {
                            items(data.entries, key = { it.rank }) { entry ->
                                LeaderboardRow(entry = entry, maxPoints = data.maxPoints)
                                Spacer(Modifier.height(10.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun percentFor(entry: LeaderboardEntry, maxPoints: Int): Int =
    if (maxPoints > 0) (entry.earnedPoints * 100 / maxPoints) else 0

private fun leaderboardEntryRow(entry: LeaderboardEntry, maxPoints: Int): List<String> = listOf(
    entry.rank.toString(),
    entry.userName,
    entry.userEmail,
    "${percentFor(entry, maxPoints)}%",
    "${entry.earnedPoints}/$maxPoints",
    formatTimeTaken(entry.timeTakenSeconds)
)

@Composable
private fun LeaderboardRow(entry: LeaderboardEntry, maxPoints: Int) {
    val percent = percentFor(entry, maxPoints)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .elevatedSurface(shape = RoundedCornerShape(18.dp), elevation = 3.dp)
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                RankBadge(rank = entry.rank)
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(entry.userName, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text(entry.userEmail, color = TextSecondary, fontSize = 13.sp)
                }
            }
            ScorePill(percent = percent)
        }
        Spacer(Modifier.height(12.dp))
        LinearProgressIndicator(progress = { (percent / 100f).coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth(), trackColor = BorderGray)
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Points: ${entry.earnedPoints}/$maxPoints", color = TextSecondary, fontSize = 13.sp)
            Text("Time: ${formatTimeTaken(entry.timeTakenSeconds)}", color = TextSecondary, fontSize = 13.sp)
        }
    }
}

@Composable
private fun RankBadge(rank: Int) {
    val accent = when (rank) {
        1 -> GoldColor
        2 -> SilverColor
        3 -> BronzeColor
        else -> MaterialTheme.colorScheme.primary
    }
    Column(Modifier.widthIn(min = 44.dp).background(accent.copy(alpha = .16f), RoundedCornerShape(14.dp))
        .padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (rank in 1..3) Icon(Icons.Default.EmojiEvents, null, tint = accent, modifier = Modifier.size(21.dp))
        Text("#$rank", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
    }
}

private fun formatTimeTaken(seconds: Int?): String =
    if (seconds == null) "—" else "${seconds / 60}m ${seconds % 60}s"
