package com.quizmaker.android.ui.appintro

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.quizmaker.android.R
import com.quizmaker.android.core.theme.PoppinsFamily
import kotlinx.coroutines.launch
import java.io.IOException

private data class Slide(
    val feature: String, val headline: String, val emphasis: String, val description: String,
    val accent: Color, val landscape: Landscape
)

private val slides = listOf(
    Slide("AI IMPORT", "From paper\nto ", "quiz.",
        "Take a photo of a worksheet. YunoLMS turns it into questions you can review and edit.",
        Color(0xFF99EBFF), Landscape(0xFF82B5FF, 0xFFFFDAAD, 0xFF335CBC, 0xFF0B2768)),
    Slide("QUESTION BANK", "Start with\n", "1 lakh+ questions.",
        "Pick an exam in Full Test and choose the questions you want to include.",
        Color(0xFFDFD0FF), Landscape(0xFFA19BFF, 0xFFFFD2D9, 0xFF574DBE, 0xFF211E65)),
    Slide("OFFLINE EXAMS", "Your next paper,\n", "ready to print.",
        "Choose a topic and create a question paper to hand out in class.",
        Color(0xFFFFDA9A), Landscape(0xFFFFAE91, 0xFFFFEDB8, 0xFF985783, 0xFF391E55)),
    Slide("CLASSROOM", "Bring your class\n", "together.",
        "Welcome learners with a form, organise them into classes and collect feedback.",
        Color(0xFF93F6DA), Landscape(0xFF67D1CD, 0xFFFFF3B9, 0xFF14768B, 0xFF073958))
)

private val italic = FontFamily(Font(R.font.eb_garamond_italic, style = FontStyle.Italic))
private val navy = Color(0xFF112C62)

@Composable
fun AppIntroScreen(onFinished: () -> Unit, viewModel: AppIntroViewModel = hiltViewModel()) {
    val pager = rememberPagerState(pageCount = { slides.size })
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val page = pager.currentPage
    val last = page == slides.lastIndex
    var finished by remember { mutableStateOf(false) }

    fun finish(skipped: Boolean) {
        if (finished) return
        finished = true
        scope.launch {
            // The next navigation decision immediately reads this preference.
            try {
                viewModel.markIntroShown(skipped, page + 1, slides.size)
            } catch (_: IOException) {
                finished = false
                snackbar.showSnackbar("Couldn’t save your progress. Please try again.")
                return@launch
            }
            onFinished()
        }
    }
    fun move(target: Int) {
        if (!finished && !pager.isScrollInProgress && target in slides.indices) {
            scope.launch { pager.animateScrollToPage(target) }
        }
    }
    BackHandler(enabled = page > 0) { move(page - 1) }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        TourBackground(slides[page].landscape)
        Column(Modifier.windowInsetsPadding(WindowInsets.safeDrawing).widthIn(max = 560.dp).fillMaxSize()) {
            Row(Modifier.padding(horizontal = 24.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                slides.forEachIndexed { index, slide ->
                    Box(Modifier.weight(1f).height(40.dp)
                        .semantics { contentDescription = "Step ${index + 1} of ${slides.size}, ${slide.feature}" }
                        .clickable { move(index) }, contentAlignment = Alignment.Center) {
                        Spacer(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape)
                            .background(if (index <= page) navy else Color.White.copy(alpha = .68f)))
                    }
                }
            }
            Row(Modifier.fillMaxWidth().height(48.dp).padding(start = 24.dp, end = 12.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text(buildAnnotatedString {
                    append("Yuno")
                    withStyle(SpanStyle(color = Color(0xFF214FC4))) { append("LMS") }
                }, color = navy, fontFamily = PoppinsFamily, fontWeight = FontWeight.Bold,
                    fontSize = 23.sp, letterSpacing = (-1).sp, modifier = Modifier.weight(1f))
                if (!last) TextButton(onClick = { finish(true) }) {
                    Text("Skip", color = navy, fontFamily = PoppinsFamily, fontWeight = FontWeight.SemiBold)
                }
            }

            HorizontalPager(state = pager, modifier = Modifier.weight(1f).fillMaxWidth()) { index ->
                TourPage(index, index == page)
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(top = 12.dp, bottom = 22.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                if (page > 0) {
                    IconButton(onClick = { move(page - 1) },
                        modifier = Modifier.size(56.dp).border(1.dp, Color.White.copy(alpha = .5f), CircleShape)) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Previous", tint = Color.White)
                    }
                }
                Button(onClick = { if (last) finish(false) else move(page + 1) },
                    modifier = Modifier.weight(1f).heightIn(min = 56.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF163B91))) {
                    Text(if (last) "Start Journey" else "Next", fontSize = 16.sp,
                        fontFamily = PoppinsFamily, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.width(10.dp))
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, null)
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 86.dp))
    }
}

@Composable
private fun TourPage(index: Int, active: Boolean) {
    val slide = slides[index]
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val compact = maxHeight < 520.dp || LocalDensity.current.fontScale > 1.15f
        val titleSize = (maxWidth.value * .092f).coerceIn(27f, 43f)
        val artHeight = (if (compact) maxHeight - 218.dp else maxHeight * .59f).coerceAtLeast(120.dp)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            TourIllustration(index, active, Modifier.fillMaxWidth().height(artHeight))
            val panel = if (compact) Modifier.background(slide.landscape.ink) else Modifier
            Column(panel.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Spacer(Modifier.width(24.dp).height(2.dp).background(slide.accent))
                    Spacer(Modifier.width(10.dp))
                    Text(slide.feature, color = slide.accent, fontFamily = PoppinsFamily,
                        fontWeight = FontWeight.SemiBold, letterSpacing = 2.sp, fontSize = 12.sp)
                }
                Spacer(Modifier.height(10.dp))
                Text(buildAnnotatedString {
                    append(slide.headline)
                    withStyle(SpanStyle(fontFamily = italic, fontWeight = FontWeight.Normal,
                        fontStyle = FontStyle.Italic, color = slide.accent, fontSize = (titleSize * 1.16f).sp)) {
                        append(slide.emphasis)
                    }
                }, color = Color.White, fontFamily = PoppinsFamily, fontSize = titleSize.sp,
                    letterSpacing = (-1.3).sp, lineHeight = (titleSize * 1.2f).sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(12.dp))
                Text(slide.description, fontFamily = PoppinsFamily, fontSize = 15.sp, lineHeight = 23.sp,
                    color = Color(0xFFF0F5FF))
            }
        }
    }
}
