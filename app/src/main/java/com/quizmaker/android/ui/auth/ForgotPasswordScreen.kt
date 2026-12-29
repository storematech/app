package com.quizmaker.android.ui.auth

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.quizmaker.android.core.theme.TextSecondary
import com.quizmaker.android.ui.common.ErrorBanner

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ForgotPasswordScreen(
    onNavigateBack: () -> Unit,
    viewModel: AuthViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    var email by remember { mutableStateOf("") }

    AuthLayout(
        title = if (uiState.resetEmailSent) "Check your inbox" else "Reset password",
        icon = if (uiState.resetEmailSent) Icons.Default.MarkEmailRead else Icons.Default.LockReset,
        back = onNavigateBack
    ) {
        if (uiState.resetEmailSent) {
            Text(
                "If an account exists for that email, we've sent a link to reset your password.",
                color = TextSecondary,
                fontSize = 14.sp,
                textAlign = TextAlign.Start
            )
            Spacer(Modifier.height(24.dp))
            AuthButton(text = "Back to sign in", onClick = onNavigateBack, modifier = Modifier.fillMaxWidth())
        } else {
            Text(
                "Enter the email you signed up with and we'll send you a reset link.",
                color = TextSecondary,
                fontSize = 14.sp,
                textAlign = TextAlign.Start
            )
            Spacer(Modifier.height(24.dp))

            uiState.errorMessage?.let {
                ErrorBanner(message = it, onDismiss = viewModel::clearError)
                Spacer(Modifier.height(16.dp))
            }

            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text("Email") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Done),
                shape = RoundedCornerShape(14.dp),
                colors = authFieldColors(),
                leadingIcon = { Icon(Icons.Default.Email, null) },
                keyboardActions = KeyboardActions(onDone = { if (!uiState.isLoading) viewModel.resetPassword(email) }),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(24.dp))
            AuthButton(
                text = "Send reset link",
                onClick = { viewModel.resetPassword(email) },
                loading = uiState.isLoading,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
