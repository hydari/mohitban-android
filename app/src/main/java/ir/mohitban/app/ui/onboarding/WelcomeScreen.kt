package ir.mohitban.app.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.LocalGasStation
import androidx.compose.material.icons.outlined.Sos
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ir.mohitban.app.R
import ir.mohitban.app.ui.components.CircleIcon
import ir.mohitban.app.ui.components.PillButton
import ir.mohitban.app.ui.components.safeBottomPadding
import ir.mohitban.app.ui.theme.MColors

private data class Feature(val icon: ImageVector, val title: String, val text: String)

private val FEATURES = listOf(
    Feature(Icons.Outlined.Explore, "گشت‌یار", "ثبت مسیر گشت، نقطه‌ها و هشدار، کاملاً آفلاین"),
    Feature(Icons.Outlined.Description, "گزارش روزانه گشت", "فرم رسمی اداری با امضا و ارسال برای اداره"),
    Feature(Icons.Outlined.CameraAlt, "تشخیص گونه‌ها با هوش مصنوعی", "شناسایی پرنده، گیاه، حشره و جانور بدون اینترنت"),
    Feature(Icons.Outlined.LocalGasStation, "هزینه سوخت", "فرم رسمی سوخت و گزارش فصلی"),
    Feature(Icons.Outlined.Sos, "پیام اضطراری", "ارسال و دریافت موقعیت همکاران با پیامک"),
    Feature(Icons.Outlined.Assessment, "گزارش‌ها", "گزارش تخلف و گزارش آماری برای رئیس اداره"),
    Feature(Icons.Outlined.Lock, "امن و آفلاین", "اطلاعات شما فقط روی گوشی خودتان می‌ماند"),
)

/**
 * The welcome shown once, before the registration (the registration is only ever done once, so this is never seen
 * again). Page 1: logo and greeting. Page 2: what the app does, in a few short lines, and the start button.
 */
@Composable
fun WelcomeScreen(onStart: () -> Unit) {
    var page by remember { mutableIntStateOf(0) }
    BackHandler(enabled = page > 0) { page = 0 }

    Box(Modifier.fillMaxSize().background(Color.White)) {
        Image(
            painterResource(R.drawable.bg_hills), null, contentScale = ContentScale.FillWidth,
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
        )
        AnimatedContent(
            targetState = page,
            transitionSpec = {
                val dir = if (targetState > initialState) -1 else 1
                (slideInHorizontally(tween(340, easing = EaseOutCubic)) { it / 3 * dir } + fadeIn(tween(260, delayMillis = 60))) togetherWith
                    (slideOutHorizontally(tween(280)) { -it / 3 * dir } + fadeOut(tween(160)))
            },
            label = "welcome", modifier = Modifier.fillMaxSize(),
        ) { p ->
            if (p == 0) First(onNext = { page = 1 }) else Second(onStart = onStart)
        }
    }
}

@Composable
private fun First(onNext: () -> Unit) {
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessLow)) }
    Column(
        Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.weight(1f))
        Image(
            painterResource(R.drawable.doe_logo_full), null,
            modifier = Modifier.size(150.dp).graphicsLayer {
                alpha = appear.value.coerceIn(0f, 1f)
                val s = 0.8f + 0.2f * appear.value
                scaleX = s; scaleY = s
            },
        )
        Text(
            "به محیط‌یار خوش آمدید", textAlign = TextAlign.Center,
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Black), color = MColors.Green,
            modifier = Modifier.padding(top = 22.dp).graphicsLayer {
                alpha = ((appear.value - 0.3f) / 0.7f).coerceIn(0f, 1f)
                translationY = (1f - appear.value) * 18.dp.toPx()
            },
        )
        Text(
            "همراه محیط‌بانان، برای طبیعت ایران", textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyMedium, color = MColors.Muted, modifier = Modifier.padding(top = 8.dp),
        )
        Spacer(Modifier.weight(1f))
        PillButton("صفحه بعد", onNext, icon = Icons.AutoMirrored.Outlined.ArrowForward)
        Spacer(Modifier.height(24.dp))
        Spacer(Modifier.safeBottomPadding())
    }
}

@Composable
private fun Second(onStart: () -> Unit) {
    Column(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 20.dp)) {
        Text(
            "امکانات محیط‌یار", style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), color = MColors.Ink,
            modifier = Modifier.padding(top = 22.dp, bottom = 12.dp),
        )
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            FEATURES.forEach { f ->
                Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                    CircleIcon(f.icon, MColors.GreenLight, MColors.Green, size = 44.dp)
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text(f.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = MColors.Ink)
                        Text(f.text, style = MaterialTheme.typography.bodySmall, color = MColors.Muted)
                    }
                }
            }
        }
        PillButton("شروع برنامه", onStart, Modifier.padding(top = 12.dp), icon = Icons.Outlined.Check)
        Spacer(Modifier.height(24.dp))
        Spacer(Modifier.safeBottomPadding())
    }
}
