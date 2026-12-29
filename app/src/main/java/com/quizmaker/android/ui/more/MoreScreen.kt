package com.quizmaker.android.ui.more

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.CardMembership
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.quizmaker.android.BuildConfig
import com.quizmaker.android.R
import com.quizmaker.android.core.theme.AppBackground
import com.quizmaker.android.core.theme.BorderGray
import com.quizmaker.android.core.theme.BrandIndigo
import com.quizmaker.android.core.theme.BrandIndigoLight
import com.quizmaker.android.core.theme.ErrorRed
import com.quizmaker.android.core.theme.PoppinsFamily
import com.quizmaker.android.core.theme.SaleRedStart
import com.quizmaker.android.core.theme.StatAmberBg
import com.quizmaker.android.core.theme.StatAmberIcon
import com.quizmaker.android.core.theme.StatGreenBg
import com.quizmaker.android.core.theme.StatGreenIcon
import com.quizmaker.android.core.theme.StatPurpleBg
import com.quizmaker.android.core.theme.StatPurpleIcon
import com.quizmaker.android.core.theme.StatRedBg
import com.quizmaker.android.core.theme.StatRedIcon
import com.quizmaker.android.core.theme.SurfaceWhite
import com.quizmaker.android.core.theme.TextPrimary
import com.quizmaker.android.core.theme.TextSecondary
import com.quizmaker.android.ui.aiquiz.PaperPlane
import com.quizmaker.android.ui.common.DesktopBanner
import com.quizmaker.android.ui.common.PremiumActiveBanner
import com.quizmaker.android.ui.common.PremiumBanner
import com.quizmaker.android.ui.common.SaleDayMoreBanner

private enum class BottomBannerState { PREMIUM_ACTIVE, SALE_DAY, UPSELL }

