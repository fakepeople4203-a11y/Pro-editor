package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.core.attemptAutoSignIn
import com.example.core.onGoogleSignInClicked
import com.example.ui.components.GradientActionButton
import com.example.ui.components.StudioAsyncAsset
import com.example.ui.components.YaseenEditsCreatorBadge
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.CharcoalOutline
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.ErrorRose
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SplashScreen(onFinished: () -> Unit) {
    val logoScale = remember { Animatable(0.75f) }
    val contentAlpha = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        launch { logoScale.animateTo(1f, tween(700)) }
        launch { contentAlpha.animateTo(1f, tween(800)) }
        delay(1700L)
        onFinished()
    }

    Box(modifier = Modifier.fillMaxSize().background(ObsidianBlack)) {
        StudioAsyncAsset(
            resId = R.drawable.img_splash_hero_1798289423808,
            contentDescription = "Pro Editor studio backdrop",
            maxSizePx = 720,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            ObsidianBlack.copy(alpha = 0.72f),
                            ObsidianBlack.copy(alpha = 0.58f),
                            ObsidianBlack.copy(alpha = 0.95f)
                        )
                    )
                )
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(32.dp)
                .graphicsLayer { alpha = contentAlpha.value },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Spacer(Modifier.weight(1f))
            StudioAsyncAsset(
                resId = R.drawable.ic_launcher_art_1798289423012,
                contentDescription = "Pro Editor icon",
                maxSizePx = 320,
                modifier = Modifier
                    .size(104.dp)
                    .graphicsLayer {
                        scaleX = logoScale.value
                        scaleY = logoScale.value
                    }
                    .clip(RoundedCornerShape(28.dp))
                    .border(
                        2.dp,
                        Brush.linearGradient(listOf(ElectricViolet, SkyCyan)),
                        RoundedCornerShape(28.dp)
                    )
            )
            Spacer(Modifier.height(24.dp))
            Text(
                text = "PRO EDITOR",
                style = MaterialTheme.typography.displayLarge,
                color = TextPrimary,
                letterSpacing = 3.sp
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Cinema Video & Photo Studio",
                style = MaterialTheme.typography.bodyLarge,
                color = TextSecondary
            )
            Spacer(Modifier.weight(1f))
            YaseenEditsCreatorBadge()
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Crafted with precision by Yaseen Edits",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
        }
    }
}

private data class OnboardingPageData(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color,
    val badge: String
)

