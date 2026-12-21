package com.example.ui.screens

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.MintContainer
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SaffronAmber
import com.example.ui.theme.SplashBackground
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(onFinished: () -> Unit) {
    val progressAnim = remember { Animatable(0f) }
    val contentAlpha = remember { Animatable(0f) }
    val heroScale = remember { Animatable(0.84f) }

    val infiniteTransition = rememberInfiniteTransition(label = "splashPulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )
    val orbitRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(9000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbitRotation"
    )
    val shimmerAlpha by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.8f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "shimmerAlpha"
    )

    LaunchedEffect(Unit) {
        contentAlpha.animateTo(1f, animationSpec = tween(750, easing = FastOutSlowInEasing))
    }
    LaunchedEffect(Unit) {
        heroScale.animateTo(
            1f,
            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)
        )
    }
    LaunchedEffect(Unit) {
        progressAnim.animateTo(1f, animationSpec = tween(durationMillis = 2900, easing = LinearEasing))
        delay(100L)
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        EmeraldDeep,
                        SplashBackground,
                        Color(0xFF04493F)
                    )
                )
            )
            .systemBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        // Subtle ambient floating background circles
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height * 0.42f)
            drawCircle(
                color = MintContainer.copy(alpha = 0.05f * shimmerAlpha),
                radius = size.minDimension * 0.56f * pulseScale,
                center = center
            )
            drawCircle(
                color = Color(0xFFFBBF24).copy(alpha = 0.06f * shimmerAlpha),
                radius = size.minDimension * 0.44f,
                center = center,
                style = Stroke(width = 2.dp.toPx())
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 28.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            // Hero animated illustration centerpiece
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.alpha(contentAlpha.value)
            ) {
                Box(
                    modifier = Modifier.size(260.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokeW = 3.dp.toPx()
                        val arcSize = size.minDimension - strokeW * 2
                        rotate(orbitRotation) {
                            drawArc(
                                color = Color(0xFFFBBF24).copy(alpha = 0.65f),
                                startAngle = 0f,
                                sweepAngle = 75f,
                                useCenter = false,
                                topLeft = Offset(strokeW, strokeW),
                                size = Size(arcSize, arcSize),
                                style = Stroke(width = strokeW, cap = StrokeCap.Round)
                            )
                            drawArc(
                                color = MintContainer.copy(alpha = 0.5f),
                                startAngle = 180f,
                                sweepAngle = 60f,
                                useCenter = false,
                                topLeft = Offset(strokeW, strokeW),
                                size = Size(arcSize, arcSize),
                                style = Stroke(width = strokeW, cap = StrokeCap.Round)
                            )
                        }
                    }

                    Image(
                        painter = painterResource(id = R.drawable.img_splash_hero),
                        contentDescription = "دارویار",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(230.dp)
                            .scale(heroScale.value * (0.98f + (pulseScale - 0.96f) * 0.2f))
                            .clip(CircleShape)
                    )
                }

                Spacer(Modifier.height(28.dp))

                Text(
                    text = "دارویار",
                    style = MaterialTheme.typography.displayLarge.copy(fontSize = 42.sp),
                    color = PureWhite,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(10.dp))

                Text(
                    text = "همراه مطمئن داروهای سالمندان و خانواده",
                    style = MaterialTheme.typography.titleMedium,
                    color = MintContainer.copy(alpha = 0.92f),
                    textAlign = TextAlign.Center
                )
            }

            // Bottom animated loader & brand signature
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(contentAlpha.value),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .width(180.dp)
                        .height(5.dp)
                        .clip(RoundedCornerShape(50.dp))
                        .background(PureWhite.copy(alpha = 0.18f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(progressAnim.value)
                            .clip(RoundedCornerShape(50.dp))
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(Color(0xFFFBBF24), SaffronAmber, MintContainer)
                                )
                            )
                    )
                }

                Spacer(Modifier.height(18.dp))

                Text(
                    text = "تیم نرم‌افزاری ردلاین سافت البرز",
                    style = MaterialTheme.typography.labelLarge,
                    color = PureWhite.copy(alpha = 0.78f),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