@Composable
fun MoreScreen(
    onOpenProfile: () -> Unit,
    onOpenResponses: () -> Unit,
    onOpenReportedQuestions: () -> Unit,
    onOpenPricing: () -> Unit,
    onOpenFaq: () -> Unit,
    onOpenImportQuestions: () -> Unit,
    onOpenRevision: () -> Unit,
    onOpenClasses: () -> Unit,
    onOpenLearners: () -> Unit,
    onOpenTools: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenCertificateDesigner: () -> Unit,
    viewModel: MoreViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    var query by rememberSaveable { mutableStateOf("") }
    val focus = LocalFocusManager.current
    val normalScroll = rememberScrollState()
    val searchScroll = rememberScrollState()
    fun clearSearch() {
        query = ""
        focus.clearFocus()
    }
    BackHandler(enabled = query.isNotEmpty()) { clearSearch() }

    val teaching = listOf(
        Destination("Classes", Icons.Default.School, onOpenClasses, artwork = R.drawable.ic_quick_classes),
        Destination("Learners", Icons.Default.Group, onOpenLearners, keywords = "students roster"),
        Destination("Responses", Icons.Default.ChatBubbleOutline, onOpenResponses, keywords = "submissions results"),
        Destination("Tools", Icons.Default.Dashboard, onOpenTools)
    )
    val assessments = listOf(
        Destination("Revision", Icons.AutoMirrored.Filled.MenuBook, onOpenRevision, background = StatPurpleBg, tint = StatPurpleIcon),
        Destination("Import questions", Icons.Default.FileDownload, onOpenImportQuestions, keywords = "upload"),
        Destination("Certificate design", Icons.Default.CardMembership, onOpenCertificateDesigner,
            artwork = R.drawable.ic_quick_certificate),
        Destination("Reported questions", Icons.Default.Flag, onOpenReportedQuestions, background = StatRedBg, tint = StatRedIcon)
    )
    val account = listOf(
        Destination("Plans", Icons.Default.CreditCard, onOpenPricing, keywords = "premium subscription pricing",
            background = StatAmberBg, tint = StatAmberIcon, badge = uiState.activeSale?.let { "SALE DAY" }),
        Destination("Settings", Icons.Default.Settings, onOpenSettings, keywords = "preferences theme")
    )
    val support = listOf(
        Destination("Contact support", Icons.Default.SupportAgent, { openUrl(context, "https://wa.me/916364893005") },
            keywords = "help whatsapp", background = StatGreenBg, tint = StatGreenIcon, external = true),
        Destination("FAQ & documentation", Icons.AutoMirrored.Filled.HelpOutline, onOpenFaq, keywords = "help guide")
    )
    val legal = listOf(
        Destination("Privacy policy", Icons.Default.PrivacyTip,
            { openUrl(context, "https://yunolms.com/privacy-policy") }, external = true),
        Destination("Terms & conditions", Icons.Default.Gavel,
            { openUrl(context, "https://yunolms.com/terms-and-conditions") }, external = true)
    )
    val profile = Destination("My profile", Icons.Default.Person, onOpenProfile, keywords = "account")
    Column(Modifier.fillMaxSize().background(AppBackground).windowInsetsPadding(WindowInsets.statusBars).imePadding()) {
        Column(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(BrandIndigoLight, AppBackground)))
            .padding(horizontal = 17.dp, vertical = 12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("More", Modifier.weight(1f), color = TextPrimary, fontFamily = PoppinsFamily,
                    fontWeight = FontWeight.Bold, fontSize = 25.sp)
                IconButton(onClick = onOpenSettings) {
                    Icon(Icons.Default.Settings, "Settings", Modifier.background(SurfaceWhite, RoundedCornerShape(12.dp))
                        .padding(9.dp), tint = TextPrimary)
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                placeholder = { Text("Search tools and settings", fontSize = 14.sp) },
                leadingIcon = { Icon(Icons.Default.Search, null) },
                trailingIcon = if (query.isEmpty()) null else {
                    { IconButton(onClick = ::clearSearch) { Icon(Icons.Default.Close, "Clear search") } }
                },
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedContainerColor = SurfaceWhite,
                    focusedContainerColor = SurfaceWhite,
                    unfocusedBorderColor = BorderGray,
                    focusedBorderColor = BrandIndigo
                )
            )
        }
        val term = query.trim()
        Column(Modifier.weight(1f).fillMaxWidth()
            .verticalScroll(if (term.isEmpty()) normalScroll else searchScroll)
            .padding(horizontal = 17.dp)) {
            if (term.isNotEmpty()) {
                LaunchedEffect(term) { searchScroll.scrollTo(0) }
                val results = (teaching + assessments + profile + account + support + legal)
                    .filter { it.label.contains(term, true) || it.keywords.contains(term, true) }
                if (results.isEmpty()) {
                    Text("No matches. Try “classes” or “plans”.", Modifier.padding(vertical = 20.dp), color = TextSecondary)
                } else {
                    DestinationGroup("Search results", results)
                }
                Spacer(Modifier.height(24.dp))
            } else {
                ProfileCard(uiState, onOpenProfile)
                GroupTitle("Teaching")
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val columns = if (maxWidth < 320.dp || LocalDensity.current.fontScale > 1.2f) 2 else 4
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        teaching.chunked(columns).forEach { row ->
                            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                row.forEach { item ->
                                    Column(Modifier.weight(1f).fillMaxHeight().menuSurface(14)
                                        .clickable(onClick = item.open).padding(horizontal = 2.dp, vertical = 13.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        DestinationIcon(item, Modifier.size(30.dp))
                                        Text(item.label, color = TextPrimary, fontSize = 11.sp, lineHeight = 15.sp,
                                            fontWeight = FontWeight.Medium, textAlign = TextAlign.Center)
                                    }
                                }
                            }
                        }
                    }
                }
                DestinationGroup("Assessment tools", assessments)
                DestinationGroup("Account", account)
                Spacer(Modifier.height(16.dp))
                PlanBanner(uiState, onOpenPricing)
                DestinationGroup("Help & support", support)
                DestinationGroup("Legal", legal)
                Spacer(Modifier.height(20.dp))
                DesktopBanner()
                Spacer(Modifier.height(24.dp))
                AppFooter()
                Spacer(Modifier.height(28.dp))
            }
        }
    }
}

