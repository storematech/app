package com.quizmaker.android.ui.tools

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quizmaker.android.core.theme.*
import com.quizmaker.android.data.model.FEEDBACK_FORM_TEMPLATES
import com.quizmaker.android.data.model.FeedbackFormTemplate
import com.quizmaker.android.data.model.ONBOARDING_FORM_TEMPLATES
import com.quizmaker.android.data.model.OnboardingFormTemplate
import com.quizmaker.android.data.model.POLL_TEMPLATES
import com.quizmaker.android.data.model.PollTemplate
import com.quizmaker.android.data.model.RSVP_EVENT_TEMPLATES
import com.quizmaker.android.data.model.RsvpEventTemplate
import com.quizmaker.android.data.model.VOTING_TEMPLATES
import com.quizmaker.android.data.model.VotingTemplate
import com.quizmaker.android.ui.common.*

/** Selecting a template opens the corresponding creation sheet. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolsScreen(
    onNavigateBack: () -> Unit,
    onOpenOnboardingForms: () -> Unit,
    onOpenFeedbackForms: () -> Unit,
    onOpenPolls: () -> Unit,
    onOpenVoting: () -> Unit,
    onOpenRsvpEvents: () -> Unit,
    onSelectOnboardingTemplate: (OnboardingFormTemplate) -> Unit,
    onSelectFeedbackTemplate: (FeedbackFormTemplate) -> Unit,
    onSelectPollTemplate: (PollTemplate) -> Unit,
    onSelectVotingTemplate: (VotingTemplate) -> Unit,
    onSelectRsvpTemplate: (RsvpEventTemplate) -> Unit
) {
    var templates by rememberSaveable { mutableStateOf(false) }
    val toolsScroll = androidx.compose.foundation.lazy.rememberLazyListState()
    val templatesScroll = androidx.compose.foundation.lazy.rememberLazyListState()
    Scaffold(
        containerColor = AppBackground,
        contentWindowInsets = WindowInsets.systemBars.only(WindowInsetsSides.Top),
        topBar = {
            FeatureBar("Tools", onNavigateBack)
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            PrimaryTabRow(selectedTabIndex = if (templates) 1 else 0, containerColor = AppBackground) {
                Tab(!templates, onClick = { templates = false }, text = { Text("My tools") })
                Tab(templates, onClick = { templates = true }, text = { Text("Templates") })
            }
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val cardWidth = templateRowCardWidth(maxWidth - 40.dp, horizontalPadding = 0.dp)
                LazyColumn(
                    state = if (templates) templatesScroll else toolsScroll,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (!templates) {
                        item {
                            FeatureSummary("Classroom tools", "Collect learner details, feedback and votes.", Icons.Default.Widgets)
                        }
                        item {
                            ToolMenuRow(
                                icon = Icons.Default.Assignment,
                                title = "Onboarding Form",
                                subtitle = "Collect new-learner details with a shareable form",
                                onClick = onOpenOnboardingForms
                            )
                        }
                        item {
                            ToolMenuRow(
                                icon = Icons.Default.ChatBubbleOutline,
                                title = "Feedback Form",
                                subtitle = "Gather feedback after a session or course",
                                onClick = onOpenFeedbackForms
                            )
                        }
                        item {
                            ToolMenuRow(
                                icon = Icons.Default.BarChart,
                                title = "Poll",
                                subtitle = "Quick single-question polls",
                                onClick = onOpenPolls
                            )
                        }
                        item {
                            ToolMenuRow(
                                icon = Icons.Default.CheckCircle,
                                title = "Voting",
                                subtitle = "Let learners vote on class decisions",
                                onClick = onOpenVoting
                            )
                        }
                        item {
                            ToolMenuRow(
                                icon = Icons.Default.CalendarToday,
                                title = "RSVP and Events",
                                subtitle = "Collect RSVPs for an event",
                                onClick = onOpenRsvpEvents
                            )
                        }
                    } else {
                        item {
                            FeatureSummary("Start with a template", "Choose a template to open it in the editor.", Icons.Default.Dashboard)
                        }
                        item {
                            TemplateSection(
                                "Onboarding Forms", ONBOARDING_FORM_TEMPLATES, { it.icon }, { it.label }, { it.summary },
                                cardWidth, horizontalPadding = 0.dp, onSelect = onSelectOnboardingTemplate
                            )
                        }
                        item { Spacer(Modifier.height(6.dp)) }
                        item {
                            TemplateSection(
                                "Feedback Forms", FEEDBACK_FORM_TEMPLATES, { it.icon }, { it.label }, { it.summary },
                                cardWidth, horizontalPadding = 0.dp, onSelect = onSelectFeedbackTemplate
                            )
                        }
                        item { Spacer(Modifier.height(6.dp)) }
                        item {
                            TemplateSection(
                                "Polls", POLL_TEMPLATES, { it.icon }, { it.label }, { it.summary },
                                cardWidth, horizontalPadding = 0.dp, onSelect = onSelectPollTemplate
                            )
                        }
                        item { Spacer(Modifier.height(6.dp)) }
                        item {
                            TemplateSection(
                                "Voting", VOTING_TEMPLATES, { it.icon }, { it.label }, { it.summary },
                                cardWidth, horizontalPadding = 0.dp, onSelect = onSelectVotingTemplate
                            )
                        }
                        item { Spacer(Modifier.height(6.dp)) }
                        item {
                            TemplateSection(
                                "RSVP and Events", RSVP_EVENT_TEMPLATES, { it.icon }, { it.label }, { it.summary },
                                cardWidth, horizontalPadding = 0.dp, onSelect = onSelectRsvpTemplate
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolMenuRow(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .elevatedSurface(shape = RoundedCornerShape(18.dp), elevation = 3.dp)
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FeatureIcon(icon)
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = TextPrimary)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, color = TextSecondary, fontSize = 14.sp)
        }
        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = TextSecondary)
    }
}