@Composable
fun OnboardingScreen(onComplete: () -> Unit) {
    val pages = remember {
        listOf(
            OnboardingPageData(
                title = "Cut, Layer & Master Video",
                subtitle = "Import gallery clips, trim, split, control speed, add Urdu/Arabic/English typography, audio tracks, and export real MP4 via Media3.",
                icon = Icons.Default.MovieCreation,
                accent = ElectricViolet,
                badge = "MULTI-LAYER TIMELINE"
            ),
            OnboardingPageData(
                title = "Hollywood Color & Photo Studio",
                subtitle = "Fine-tune brightness, contrast, RGB, temperature, tint, vignette, grain, sharpen, blur, and build photo collages with live preview.",
                icon = Icons.Default.ColorLens,
                accent = SkyCyan,
                badge = "PRO COLOR ENGINE"
            ),
            OnboardingPageData(
                title = "AI Studio & Creator Community",
                subtitle = "Unlock Gemini editing suggestions, photo-to-LUT analysis, runtime AI imagery, cloud-synced projects, and community showcases.",
                icon = Icons.Default.AutoAwesome,
                accent = Color(0xFFEAB308),
                badge = "CREATED BY YASEEN EDITS"
            )
        )
    }

    val pagerState = rememberPagerState(pageCount = { pages.size })
    val scope = rememberCoroutineScope()

    Box(modifier = Modifier.fillMaxSize().background(ObsidianBlack)) {
        StudioAsyncAsset(
            resId = R.drawable.img_splash_hero_1798289423808,
            contentDescription = "",
            maxSizePx = 720,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianBlack.copy(alpha = 0.68f))
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                YaseenEditsCreatorBadge()
                TextButton(
                    onClick = onComplete,
                    modifier = Modifier.testTag("onboarding_skip_button")
                ) {
                    Text("Skip", color = TextSecondary)
                }
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier.weight(1f).fillMaxWidth()
            ) { idx ->
                val page = pages[idx]
                Column(
                    modifier = Modifier.fillMaxSize().padding(vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(120.dp)
                            .clip(RoundedCornerShape(32.dp))
                            .background(page.accent.copy(alpha = 0.14f))
                            .border(1.5.dp, page.accent.copy(alpha = 0.55f), RoundedCornerShape(32.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = page.icon,
                            contentDescription = page.title,
                            tint = page.accent,
                            modifier = Modifier.size(56.dp)
                        )
                    }
                    Spacer(Modifier.height(28.dp))
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = page.accent.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = page.badge,
                            style = MaterialTheme.typography.labelSmall,
                            color = page.accent,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = page.title,
                        style = MaterialTheme.typography.displayMedium,
                        color = TextPrimary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = page.subtitle,
                        style = MaterialTheme.typography.bodyLarge,
                        color = TextSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 20.dp),
                horizontalArrangement = Arrangement.Center
            ) {
                repeat(pages.size) { dot ->
                    val active = pagerState.currentPage == dot
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .height(6.dp)
                            .width(if (active) 28.dp else 8.dp)
                            .clip(CircleShape)
                            .background(if (active) ElectricViolet else CharcoalOutline)
                    )
                }
            }

            GradientActionButton(
                text = if (pagerState.currentPage == pages.lastIndex) "Enter Pro Editor" else "Continue",
                icon = Icons.AutoMirrored.Filled.ArrowForward,
                onClick = {
                    if (pagerState.currentPage == pages.lastIndex) {
                        onComplete()
                    } else {
                        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                testTag = "onboarding_next_button"
            )
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
fun AuthScreen(
    onAuthSuccess: (FirebaseUser) -> Unit,
    configWarning: String? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) {
        try {
            CredentialManager.create(context)
        } catch (_: Exception) {
            null
        }
    }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var activeAuthJob by remember { mutableStateOf<Job?>(null) }
    val displayError = errorMessage ?: configWarning ?: if (credentialManager == null) {
        "Google Sign-In services are unavailable on this device."
    } else {
        null
    }

    LaunchedEffect(credentialManager, configWarning) {
        if (credentialManager == null || configWarning != null) return@LaunchedEffect
        withFrameNanos {}
        delay(350L)
        activeAuthJob?.cancel()
        activeAuthJob = attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = { user ->
                activeAuthJob = null
                isLoading = false
                onAuthSuccess(user)
            },
            onUnauthenticated = {
                activeAuthJob = null
                isLoading = false
            },
            scope = scope,
            onAuthError = { msg ->
                activeAuthJob = null
                isLoading = false
                errorMessage = msg
            }
        )
    }

    Box(modifier = Modifier.fillMaxSize().background(ObsidianBlack)) {
        StudioAsyncAsset(
            resId = R.drawable.img_splash_hero_1798289423808,
            contentDescription = "",
            maxSizePx = 720,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    listOf(ObsidianBlack.copy(0.68f), ObsidianBlack.copy(0.92f), ObsidianBlack)
                )
            )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Spacer(Modifier.weight(1f))
            StudioAsyncAsset(
                resId = R.drawable.ic_launcher_art_1798289423012,
                contentDescription = "Pro Editor logo",
                maxSizePx = 280,
                modifier = Modifier
                    .size(88.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .border(1.5.dp, Brush.linearGradient(listOf(ElectricViolet, SkyCyan)), RoundedCornerShape(24.dp))
            )
            Spacer(Modifier.height(20.dp))
            Text(
                text = "PRO EDITOR",
                style = MaterialTheme.typography.displayMedium,
                color = TextPrimary,
                letterSpacing = 2.sp
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Sign in to sync projects, save custom LUT presets, unlock AI studio credits, and share edits with the Creator Community.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(24.dp))

            AnimatedVisibility(
                visible = displayError != null,
                enter = fadeIn() + slideInVertically()
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ErrorRose.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, ErrorRose.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp)
                ) {
                    Text(
                        text = displayError.orEmpty(),
                        color = ErrorRose,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp),
                        textAlign = TextAlign.Start
                    )
                }
            }

            Button(
                onClick = {
                    val manager = credentialManager ?: run {
                        errorMessage = "Google Sign-In services are unavailable on this device."
                        return@Button
                    }
                    activeAuthJob?.cancel()
                    errorMessage = null
                    isLoading = true
                    activeAuthJob = onGoogleSignInClicked(
                        context = context,
                        credentialManager = manager,
                        onAuthSuccess = { user ->
                            activeAuthJob = null
                            isLoading = false
                            onAuthSuccess(user)
                        },
                        onAuthError = { msg ->
                            activeAuthJob = null
                            isLoading = false
                            errorMessage = msg
                        },
                        scope = scope,
                        onAuthCancelled = { reason ->
                            activeAuthJob = null
                            isLoading = false
                            errorMessage = if (!reason.isNullOrBlank()) {
                                "Google Sign-In cancelled ($reason). If you selected an account, verify your APK's SHA-1 fingerprint is registered in Firebase Console."
                            } else {
                                "Google Sign-In was cancelled before completing."
                            }
                        }
                    )
                },
                enabled = !isLoading,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = TextPrimary,
                    contentColor = ObsidianBlack
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("google_sign_in_button")
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = ObsidianBlack,
                        strokeWidth = 2.5.dp
                    )
                    Spacer(Modifier.width(10.dp))
                    Text("Connecting Google Account...", fontWeight = FontWeight.SemiBold)
                } else {
                    Icon(
                        imageVector = Icons.Default.VerifiedUser,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Sign in with Google",
                        style = MaterialTheme.typography.titleMedium,
                        color = ObsidianBlack
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = CharcoalElevated.copy(alpha = 0.85f),
                border = BorderStroke(1.dp, CharcoalOutline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StudioAsyncAsset(
                        resId = R.drawable.img_creator_logo_1798289425501,
                        contentDescription = "Yaseen Edits creator logo",
                        maxSizePx = 160,
                        modifier = Modifier.size(40.dp).clip(CircleShape)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Created by Yaseen Edits",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary
                        )
                        Text(
                            text = "Secured via Google Sign-In & Cloud Rules Isolation",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }
            Spacer(Modifier.weight(1f))
        }
    }
}