private data class Destination(
    val label: String,
    val icon: ImageVector,
    val open: () -> Unit,
    val keywords: String = "",
    val artwork: Int? = null,
    val tint: Color = BrandIndigo,
    val background: Color? = null,
    val badge: String? = null,
    val external: Boolean = false
)

@Composable
private fun Modifier.menuSurface(radius: Int): Modifier {
    val shape = RoundedCornerShape(radius.dp)
    return clip(shape).background(SurfaceWhite).border(1.dp, BorderGray, shape)
}

@Composable
private fun DestinationIcon(item: Destination, modifier: Modifier) {
    if (item.artwork != null) Image(painterResource(item.artwork), null, modifier)
    else Icon(item.icon, null, modifier, tint = item.tint)
}

@Composable
private fun GroupTitle(title: String) {
    Text(title, Modifier.padding(top = 18.dp, bottom = 10.dp), fontFamily = PoppinsFamily,
        fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
}

@Composable
private fun DestinationGroup(title: String, items: List<Destination>) {
    GroupTitle(title)
    Column(Modifier.fillMaxWidth().menuSurface(17)) {
        items.forEachIndexed { index, item ->
            if (index != 0) HorizontalDivider(Modifier.padding(horizontal = 13.dp), color = BorderGray)
            Row(Modifier.fillMaxWidth().clickable(onClick = item.open).padding(horizontal = 13.dp, vertical = 11.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(35.dp).background(item.background ?: BrandIndigoLight, RoundedCornerShape(11.dp)),
                    contentAlignment = Alignment.Center) {
                    DestinationIcon(item, Modifier.size(20.dp))
                }
                Text(item.label, Modifier.weight(1f), fontSize = 14.sp, color = TextPrimary, fontWeight = FontWeight.Medium)
                item.badge?.let {
                    Text(it, Modifier.background(SaleRedStart, RoundedCornerShape(6.dp)).padding(5.dp),
                        color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
                Icon(if (item.external) Icons.Default.OpenInNew else Icons.Default.ChevronRight,
                    if (item.external) "Opens another app" else null, Modifier.size(18.dp), tint = TextSecondary)
            }
        }
    }
}

@Composable
private fun ProfileCard(state: MoreUiState, onOpen: () -> Unit) {
    val initials = state.name.trim().split(" ").filter { it.isNotBlank() }.take(2)
        .joinToString("") { it.take(1) }.ifBlank { state.email.take(1) }.uppercase()
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
        .background(Brush.linearGradient(listOf(Color(0xFF163DBA), BrandIndigo, Color(0xFF397AEB))))
        .clickable(onClick = onOpen).padding(16.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(46.dp).background(Color.White, CircleShape), contentAlignment = Alignment.Center) {
                if (initials.isEmpty()) Icon(Icons.Default.Person, null, tint = BrandIndigo)
                else Text(initials, fontSize = 16.sp, color = BrandIndigo, fontWeight = FontWeight.Bold)
            }
            Column(Modifier.weight(1f)) {
                Text(state.name.ifBlank { "Your account" }, color = Color.White, fontWeight = FontWeight.Bold,
                    fontSize = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (state.email.isNotBlank()) Text(state.email, fontSize = 12.sp, color = Color.White,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            PaperPlane(Modifier.width(73.dp).height(54.dp), onBlue = true)
        }
        HorizontalDivider(Modifier.padding(vertical = 12.dp), color = Color.White.copy(alpha = .25f))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (state.isPremium) {
                Icon(Icons.Default.WorkspacePremium, null, Modifier.size(18.dp), tint = Color(0xFFFFE69F))
                Text("Premium active", Modifier.weight(1f).padding(start = 6.dp),
                    fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = Color(0xFFFFE69F))
            } else Spacer(Modifier.weight(1f))
            Text("My profile", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Icon(Icons.Default.ChevronRight, null, Modifier.size(18.dp), tint = Color.White)
        }
    }
}

@Composable
private fun PlanBanner(uiState: MoreUiState, onOpenPricing: () -> Unit) {
    val bannerState = when {
        uiState.isLoading -> null
        uiState.isPremium -> BottomBannerState.PREMIUM_ACTIVE
        uiState.activeSale != null -> BottomBannerState.SALE_DAY
        else -> BottomBannerState.UPSELL
    }
    Crossfade(targetState = bannerState, animationSpec = tween(220), label = "premium-banner") { state ->
        when (state) {
            BottomBannerState.PREMIUM_ACTIVE -> PremiumActiveBanner(onClick = onOpenPricing)
            BottomBannerState.SALE_DAY -> SaleDayMoreBanner(
                saleName = uiState.activeSale?.name.orEmpty(),
                discountPercent = uiState.activeSale?.discountPercent ?: 0,
                onClick = onOpenPricing
            )
            BottomBannerState.UPSELL -> PremiumBanner(onClick = onOpenPricing)
            null -> Spacer(Modifier.height(0.dp))
        }
    }

}

@Composable
private fun AppFooter() {
    val context = LocalContext.current
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("YunoLMS", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            SocialIconButton(
                painter = painterResource(R.drawable.ic_instagram),
                contentDescription = "Instagram",
                onClick = { openUrl(context, "https://www.instagram.com/yunolms/") }
            )
            SocialIconButton(
                painter = painterResource(R.drawable.ic_youtube),
                contentDescription = "YouTube",
                onClick = { openUrl(context, "https://www.youtube.com/@YunoLMS") }
            )
            SocialIconButton(
                painter = painterResource(R.drawable.ic_whatsapp),
                contentDescription = "WhatsApp",
                onClick = { openUrl(context, "https://wa.me/916364893005") }
            )
            SocialIconButton(
                icon = Icons.Default.Public,
                contentDescription = "Website",
                onClick = { openInChrome(context, "https://yunolms.com") }
            )
        }
        Spacer(Modifier.height(18.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Made with", color = TextSecondary, fontSize = 12.sp)
            Spacer(Modifier.width(4.dp))
            Icon(Icons.Default.Favorite, contentDescription = null, tint = ErrorRed, modifier = Modifier.size(13.dp))
            Spacer(Modifier.width(4.dp))
            Text("for Educators", color = TextSecondary, fontSize = 12.sp)
        }
        Spacer(Modifier.height(4.dp))
        Text("v${BuildConfig.VERSION_NAME}", color = TextSecondary.copy(alpha = 0.6f), fontSize = 10.sp)
    }
}

@Composable
private fun SocialIconButton(
    contentDescription: String,
    onClick: () -> Unit,
    painter: androidx.compose.ui.graphics.painter.Painter? = null,
    icon: ImageVector? = null
) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(BorderGray)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (painter != null) {
            Icon(painter = painter, contentDescription = contentDescription, tint = TextSecondary, modifier = Modifier.size(19.dp))
        } else if (icon != null) {
            Icon(icon, contentDescription = contentDescription, tint = TextSecondary, modifier = Modifier.size(20.dp))
        }
    }
}

private fun openUrl(context: android.content.Context, url: String) {
    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
}

/** Forces Chrome specifically (per request) for the website link, falling back to whatever
 *  handles it if Chrome isn't installed. */
private fun openInChrome(context: android.content.Context, url: String) {
    val chromeIntent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply { setPackage("com.android.chrome") }
    try {
        context.startActivity(chromeIntent)
    } catch (e: ActivityNotFoundException) {
        openUrl(context, url)
    }
}
