package com.quizmaker.android.ui.auth

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.quizmaker.android.R
import com.quizmaker.android.core.theme.BorderGray
import com.quizmaker.android.core.theme.BrandIndigo
import com.quizmaker.android.core.theme.PoppinsFamily
import com.quizmaker.android.core.theme.SurfaceWhite
import com.quizmaker.android.core.theme.TextPrimary
import com.quizmaker.android.core.theme.TextSecondary
import com.quizmaker.android.ui.common.ErrorBanner
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginScreen(
    onNavigateToForgotPassword: () -> Unit,
    viewModel: AuthViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    fun onGoogleSignInClick() {
        scope.launch {
            viewModel.onGoogleSignInStarted()
            launchGoogleSignIn(
                context = context,
                onIdToken = viewModel::signInWithGoogle,
                onError = viewModel::onGoogleSignInError
            )
            viewModel.onGoogleSignInPickerFinished()
        }
    }

    val (title, icon) = when (uiState.step) {
        AuthStep.EMAIL -> "Welcome to YunoLMS" to Icons.Default.School
        AuthStep.SIGN_IN -> "Welcome back" to Icons.Default.Lock
        AuthStep.SIGN_UP -> if (uiState.signUpSucceeded) "Check your inbox" to Icons.Default.MarkEmailRead
            else "Create your account" to Icons.Default.PersonAdd
    }
    AuthLayout(title, icon, step = if (uiState.step == AuthStep.SIGN_UP) 1 else null) {
        uiState.errorMessage?.let { message ->
            ErrorBanner(message = message, onDismiss = viewModel::clearError)
            Spacer(Modifier.height(16.dp))
        }

        AnimatedContent(
            targetState = uiState.step,
            transitionSpec = {
                val forward = targetState != AuthStep.EMAIL
                (fadeIn(tween(200)) + slideInHorizontally(tween(220)) { if (forward) it / 6 else -it / 6 })
                    .togetherWith(fadeOut(tween(110)) + slideOutHorizontally(tween(180)) { if (forward) -it / 6 else it / 6 })
            },
            label = "auth-step"
        ) { step ->
            when (step) {
                AuthStep.EMAIL -> EmailStep(
                    initialEmail = uiState.email,
                    isChecking = uiState.isCheckingEmail,
                    isGoogleLoading = uiState.isGooglePickerLoading || uiState.isGoogleLoading,
                    onContinue = viewModel::continueWithEmail,
                    onGoogleSignIn = ::onGoogleSignInClick
                )
                AuthStep.SIGN_IN -> SignInStep(
                    email = uiState.email,
                    isLoading = uiState.isLoading,
                    onChangeEmail = viewModel::changeEmail,
                    onForgotPassword = onNavigateToForgotPassword,
                    onSignIn = viewModel::signIn
                )
                AuthStep.SIGN_UP -> SignUpStep(
                    email = uiState.email,
                    isLoading = uiState.isLoading,
                    succeeded = uiState.signUpSucceeded,
                    onChangeEmail = viewModel::changeEmail,
                    onCreateAccount = viewModel::signUp
                )
            }
        }
    }
}

@Composable
private fun EmailStep(
    initialEmail: String,
    isChecking: Boolean,
    isGoogleLoading: Boolean,
    onContinue: (String) -> Unit,
    onGoogleSignIn: () -> Unit
) {
    var email by rememberSaveable { mutableStateOf(initialEmail) }

    Column {
        Text("Get started", color = TextPrimary, fontFamily = PoppinsFamily, fontWeight = FontWeight.Bold, fontSize = 21.sp)
        Text("Use your email to sign in or create an account.", Modifier.padding(top = 4.dp, bottom = 20.dp),
            color = TextSecondary, fontSize = 14.sp, lineHeight = 20.sp)
        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("Email address") },
            leadingIcon = { Icon(Icons.Default.Email, null) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { if (!isChecking && !isGoogleLoading) onContinue(email) }),
            shape = RoundedCornerShape(14.dp),
            colors = authFieldColors(),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(24.dp))

        AuthButton(
            text = "Continue",
            onClick = { onContinue(email) },
            loading = isChecking,
            enabled = !isGoogleLoading,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(20.dp))
        OrDivider()
        Spacer(Modifier.height(20.dp))

        GoogleSignInButton(loading = isGoogleLoading, onClick = onGoogleSignIn, enabled = !isChecking)
    }
}

