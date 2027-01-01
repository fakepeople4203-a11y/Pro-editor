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
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.PhoneIphone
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
import com.example.core.SocialAuthProvider
import com.example.core.attemptAutoSignIn
import com.example.core.checkPendingOAuthResult
import com.example.core.onGoogleSignInClicked
import com.example.core.signInWithOAuthProvider
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientActionButton
import com.example.ui.components.ProEditorLogoMark
import com.example.ui.components.YaseenEditXCreatorBadge
import com.example.ui.components.YaseenEditXCreatorMark
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.CharcoalOutline
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.ErrorRose
import com.example.ui.theme.IndigoAccent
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

    Box(modifier = Modifier.fillMaxSize().background(Color.Transparent)) {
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
            ProEditorLogoMark(
                size = 96.dp,
                showContainer = true,
                modifier = Modifier.graphicsLayer {
                    scaleX = logoScale.value
                    scaleY = logoScale.value
                }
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
            YaseenEditXCreatorBadge()
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Crafted with precision by Yaseen EditX",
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
                accent = IndigoAccent,
                badge = "CREATED BY YASEEN EDITX"
            )
        )
    }

    val pagerState = rememberPagerState(pageCount = { pages.size })
    val scope = rememberCoroutineScope()

    Box(modifier = Modifier.fillMaxSize().background(Color.Transparent)) {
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
                YaseenEditXCreatorBadge()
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
                            .clip(RoundedCornerShape(28.dp))
                            .background(page.accent.copy(alpha = 0.12f))
                            .border(1.dp, page.accent.copy(alpha = 0.4f), RoundedCornerShape(28.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = page.icon,
                            contentDescription = page.title,
                            tint = page.accent,
                            modifier = Modifier.size(52.dp)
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
    var activeProvider by remember { mutableStateOf<SocialAuthProvider?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var activeAuthJob by remember { mutableStateOf<Job?>(null) }
    val displayError = errorMessage ?: configWarning ?: if (credentialManager == null) {
        "Google Sign-In services are unavailable on this device."
    } else {
        null
    }

    LaunchedEffect(context) {
        checkPendingOAuthResult(
            context = context,
            onAuthSuccess = { user ->
                isLoading = false
                activeProvider = null
                onAuthSuccess(user)
            },
            onAuthError = { msg ->
                isLoading = false
                activeProvider = null
                errorMessage = msg
            }
        )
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
                activeProvider = null
                onAuthSuccess(user)
            },
            onUnauthenticated = {
                activeAuthJob = null
                isLoading = false
                activeProvider = null
            },
            scope = scope,
            onAuthError = { msg ->
                activeAuthJob = null
                isLoading = false
                activeProvider = null
                errorMessage = msg
            }
        )
    }

    fun launchOAuth(provider: SocialAuthProvider) {
        activeAuthJob?.cancel()
        errorMessage = null
        isLoading = true
        activeProvider = provider
        signInWithOAuthProvider(
            context = context,
            provider = provider,
            onAuthSuccess = { user ->
                isLoading = false
                activeProvider = null
                onAuthSuccess(user)
            },
            onAuthError = { msg ->
                isLoading = false
                activeProvider = null
                errorMessage = msg
            },
            onAuthCancelled = {
                isLoading = false
                activeProvider = null
                errorMessage = "${provider.displayName} Sign-In was cancelled before completing."
            }
        )
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Transparent)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            ProEditorLogoMark(
                size = 84.dp,
                showContainer = true
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = "PRO EDITOR",
                style = MaterialTheme.typography.displayMedium,
                color = TextPrimary,
                letterSpacing = 2.sp
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Sign in to sync projects, save custom LUT presets, unlock AI studio credits, and share edits with the Creator Community.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(20.dp))

            AnimatedVisibility(
                visible = displayError != null,
                enter = fadeIn() + slideInVertically()
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ErrorRose.copy(alpha = 0.14f),
                    border = BorderStroke(0.9.dp, ErrorRose.copy(alpha = 0.4f)),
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

            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 22.dp,
                contentPadding = PaddingValues(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Choose Sign-In Provider",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary
                    )

                    Button(
                        onClick = {
                            val manager = credentialManager ?: run {
                                errorMessage = "Google Sign-In services are unavailable on this device."
                                return@Button
                            }
                            activeAuthJob?.cancel()
                            errorMessage = null
                            isLoading = true
                            activeProvider = SocialAuthProvider.GOOGLE
                            activeAuthJob = onGoogleSignInClicked(
                                context = context,
                                credentialManager = manager,
                                onAuthSuccess = { user ->
                                    activeAuthJob = null
                                    isLoading = false
                                    activeProvider = null
                                    onAuthSuccess(user)
                                },
                                onAuthError = { msg ->
                                    activeAuthJob = null
                                    isLoading = false
                                    activeProvider = null
                                    errorMessage = msg
                                },
                                scope = scope,
                                onAuthCancelled = { reason ->
                                    activeAuthJob = null
                                    isLoading = false
                                    activeProvider = null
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
                            .height(52.dp)
                            .testTag("google_sign_in_button")
                    ) {
                        if (isLoading && activeProvider == SocialAuthProvider.GOOGLE) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = ObsidianBlack,
                                strokeWidth = 2.5.dp
                            )
                            Spacer(Modifier.width(10.dp))
                            Text("Connecting Google...", fontWeight = FontWeight.SemiBold)
                        } else {
                            Icon(
                                imageVector = Icons.Default.VerifiedUser,
                                contentDescription = "Google",
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "Continue with Google",
                                style = MaterialTheme.typography.titleMedium,
                                color = ObsidianBlack
                            )
                        }
                    }

                    SocialProviderGlassButton(
                        label = if (isLoading && activeProvider == SocialAuthProvider.APPLE) "Connecting Apple..." else "Continue with Apple",
                        icon = Icons.Default.PhoneIphone,
                        enabled = !isLoading,
                        isLoading = isLoading && activeProvider == SocialAuthProvider.APPLE,
                        onClick = { launchOAuth(SocialAuthProvider.APPLE) },
                        testTag = "apple_sign_in_button"
                    )

                    SocialProviderGlassButton(
                        label = if (isLoading && activeProvider == SocialAuthProvider.FACEBOOK) "Connecting Facebook..." else "Continue with Facebook",
                        icon = Icons.Default.AccountCircle,
                        enabled = !isLoading,
                        isLoading = isLoading && activeProvider == SocialAuthProvider.FACEBOOK,
                        onClick = { launchOAuth(SocialAuthProvider.FACEBOOK) },
                        testTag = "facebook_sign_in_button"
                    )

                    SocialProviderGlassButton(
                        label = if (isLoading && activeProvider == SocialAuthProvider.MICROSOFT) "Connecting Microsoft..." else "Continue with Microsoft",
                        icon = Icons.Default.Business,
                        enabled = !isLoading,
                        isLoading = isLoading && activeProvider == SocialAuthProvider.MICROSOFT,
                        onClick = { launchOAuth(SocialAuthProvider.MICROSOFT) },
                        testTag = "microsoft_sign_in_button"
                    )

                    Text(
                        text = "Federated sign-in via Firebase Authentication. Pro Editor never stores your password. Apple, Facebook & Microsoft require provider activation in Firebase Console.",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 16.dp,
                contentPadding = PaddingValues(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    YaseenEditXCreatorMark(size = 42.dp)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Created by Yaseen EditX",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary
                        )
                        Text(
                            text = "Protected by Federated OAuth & Cloud Isolation",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SocialProviderGlassButton(
    label: String,
    icon: ImageVector,
    enabled: Boolean,
    isLoading: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = CharcoalElevated.copy(alpha = 0.72f),
            contentColor = TextPrimary
        ),
        border = BorderStroke(1.dp, CharcoalOutline.copy(alpha = 0.9f)),
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .testTag(testTag)
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                color = TextPrimary,
                strokeWidth = 2.dp
            )
            Spacer(Modifier.width(10.dp))
        } else {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(10.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            color = TextPrimary
        )
    }
}
