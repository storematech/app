package com.quizmaker.android.ui.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quizmaker.android.R
import com.quizmaker.android.core.theme.*
import com.quizmaker.android.ui.common.OnboardingStepIndicator
import com.quizmaker.android.ui.common.elevatedSurface

@Composable
internal fun AuthLayout(
    title: String,
    icon: ImageVector,
    step: Int? = null,
    back: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val ink = Color(0xFF102D82)
    val blue = Color(0xFF1956DF)
    val wash = Brush.horizontalGradient(listOf(ink, blue))
    Column(Modifier.fillMaxSize().background(wash).statusBarsPadding().background(AppBackground)
        .imePadding().verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().background(wash), contentAlignment = Alignment.Center) {
            Column(Modifier.widthIn(max = 520.dp).fillMaxWidth().padding(horizontal = 24.dp, vertical = 18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (back != null) IconButton(back) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Color.White)
                    }
                    Icon(painterResource(R.drawable.ic_splash_icon), null,
                        Modifier.size(36.dp).background(Color.White, RoundedCornerShape(12.dp)), tint = BrandIndigo)
                    Text("YunoLMS", Modifier.padding(start = 9.dp), color = Color.White,
                        fontFamily = PoppinsFamily, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                }
                Spacer(Modifier.height(18.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).padding(end = 8.dp)) {
                        if (step != null) {
                            OnboardingStepIndicator(step, 3, activeColor = Color.White,
                                inactiveColor = Color.White.copy(alpha = .32f))
                            Text("Step $step of 3", Modifier.padding(vertical = 6.dp), color = Color.White, fontSize = 13.sp)
                        }
                        Text(title, Modifier.semantics { heading() }, color = Color.White,
                            fontFamily = PoppinsFamily, fontWeight = FontWeight.Bold, fontSize = 27.sp, lineHeight = 34.sp)
                    }
                    AuthIllustration(icon)
                }
            }
        }
        Box(Modifier.fillMaxWidth().drawBehind { drawRect(wash, size = Size(size.width, 44.dp.toPx())) }
            .navigationBarsPadding().padding(horizontal = 16.dp).padding(bottom = 24.dp),
            contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 490.dp).fillMaxWidth()
                .elevatedSurface(RoundedCornerShape(26.dp), elevation = 5.dp).padding(22.dp), content = content)
        }
    }
}

@Composable
private fun AuthIllustration(icon: ImageVector) {
    Box(Modifier.size(96.dp).drawBehind {
        drawCircle(Color.White.copy(alpha = .08f), size.width * .75f)
        drawCircle(Color.White.copy(alpha = .1f), size.width * .56f)
    }, contentAlignment = Alignment.Center) {
        Box(Modifier.size(54.dp, 68.dp).rotate(-16f).background(Color(0xFF95C6FF), RoundedCornerShape(12.dp)))
        Column(Modifier.size(56.dp, 70.dp).rotate(10f).background(Color.White, RoundedCornerShape(12.dp))
            .padding(9.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Icon(icon, null, Modifier.size(30.dp), tint = BrandIndigo)
            Box(Modifier.size(36.dp, 4.dp).background(Color(0xFFABC8FF), RoundedCornerShape(4.dp)))
            Box(Modifier.size(23.dp, 4.dp).background(Color(0xFFD4E5FF), RoundedCornerShape(4.dp)))
        }
        Icon(Icons.Default.Check, null, Modifier.align(Alignment.BottomEnd).padding(7.dp).size(28.dp)
            .background(Color(0xFF8BF1CC), RoundedCornerShape(50)).padding(5.dp), tint = Color(0xFF064437))
    }
}

@Composable
internal fun AuthButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier,
    loading: Boolean = false, enabled: Boolean = true) {
    Button(onClick, modifier.heightIn(min = 54.dp), enabled = enabled && !loading,
        shape = RoundedCornerShape(15.dp),
        colors = ButtonDefaults.buttonColors(containerColor = BrandIndigo, contentColor = Color.White)) {
        if (loading) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
        else {
            Text(text, Modifier.weight(1f, fill = false), fontFamily = PoppinsFamily, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
            Spacer(Modifier.width(10.dp))
            Icon(Icons.AutoMirrored.Filled.ArrowForward, null, Modifier.size(19.dp))
        }
    }
}

@Composable
internal fun authFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = MaterialTheme.colorScheme.primary,
    unfocusedBorderColor = BorderGray,
    unfocusedContainerColor = AppBackground,
    focusedLeadingIconColor = MaterialTheme.colorScheme.primary
)