@Composable
private fun OrDivider() {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        HorizontalDivider(color = BorderGray, modifier = Modifier.weight(1f))
        Text("OR", color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 12.dp))
        HorizontalDivider(color = BorderGray, modifier = Modifier.weight(1f))
    }
}

/** Not Firebase — Android's native Credential Manager account picker, see GoogleAuth.kt. */
@Composable
private fun GoogleSignInButton(loading: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceWhite)
            .border(1.dp, BorderGray, RoundedCornerShape(14.dp))
            .clickable(enabled = enabled && !loading, onClick = onClick).padding(10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (loading) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = BrandIndigo, strokeWidth = 2.dp)
        } else {
            Image(
                painter = painterResource(R.drawable.ic_google_logo),
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text("Continue with Google", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
        }
    }
}

@Composable
private fun SignInStep(
    email: String,
    isLoading: Boolean,
    onChangeEmail: () -> Unit,
    onForgotPassword: () -> Unit,
    onSignIn: (String) -> Unit
) {
    var password by remember { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    Column {
        Text("Sign in with your password", color = TextPrimary, fontFamily = PoppinsFamily, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
        Spacer(Modifier.height(14.dp))
        EmailChip(email = email, onChangeEmail = onChangeEmail)
        Spacer(Modifier.height(20.dp))

        AuthPassword(password, { password = it }, Modifier.focusRequester(focusRequester),
            onDone = { if (!isLoading) onSignIn(password) })
        Spacer(Modifier.height(6.dp))
        TextButton(onClick = onForgotPassword, modifier = Modifier.align(Alignment.End)) {
            Text("Forgot password?", color = MaterialTheme.colorScheme.primary, fontSize = 14.sp)
        }

        Spacer(Modifier.height(14.dp))
        AuthButton(
            text = "Sign In",
            onClick = { onSignIn(password) },
            loading = isLoading,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun SignUpStep(
    email: String,
    isLoading: Boolean,
    succeeded: Boolean,
    onChangeEmail: () -> Unit,
    onCreateAccount: (name: String, password: String) -> Unit
) {
    if (succeeded) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                "We've sent a confirmation link to $email. Verify your email, then come back and sign in.",
                color = TextSecondary,
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(24.dp))
            AuthButton(text = "Back to sign in", onClick = onChangeEmail, modifier = Modifier.fillMaxWidth())
        }
        return
    }

    var name by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    Column {
        Text("Account details", color = TextPrimary, fontFamily = PoppinsFamily, fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
        Spacer(Modifier.height(12.dp))
        EmailChip(email = email, onChangeEmail = onChangeEmail)
        Spacer(Modifier.height(20.dp))

        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Full name") },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            singleLine = true,
            leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
            shape = RoundedCornerShape(14.dp),
            colors = authFieldColors(),
            modifier = Modifier.fillMaxWidth().focusRequester(focusRequester)
        )
        Spacer(Modifier.height(12.dp))
        AuthPassword(password, { password = it }, creating = true,
            onDone = { if (!isLoading) onCreateAccount(name, password) })
        Spacer(Modifier.height(20.dp))

        AuthButton(
            text = "Create Account",
            onClick = { onCreateAccount(name, password) },
            loading = isLoading,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun EmailChip(email: String, onChangeEmail: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
        .background(BrandIndigo.copy(alpha = .09f)).padding(start = 12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Default.Email, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
        Text(email, Modifier.weight(1f).padding(start = 8.dp), color = TextPrimary,
            fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        TextButton(onClick = onChangeEmail) { Text("Change") }
    }
}

@Composable
private fun AuthPassword(password: String, update: (String) -> Unit, modifier: Modifier = Modifier,
    creating: Boolean = false, onDone: () -> Unit) {
    var visible by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = password,
        onValueChange = update,
        label = { Text(if (creating) "Create a password" else "Password") },
        supportingText = if (creating) { { Text("At least 6 characters") } } else null,
        singleLine = true,
        leadingIcon = { Icon(Icons.Default.Lock, null) },
        trailingIcon = {
            IconButton({ visible = !visible }) {
                Icon(if (visible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                    if (visible) "Hide password" else "Show password")
            }
        },
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        shape = RoundedCornerShape(14.dp),
        colors = authFieldColors(),
        modifier = modifier.fillMaxWidth()
    )
}
