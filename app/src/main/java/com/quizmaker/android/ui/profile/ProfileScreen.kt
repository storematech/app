package com.quizmaker.android.ui.profile

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.quizmaker.android.core.theme.*
import com.quizmaker.android.ui.common.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    onNavigateBack: () -> Unit,
    onOpenBusinessCard: () -> Unit,
    viewModel: ProfileViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val logoPickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val (bytes, contentType) = withContext(Dispatchers.IO) {
                val type = context.contentResolver.getType(uri) ?: "image/jpeg"
                val data = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                data to type
            }
            if (bytes != null) {
                viewModel.uploadLogo(bytes, contentType)
            }
        }
    }

    Scaffold(
        containerColor = AppBackground,
        topBar = {
            FeatureBar("Profile & settings", onNavigateBack)
        }
    ) { padding ->
        if (uiState.isLoading) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            FeatureSummary(uiState.name.ifBlank { "Your profile" }, uiState.email, Icons.Default.Person) {
                Button(onClick = onOpenBusinessCard, shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = BrandIndigoDark)) {
                    Icon(Icons.Default.Badge, null, Modifier.size(18.dp))
                    Text(" Business card")
                }
            }
            Spacer(Modifier.height(16.dp))
            uiState.errorMessage?.let {
                ErrorBanner(message = it)
                Spacer(Modifier.height(16.dp))
            }

            ProfilePanel("Personal details", Icons.Default.Person, initiallyOpen = true) {
                ProfileField("Full name", uiState.name, viewModel::onNameChange)
                ProfileField("Phone number", uiState.phoneNumber, viewModel::onPhoneNumberChange)
                ProfileField("Country", uiState.country, viewModel::onCountryChange)
                ProfileField("Address", uiState.address, viewModel::onAddressChange, lines = 2)
            }
            ProfilePanel("Business details", Icons.Default.Storefront) {
                ProfileField("Business name", uiState.businessName, viewModel::onBusinessNameChange)
                ProfileField("Website", uiState.website, viewModel::onWebsiteChange)
                ProfileField("Registration number", uiState.registrationNumber, viewModel::onRegistrationNumberChange)
                ProfileField("GST / Tax ID", uiState.gstNumber, viewModel::onGstNumberChange)
                ProfileField("Tagline", uiState.tagline, viewModel::onTaglineChange)
            }
            ProfilePanel("PDF letterhead", Icons.Default.PictureAsPdf) {
                Text("Shown on exported results, leaderboards and reports.", color = TextSecondary, fontSize = 14.sp)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .border(BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (uiState.businessLogoUrl != null) {
                            AsyncImage(
                                model = uiState.businessLogoUrl,
                                contentDescription = "Business logo",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize().padding(6.dp)
                            )
                        } else {
                            Icon(Icons.Default.Storefront, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Spacer(Modifier.width(16.dp))
                    Column {
                        OutlinedButton(
                            onClick = { logoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                            enabled = !uiState.isUploadingLogo
                        ) {
                            if (uiState.isUploadingLogo) {
                                CircularProgressIndicator(modifier = Modifier.height(16.dp), strokeWidth = 2.dp)
                            } else {
                                Text(if (uiState.businessLogoUrl != null) "Change logo" else "Upload logo")
                            }
                        }
                        if (uiState.businessLogoUrl != null) {
                            TextButton(onClick = viewModel::removeLogo, enabled = !uiState.isUploadingLogo) {
                                Text("Remove", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
                ProfileField("Letterhead phone", uiState.letterheadPhone, viewModel::onLetterheadPhoneChange)
                ProfileField("Letterhead email", uiState.letterheadEmail, viewModel::onLetterheadEmailChange)
            }
            Button(onClick = viewModel::saveProfile, enabled = !uiState.isSaving,
                shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                if (uiState.isSaving) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                else Text(if (uiState.saveSuccess) "Changes saved" else "Save changes")
            }
            Spacer(Modifier.height(22.dp))
            FeatureSection("Account security")
            ProfilePanel("Change password", Icons.Default.Lock) {
                uiState.passwordError?.let {
                    ErrorBanner(message = it)
                    Spacer(Modifier.height(8.dp))
                }
                if (uiState.passwordChangeSuccess) {
                    Text("Password updated!", color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(8.dp))
                }
                OutlinedTextField(
                    value = uiState.newPassword,
                    onValueChange = viewModel::onNewPasswordChange,
                    label = { Text("New password") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Password),
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = uiState.confirmPassword,
                    onValueChange = viewModel::onConfirmPasswordChange,
                    label = { Text("Confirm new password") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Password),
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = viewModel::changePassword,
                    enabled = !uiState.isChangingPassword,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (uiState.isChangingPassword) {
                        CircularProgressIndicator(modifier = Modifier.height(18.dp), strokeWidth = 2.dp)
                    } else {
                        Text("Update password")
                    }
                }
            }
            Surface(modifier = Modifier.fillMaxWidth(), color = SurfaceWhite, shape = RoundedCornerShape(18.dp)) {
                Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Signed in as ${uiState.email}", style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(12.dp))
                    OutlinedButton(onClick = viewModel::signOut, modifier = Modifier.fillMaxWidth()) {
                        Text("Sign out", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfilePanel(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector,
    initiallyOpen: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    var open by rememberSaveable { mutableStateOf(initiallyOpen) }
    Column(Modifier.fillMaxWidth().elevatedSurface(elevation = 3.dp)) {
        Row(Modifier.fillMaxWidth().clickable(onClickLabel = if (open) "Collapse" else "Expand") { open = !open }
            .padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            FeatureIcon(icon)
            Text(title, Modifier.weight(1f).padding(horizontal = 12.dp), color = TextPrimary, fontWeight = FontWeight.SemiBold)
            Icon(if (open) Icons.Default.ExpandLess else Icons.Default.ExpandMore, null, tint = TextSecondary)
        }
        if (open) Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
    Spacer(Modifier.height(12.dp))
}

@Composable
private fun ProfileField(label: String, value: String, change: (String) -> Unit, lines: Int = 1) {
    OutlinedTextField(value, change, Modifier.fillMaxWidth(), label = { Text(label) },
        shape = RoundedCornerShape(14.dp), singleLine = lines == 1, minLines = lines,
        colors = OutlinedTextFieldDefaults.colors(unfocusedBorderColor = BorderGray, unfocusedContainerColor = AppBackground))
}
