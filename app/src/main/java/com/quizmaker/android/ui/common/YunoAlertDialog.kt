package com.quizmaker.android.ui.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun YunoAlertDialog(
    onDismissRequest: () -> Unit,
    title: @Composable () -> Unit,
    text: @Composable () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)? = null,
    warning: Boolean = false,
    containerColor: Color = MaterialTheme.colorScheme.surface
) {
    val colors = MaterialTheme.colorScheme
    val accent = if (warning) colors.error else colors.primary
    BasicAlertDialog(onDismissRequest = onDismissRequest) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = containerColor,
            border = BorderStroke(1.dp, colors.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 22.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(Modifier.size(40.dp).background(accent.copy(alpha = .10f), RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center) {
                            Icon(if (warning) Icons.Outlined.ErrorOutline else Icons.Outlined.Info,
                                contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
                        }
                        Box(Modifier.semantics { heading() }) {
                            ProvideTextStyle(MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold), title)
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    CompositionLocalProvider(LocalContentColor provides colors.onSurfaceVariant) {
                        ProvideTextStyle(MaterialTheme.typography.bodyMedium, text)
                    }
                }
                HorizontalDivider(color = colors.outlineVariant)
                FlowRow(modifier = Modifier.fillMaxWidth().background(colors.surfaceContainer).padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
                    verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    dismissButton?.invoke()
                    MaterialTheme(colorScheme = colors.copy(primary = accent, onPrimary = if (warning) colors.onError else colors.onPrimary)) { confirmButton() }
                }
            }
        }
    }
}

@Composable
fun YunoAlertButton(
    onClick: () -> Unit,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit
) {
    Button(onClick = onClick, enabled = enabled, shape = RoundedCornerShape(12.dp), content = content)
}
