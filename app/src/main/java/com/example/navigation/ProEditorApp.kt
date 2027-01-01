package com.example.navigation

import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import com.example.core.PreviewQuality
import com.example.core.SocialAuthProvider
import com.example.core.StudioPreferences
import com.example.core.checkPendingOAuthResult
import com.example.core.friendlyFirestoreMessage
import com.example.core.getLinkedProviderIds
import com.example.core.isUserAdmin
import com.example.core.linkOAuthProvider
import com.example.core.onGoogleSignInClicked
import com.example.core.signInWithOAuthProvider
import com.example.core.signOutUser
import com.example.data.AppearancePreferencesStore
import com.example.data.LocalProjectRecord
import com.example.data.LocalProjectStore
import com.example.data.ProEditorRepository
import com.example.data.StudioLibraryStore
import com.example.data.migrateLocalProjectsToCloud
import com.example.ui.components.StudioWallpaperBackdrop
import com.example.ui.theme.AppearancePreferences
import com.example.ui.theme.LocalStudioPalette
import com.example.ui.theme.ProEditorTheme
import com.example.model.AppNotification
import com.example.model.ColorPreset
import com.example.model.CommunityPost
import com.example.model.DirectMessage
import com.example.model.EditorProject
import com.example.model.ModerationReport
import com.example.model.StudioConfig
import com.example.model.UserProfile
import com.example.ui.screens.AboutDeveloperScreen
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.AiToolsCenterScreen
import com.example.ui.screens.ChatAndNotificationsScreen
import com.example.ui.screens.CreatorCommunityScreen
import com.example.ui.screens.EffectsAndFiltersStoreScreen
import com.example.ui.screens.ExportHistoryScreen
import com.example.ui.screens.ExportScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.ImportCenterScreen
import com.example.ui.screens.MyFontsScreen
import com.example.ui.screens.MyProjectsScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PhotoEditorScreen
import com.example.ui.screens.PremiumMembershipScreen
import com.example.ui.screens.SettingsAndHelpScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.TemplatesLibraryScreen
import com.example.data.CustomEmojiStore
import com.example.data.EmotionPresetStore
import com.example.data.ProjectVersionStore
import com.example.data.SignatureFeaturesStore
import com.example.data.StyleDnaStore
import com.example.data.TimelineTimeMachineStore
import com.example.engine.DoctorCategory
import com.example.ui.components.GlassNavigationSurface
import com.example.ui.screens.AiEditDoctorScreen
import com.example.ui.screens.CustomEmojiStudioScreen
import com.example.ui.screens.EmotionSyncStudioScreen
import com.example.ui.screens.MultiVersionStudioScreen
import com.example.ui.screens.StyleDnaStudioScreen
import com.example.ui.screens.TimelineTimeMachineScreen
import com.example.ui.screens.UserProfileScreen
import com.example.ui.screens.VideoEditorScreen
import com.example.ui.screens.XmlImportScreen
import com.example.ui.theme.CharcoalBase
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.AiToolsViewModel
import com.example.viewmodel.CloudStudioViewModel
import com.example.viewmodel.CloudUiState
import com.example.viewmodel.EditorViewModel
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

object ProRoutes {
    const val HOME = "home"
    const val VIDEO_EDITOR = "video_editor"
    const val PHOTO_EDITOR = "photo_editor"
    const val AI_TOOLS = "ai_tools"
    const val EFFECTS_STORE = "effects_store"
    const val TEMPLATES = "templates"
    const val PROJECTS = "projects"
    const val EXPORT = "export"
    const val COMMUNITY = "community"
    const val CHAT = "chat"
    const val PROFILE = "profile"
    const val PREMIUM = "premium"
    const val SETTINGS = "settings"
    const val ABOUT_CREATOR = "about_creator"
    const val ADMIN = "admin"
    const val IMPORT_CENTER = "import_center"
    const val MY_FONTS = "my_fonts"
    const val EXPORT_HISTORY = "export_history"
    const val XML_IMPORT = "xml_import"
    const val EMOJI_STUDIO = "emoji_studio"
    const val AI_EDIT_DOCTOR = "ai_edit_doctor"
    const val STYLE_DNA = "style_dna"
    const val EMOTION_SYNC = "emotion_sync"
    const val TIMELINE_TIME_MACHINE = "timeline_time_machine"
    const val MULTI_VERSION_STUDIO = "multi_version_studio"
}

private data class TopNavItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val bottomNavItems = listOf(
    TopNavItem(ProRoutes.HOME, "Home", Icons.Filled.Home, Icons.Outlined.Home),
    TopNavItem(ProRoutes.PROJECTS, "Projects", Icons.Filled.FolderOpen, Icons.Outlined.FolderOpen),
    TopNavItem(ProRoutes.AI_TOOLS, "AI Lab", Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome),
    TopNavItem(ProRoutes.PROFILE, "Profile", Icons.Filled.Person, Icons.Outlined.Person)
)

@Composable
fun ProEditorAppRoot() {
    val context = LocalContext.current
    val prefs = remember(context) { StudioPreferences(context) }
    val appearanceStore = remember(context) { AppearancePreferencesStore(context) }
    val appearance by appearanceStore.appearanceFlow.collectAsStateWithLifecycle(initialValue = AppearancePreferences())
    val onboardingDone by prefs.onboardingCompleted.collectAsStateWithLifecycle(initialValue = false)
    val scope = rememberCoroutineScope()

    var showSplash by remember { mutableStateOf(true) }
    var currentUser by remember { mutableStateOf<FirebaseUser?>(null) }
    var firebaseConfigWarning by remember { mutableStateOf<String?>(null) }

    // Safe Firebase session listener: never crashes when google-services.json is absent,
    // and never triggers login popups or mandatory sign-in gates in Guest Mode.
    LaunchedEffect(Unit) {
        withFrameNanos {}
        val auth = try {
            if (FirebaseApp.getApps(context).isEmpty()) {
                FirebaseApp.initializeApp(context)
            }
            if (FirebaseApp.getApps(context).isEmpty()) {
                firebaseConfigWarning =
                    "Firebase is not configured for this build. Add a valid google-services.json and rebuild to enable optional Google Sign-In and cloud sync."
                Log.w("ProEditorApp", "FirebaseApp is not initialized; continuing in Guest Mode.")
                return@LaunchedEffect
            }
            Firebase.auth
        } catch (e: Exception) {
            firebaseConfigWarning =
                "Firebase could not initialize in this build. Continuing in Guest Mode."
            Log.e("ProEditorApp", "Failed to initialize FirebaseAuth; continuing in Guest Mode.", e)
            return@LaunchedEffect
        }

        firebaseConfigWarning = null
        currentUser = auth.currentUser
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = firebaseAuth.currentUser
        }
        auth.addAuthStateListener(listener)
        try {
            awaitCancellation()
        } finally {
            auth.removeAuthStateListener(listener)
        }
    }

    ProEditorTheme(appearance = appearance) {
        Box(modifier = Modifier.fillMaxSize()) {
            StudioWallpaperBackdrop(appearance = appearance)
            when {
                showSplash -> SplashScreen(onFinished = { showSplash = false })
                !onboardingDone -> OnboardingScreen(
                    onComplete = { scope.launch { prefs.setOnboardingCompleted(true) } }
                )
                else -> {
                    ProEditorStudioShell(
                        currentUser = currentUser,
                        firebaseConfigWarning = firebaseConfigWarning,
                        prefs = prefs,
                        appearance = appearance,
                        appearanceStore = appearanceStore,
                        onUserSignedIn = { user -> currentUser = user },
                        onUserSignedOut = { currentUser = null }
                    )
                }
            }
        }
    }
}

@Composable
private fun ProEditorStudioShell(
    currentUser: FirebaseUser?,
    firebaseConfigWarning: String?,
    prefs: StudioPreferences,
    appearance: AppearancePreferences,
    appearanceStore: AppearancePreferencesStore,
    onUserSignedIn: (FirebaseUser) -> Unit,
    onUserSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val navController = rememberNavController()
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val credentialManager = remember(context) {
        try {
            CredentialManager.create(context)
        } catch (e: Exception) {
            Log.w("ProEditorApp", "CredentialManager unavailable on this device/environment: ${e.message}")
            null
        }
    }

    val localProjectStore = remember(context) { LocalProjectStore(context) }
    val libraryStore = remember(context) { StudioLibraryStore(context) }
    val emojiStore = remember(context) { CustomEmojiStore(context) }
    val featuresStore = remember(context) { SignatureFeaturesStore(context) }
    val styleDnaStore = remember(context) { StyleDnaStore(context) }
    val emotionPresetStore = remember(context) { EmotionPresetStore(context) }
    val timeMachineStore = remember(context, localProjectStore) { TimelineTimeMachineStore(context, localProjectStore) }
    val projectVersionStore = remember(context, localProjectStore) { ProjectVersionStore(context, localProjectStore) }
    val doctorReportHistory by featuresStore.reportHistory.collectAsStateWithLifecycle()
    val styleDnaProfiles by styleDnaStore.profiles.collectAsStateWithLifecycle()
    val importedFonts by libraryStore.fonts.collectAsStateWithLifecycle(initialValue = emptyList())
    val favoriteFontIds by libraryStore.favoriteFontIds.collectAsStateWithLifecycle(initialValue = emptySet())
    val importedAssets by libraryStore.imports.collectAsStateWithLifecycle(initialValue = emptyList())
    val exportHistory by libraryStore.exportHistory.collectAsStateWithLifecycle(initialValue = emptyList())
    val userTemplates by libraryStore.userTemplates.collectAsStateWithLifecycle(initialValue = emptyList())

    // Single persistent Editor & AI ViewModels keep active work intact across optional sign-in/out.
    val editorVm: EditorViewModel = viewModel(key = "studio_editor_vm")
    val aiVm: AiToolsViewModel = viewModel(key = "studio_ai_vm")

    LaunchedEffect(editorVm, timeMachineStore) {
        editorVm.attachTimeMachineStore(timeMachineStore)
    }

    val isGuestMode = currentUser == null
    val adminAccess = remember(currentUser) { isUserAdmin(currentUser) }

    // Cloud repository & ViewModel are only instantiated when signed in (zero Firestore traffic in Guest Mode).
    val cloudContext: Pair<ProEditorRepository, CloudStudioViewModel>? = if (currentUser != null) {
        key(currentUser.uid) {
            val repo = remember(context, currentUser.uid) { ProEditorRepository(context) }
            val vm: CloudStudioViewModel = viewModel(
                key = "cloud_${currentUser.uid}",
                factory = CloudStudioViewModel.factory(
                    repository = repo,
                    uid = currentUser.uid,
                    displayName = currentUser.displayName.orEmpty(),
                    email = currentUser.email.orEmpty(),
                    adminAccess = adminAccess
                )
            )
            repo to vm
        }
    } else {
        null
    }
    val repository = cloudContext?.first
    val cloudVm = cloudContext?.second

    val editorState by editorVm.state.collectAsStateWithLifecycle()
    val localProjects by localProjectStore.projects.collectAsStateWithLifecycle(initialValue = emptyList())
    val localPresets by localProjectStore.presets.collectAsStateWithLifecycle(initialValue = emptyList())

    val emptyProfileFlow = remember { MutableStateFlow<CloudUiState<UserProfile?>>(CloudUiState.Success(null)) }
    val emptyProjectsFlow = remember { MutableStateFlow<CloudUiState<List<EditorProject>>>(CloudUiState.Success(emptyList())) }
    val emptyPresetsFlow = remember { MutableStateFlow<CloudUiState<List<ColorPreset>>>(CloudUiState.Success(emptyList())) }
    val emptyPostsFlow = remember { MutableStateFlow<CloudUiState<List<CommunityPost>>>(CloudUiState.Success(emptyList())) }
    val emptyMessagesFlow = remember { MutableStateFlow<CloudUiState<List<DirectMessage>>>(CloudUiState.Success(emptyList())) }
    val emptyNotificationsFlow = remember { MutableStateFlow<CloudUiState<List<AppNotification>>>(CloudUiState.Success(emptyList())) }
    val emptyConfigFlow = remember { MutableStateFlow<CloudUiState<StudioConfig?>>(CloudUiState.Success(null)) }
    val emptyReportsFlow = remember { MutableStateFlow<CloudUiState<List<ModerationReport>>>(CloudUiState.Success(emptyList())) }
    val emptyUsersFlow = remember { MutableStateFlow<CloudUiState<List<UserProfile>>>(CloudUiState.Success(emptyList())) }
    val emptyToastFlow = remember { MutableStateFlow<String?>(null) }

    val profileState by (cloudVm?.profileState ?: emptyProfileFlow).collectAsStateWithLifecycle()
    val projectsState by (cloudVm?.projectsState ?: emptyProjectsFlow).collectAsStateWithLifecycle()
    val presetsState by (cloudVm?.presetsState ?: emptyPresetsFlow).collectAsStateWithLifecycle()
    val postsState by (cloudVm?.communityPostsState ?: emptyPostsFlow).collectAsStateWithLifecycle()
    val messagesState by (cloudVm?.messagesState ?: emptyMessagesFlow).collectAsStateWithLifecycle()
    val notificationsState by (cloudVm?.notificationsState ?: emptyNotificationsFlow).collectAsStateWithLifecycle()
    val studioConfigState by (cloudVm?.studioConfigState ?: emptyConfigFlow).collectAsStateWithLifecycle()
    val adminReportsState by (cloudVm?.adminReportsState ?: emptyReportsFlow).collectAsStateWithLifecycle()
    val adminUsersState by (cloudVm?.adminUsersState ?: emptyUsersFlow).collectAsStateWithLifecycle()
    val cloudToast by (cloudVm?.toastMessage ?: emptyToastFlow).collectAsStateWithLifecycle()

    val aiTextState by aiVm.textState.collectAsStateWithLifecycle()
    val aiGradeState by aiVm.gradeState.collectAsStateWithLifecycle()
    val aiImageState by aiVm.imageState.collectAsStateWithLifecycle()
    val aiEnhanceState by aiVm.enhanceState.collectAsStateWithLifecycle()
    val aiBgRemovalState by aiVm.bgRemovalState.collectAsStateWithLifecycle()
    val aiCaptionsState by aiVm.captionsState.collectAsStateWithLifecycle()

    val watermarkPref by prefs.watermarkEnabled.collectAsStateWithLifecycle(initialValue = true)
    val autoSavePref by prefs.autoSaveEnabled.collectAsStateWithLifecycle(initialValue = true)
    val hapticsPref by prefs.hapticsEnabled.collectAsStateWithLifecycle(initialValue = true)
    val previewQualityPref by prefs.previewQuality.collectAsStateWithLifecycle(initialValue = PreviewQuality.HIGH.id)
    val snapGuidesPref by prefs.defaultSnapGuides.collectAsStateWithLifecycle(initialValue = true)
    val defaultZoomPref by prefs.defaultTimelineZoom.collectAsStateWithLifecycle(initialValue = 1f)
    val defaultResPref by prefs.defaultResolution.collectAsStateWithLifecycle(initialValue = "1080p")
    val defaultFpsPref by prefs.defaultFps.collectAsStateWithLifecycle(initialValue = 30)
    val defaultCodecPref by prefs.defaultVideoCodec.collectAsStateWithLifecycle(initialValue = "H264")
    val defaultBitratePref by prefs.defaultVideoBitrateMbps.collectAsStateWithLifecycle(initialValue = 12)
    val defaultAudioVolPref by prefs.defaultAudioVolume.collectAsStateWithLifecycle(initialValue = 1f)
    val defaultAudioFadePref by prefs.defaultAudioFadeMs.collectAsStateWithLifecycle(initialValue = 400L)
    val appLanguagePref by prefs.appLanguage.collectAsStateWithLifecycle(initialValue = "en")
    val privacyLocalOnlyPref by prefs.privacyLocalOnly.collectAsStateWithLifecycle(initialValue = false)
    val crashRecoveryPref by prefs.crashRecoveryEnabled.collectAsStateWithLifecycle(initialValue = true)
    val notifyExportsPref by prefs.notifyExports.collectAsStateWithLifecycle(initialValue = true)
    val notifyAutoSavePref by prefs.notifyAutoSave.collectAsStateWithLifecycle(initialValue = true)
    val notifyCommunityPref by prefs.notifyCommunity.collectAsStateWithLifecycle(initialValue = false)
    val emojiStylePref by prefs.emojiStyleMode.collectAsStateWithLifecycle(initialValue = "ANDROID")
    val doctorAutoScanPref by prefs.doctorAutoScan.collectAsStateWithLifecycle(initialValue = true)
    val doctorAllowAutoFixPref by prefs.doctorAllowAutoFix.collectAsStateWithLifecycle(initialValue = true)
    val doctorCategoriesCsvPref by prefs.doctorEnabledCategoriesCsv.collectAsStateWithLifecycle(
        initialValue = "TEXT,MEDIA,AUDIO,TIMELINE,EXPORT,FONTS,COMPATIBILITY"
    )
    val defaultStyleDnaIdPref by prefs.defaultStyleDnaId.collectAsStateWithLifecycle(initialValue = "dna_midnight_cinema")
    val styleAutoExtractGradePref by prefs.styleAutoExtractGrade.collectAsStateWithLifecycle(initialValue = true)
    val defaultEmotionCategoryPref by prefs.defaultEmotionCategory.collectAsStateWithLifecycle(initialValue = "CINEMATIC")
    val emotionAutoAnalyzePref by prefs.emotionAutoAnalyze.collectAsStateWithLifecycle(initialValue = true)
    val emotionBeatSyncPref by prefs.emotionBeatSync.collectAsStateWithLifecycle(initialValue = true)
    val emotionIntensityPref by prefs.emotionAnimationIntensity.collectAsStateWithLifecycle(initialValue = 1f)
    val emotionApplyGradePref by prefs.emotionApplyGrade.collectAsStateWithLifecycle(initialValue = true)

    val homeVideoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(20)) { uris ->
        if (uris.isNotEmpty()) {
            editorVm.setProjectMode("VIDEO")
            editorVm.importVideoUris(context, uris)
            navController.navigate(ProRoutes.VIDEO_EDITOR)
        }
    }

    var authLoading by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }
    var activeAuthJob by remember { mutableStateOf<Job?>(null) }

    val profile = (profileState as? CloudUiState.Success)?.data
    val studioConfig = (studioConfigState as? CloudUiState.Success)?.data
    val cloudProjects = (projectsState as? CloudUiState.Success)?.data.orEmpty()
    val cloudPresets = (presetsState as? CloudUiState.Success)?.data.orEmpty()
    val mergedPresets = remember(localPresets, cloudPresets) {
        val seen = mutableSetOf<String>()
        (localPresets + cloudPresets).filter { preset ->
            val key = preset.name.trim().lowercase()
            seen.add(key)
        }
    }
    val unreadCount = if (isGuestMode) 0 else (notificationsState as? CloudUiState.Success)?.data?.count { !it.seen } ?: 0
    val syncedCloudIds = remember(localProjects) { localProjects.mapNotNull { it.cloudProjectId }.toSet() }
    val totalProjectCount = remember(localProjects, cloudProjects, syncedCloudIds, isGuestMode) {
        if (isGuestMode) {
            localProjects.size
        } else {
            localProjects.size + cloudProjects.count { it.id !in syncedCloudIds }
        }
    }

    DisposableEffect(Unit) {
        onDispose { activeAuthJob?.cancel() }
    }

    LaunchedEffect(currentUser?.uid) {
        authError = null
        authLoading = false
    }

    LaunchedEffect(watermarkPref, snapGuidesPref, defaultZoomPref, defaultResPref, defaultFpsPref, defaultCodecPref, defaultBitratePref) {
        val resHeight = when (defaultResPref) {
            "720p" -> 720
            "4K" -> 2160
            else -> 1080
        }
        editorVm.applyStudioPreferences(
            snapGuides = snapGuidesPref,
            timelineZoom = defaultZoomPref,
            resolutionHeight = resHeight,
            fps = defaultFpsPref,
            videoCodec = defaultCodecPref,
            videoBitrateMbps = defaultBitratePref,
            watermarkEnabled = watermarkPref
        )
    }

    LaunchedEffect(cloudToast) {
        val msg = cloudToast
        if (msg != null && cloudVm != null) {
            snackbarHostState.showSnackbar(msg)
            cloudVm.clearToast()
        }
    }

    // Track migration attempts in this session so failed offline items don't loop endlessly.
    val attemptedMigrations = remember { mutableSetOf<String>() }
    LaunchedEffect(currentUser?.uid, repository, projectsState) {
        val uid = currentUser?.uid ?: return@LaunchedEffect
        val repo = repository ?: return@LaunchedEffect
        val cloudState = projectsState as? CloudUiState.Success ?: return@LaunchedEffect
        val pending = localProjectStore.getPendingMigrationProjects(uid)
            .filter { "$uid|${it.id}" !in attemptedMigrations }
        if (pending.isEmpty()) return@LaunchedEffect

        pending.forEach { attemptedMigrations.add("$uid|${it.id}") }
        val summary = migrateLocalProjectsToCloud(
            uid = uid,
            store = localProjectStore,
            existingCloudProjects = cloudState.data,
            saveCloudProject = { local ->
                repo.saveProject(
                    existingId = null,
                    title = local.title,
                    projectType = local.projectType,
                    aspectRatio = local.aspectRatio,
                    durationMs = local.durationMs,
                    clipCount = local.clipCount,
                    mediaUri = local.mediaUri,
                    accentHex = local.accentHex,
                    adjustmentsSummary = local.adjustmentsSummary,
                    watermarkEnabled = local.watermarkEnabled
                )
            }
        )
        val message = when {
            summary.migrated > 0 && summary.failed == 0 && summary.skippedDuplicates == 0 ->
                "Synced ${summary.migrated} local project(s) to your Google account. Local copies kept safe."
            summary.migrated > 0 || summary.skippedDuplicates > 0 ->
                "Cloud sync complete: ${summary.migrated} migrated, ${summary.skippedDuplicates} already existed, ${summary.failed} deferred. Local copies kept safe."
            summary.failed > 0 ->
                "Could not sync ${summary.failed} local project(s) right now (offline or unavailable). All local copies are safe on device."
            else -> null
        }
        if (message != null) {
            snackbarHostState.showSnackbar(message)
        }
    }

    val saveCurrentProject: (Boolean) -> Unit = { showToast ->
        scope.launch {
            val record = editorVm.buildLocalProjectRecord()
            val saved = localProjectStore.saveOrUpdate(record)
            localProjectStore.clearRecoverySnapshot()
            editorVm.assignProjectId(saved.id)
            editorVm.markProjectSaved(saved.updatedAtMs, if (showToast) "Saved locally on device" else null)

            if (currentUser != null && repository != null) {
                val cloudRes = repository.saveProject(
                    existingId = saved.cloudProjectId,
                    title = saved.title,
                    projectType = saved.projectType,
                    aspectRatio = saved.aspectRatio,
                    durationMs = saved.durationMs,
                    clipCount = saved.clipCount,
                    mediaUri = saved.mediaUri,
                    accentHex = saved.accentHex,
                    adjustmentsSummary = saved.adjustmentsSummary,
                    watermarkEnabled = saved.watermarkEnabled
                )
                cloudRes.onSuccess { cloudId ->
                    localProjectStore.markMigrated(saved.id, currentUser.uid, cloudId)
                    if (showToast) snackbarHostState.showSnackbar("Saved locally & synced to cloud")
                }.onFailure { err ->
                    if (showToast) {
                        val reason = friendlyFirestoreMessage(err, "cloud unavailable")
                        snackbarHostState.showSnackbar("Saved locally on device ($reason)")
                    }
                }
            } else if (showToast) {
                snackbarHostState.showSnackbar("Saved locally on device")
            }
        }
    }

    val triggerOptionalGoogleSignIn: () -> Unit = {
        when {
            authLoading -> Unit
            firebaseConfigWarning != null -> {
                authError = firebaseConfigWarning
                scope.launch { snackbarHostState.showSnackbar(firebaseConfigWarning) }
            }
            credentialManager == null -> {
                val msg = "Google Credential Manager is unavailable on this device. You can keep editing in Guest Mode."
                authError = msg
                scope.launch { snackbarHostState.showSnackbar(msg) }
            }
            else -> {
                activeAuthJob?.cancel()
                authError = null
                authLoading = true
                activeAuthJob = onGoogleSignInClicked(
                    context = context,
                    credentialManager = credentialManager,
                    onAuthSuccess = { user ->
                        authLoading = false
                        authError = null
                        onUserSignedIn(user)
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                "Signed in as ${user.displayName?.takeIf { it.isNotBlank() } ?: user.email ?: "Creator"}"
                            )
                        }
                    },
                    onAuthError = { err ->
                        authLoading = false
                        authError = err
                        scope.launch { snackbarHostState.showSnackbar(err) }
                    },
                    onAuthCancelled = { reason ->
                        authLoading = false
                        if (reason != null) {
                            authError =
                                "Google Sign-In cancelled ($reason). If you selected an account, verify your APK's SHA-1 fingerprint is registered in Firebase Console."
                        }
                    },
                    scope = scope
                )
                if (activeAuthJob == null) {
                    authLoading = false
                }
            }
        }
    }

    val triggerOAuthSignIn: (SocialAuthProvider) -> Unit = { provider ->
        if (!authLoading) {
            if (provider == SocialAuthProvider.GOOGLE) {
                triggerOptionalGoogleSignIn()
            } else {
                activeAuthJob?.cancel()
                authError = null
                authLoading = true
                signInWithOAuthProvider(
                    context = context,
                    provider = provider,
                    onAuthSuccess = { user ->
                        authLoading = false
                        authError = null
                        onUserSignedIn(user)
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                "Signed in with ${provider.displayName} as ${user.displayName?.takeIf { it.isNotBlank() } ?: user.email ?: "Creator"}"
                            )
                        }
                    },
                    onAuthError = { err ->
                        authLoading = false
                        authError = err
                        scope.launch { snackbarHostState.showSnackbar(err) }
                    },
                    onAuthCancelled = {
                        authLoading = false
                    }
                )
            }
        }
    }

    val triggerLinkProvider: (SocialAuthProvider) -> Unit = { provider ->
        if (!authLoading) {
            authError = null
            authLoading = true
            linkOAuthProvider(
                context = context,
                provider = provider,
                onLinkSuccess = { updatedUser ->
                    authLoading = false
                    onUserSignedIn(updatedUser)
                    scope.launch {
                        snackbarHostState.showSnackbar("${provider.displayName} account linked successfully.")
                    }
                },
                onLinkError = { err ->
                    authLoading = false
                    authError = err
                    scope.launch { snackbarHostState.showSnackbar(err) }
                }
            )
        }
    }

    LaunchedEffect(context) {
        checkPendingOAuthResult(
            context = context,
            onAuthSuccess = { user ->
                authLoading = false
                authError = null
                onUserSignedIn(user)
            },
            onAuthError = { err ->
                authLoading = false
                authError = err
            }
        )
    }

    val handleSignOut: () -> Unit = {
        activeAuthJob?.cancel()
        authLoading = false
        authError = null
        attemptedMigrations.clear()
        val finish: () -> Unit = {
            onUserSignedOut()
            scope.launch {
                snackbarHostState.showSnackbar("Signed out. Guest Mode active — your local projects remain safe on device.")
            }
        }
        if (credentialManager != null) {
            signOutUser(credentialManager, scope, onSignOutComplete = finish)
        } else {
            try {
                Firebase.auth.signOut()
            } catch (e: Exception) {
                Log.w("ProEditorApp", "FirebaseAuth signOut warning: ${e.message}")
            }
            finish()
        }
    }

    val navBackStack by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStack?.destination?.route ?: ProRoutes.HOME
    val showTopLevelNav = currentRoute in listOf(
        ProRoutes.HOME, ProRoutes.PROJECTS, ProRoutes.AI_TOOLS, ProRoutes.PROFILE
    )

    // Auto-save active local project when user backgrounds the app inside an editor.
    DisposableEffect(lifecycleOwner, currentRoute, autoSavePref) {
        val observer = LifecycleEventObserver { _, event ->
            if (
                event == Lifecycle.Event.ON_STOP &&
                autoSavePref &&
                (currentRoute == ProRoutes.VIDEO_EDITOR || currentRoute == ProRoutes.PHOTO_EDITOR) &&
                editorVm.hasEditableContent()
            ) {
                saveCurrentProject(false)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val navigateBackFromEditor: () -> Unit = {
        if (autoSavePref && editorVm.hasEditableContent()) {
            saveCurrentProject(false)
        }
        navController.popBackStack()
    }

    val palette = LocalStudioPalette.current
    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Transparent)) {
        val isExpanded = maxWidth >= 600.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (isExpanded && showTopLevelNav) {
                GlassNavigationSurface(modifier = Modifier.fillMaxHeight()) {
                NavigationRail(
                    containerColor = androidx.compose.ui.graphics.Color.Transparent,
                    contentColor = palette.textPrimary,
                    modifier = Modifier.fillMaxHeight()
                ) {
                    bottomNavItems.forEach { item ->
                        val selected = currentRoute == item.route
                        NavigationRailItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(item.route) {
                                    launchSingleTop = true
                                }
                            },
                            icon = {
                                Icon(
                                    if (selected) item.selectedIcon else item.unselectedIcon,
                                    contentDescription = item.label
                                )
                            },
                            label = { Text(item.label) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = palette.onPrimary,
                                selectedTextColor = palette.primary,
                                unselectedIconColor = palette.textSecondary,
                                unselectedTextColor = palette.textSecondary,
                                indicatorColor = palette.primary
                            )
                        )
                    }
                }
                }
            }

            Scaffold(
                containerColor = androidx.compose.ui.graphics.Color.Transparent,
                snackbarHost = {
                    SnackbarHost(snackbarHostState) { data ->
                        Snackbar(
                            snackbarData = data,
                            containerColor = palette.cardSurfaceSolid,
                            contentColor = palette.textPrimary,
                            actionColor = palette.primary
                        )
                    }
                },
                bottomBar = {
                    if (!isExpanded && showTopLevelNav) {
                        GlassNavigationSurface(modifier = Modifier.fillMaxWidth()) {
                            NavigationBar(
                                containerColor = androidx.compose.ui.graphics.Color.Transparent,
                                tonalElevation = 0.dp,
                                modifier = Modifier.navigationBarsPadding()
                            ) {
                            bottomNavItems.forEach { item ->
                                val selected = currentRoute == item.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = {
                                        navController.navigate(item.route) {
                                            launchSingleTop = true
                                        }
                                    },
                                    icon = {
                                        Icon(
                                            if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = item.label,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    },
                                    label = { Text(item.label, maxLines = 1) },
                                    modifier = Modifier.testTag("nav_${item.route}"),
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = palette.onPrimary,
                                        selectedTextColor = palette.primary,
                                        unselectedIconColor = palette.textSecondary,
                                        unselectedTextColor = palette.textSecondary,
                                        indicatorColor = palette.primary
                                    )
                                )
                            }
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = if (showTopLevelNav && !isExpanded) innerPadding.calculateBottomPadding() else 0.dp)
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = ProRoutes.HOME
                    ) {
                        composable(ProRoutes.HOME) {
                            HomeDashboardScreen(
                                isGuestMode = isGuestMode,
                                profile = profile,
                                studioConfig = studioConfig,
                                projectsState = projectsState,
                                localProjects = localProjects,
                                unreadNotifications = unreadCount,
                                onOpenVideoStudio = {
                                    editorVm.setProjectMode("VIDEO")
                                    navController.navigate(ProRoutes.VIDEO_EDITOR)
                                },
                                onImportMedia = {
                                    homeVideoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                                },
                                onOpenPhotoStudio = {
                                    editorVm.setProjectMode("PHOTO")
                                    navController.navigate(ProRoutes.PHOTO_EDITOR)
                                },
                                onOpenAiTools = { navController.navigate(ProRoutes.AI_TOOLS) },
                                onOpenEffectsStore = { navController.navigate(ProRoutes.EFFECTS_STORE) },
                                onOpenTemplates = { navController.navigate(ProRoutes.TEMPLATES) },
                                onOpenProjects = { navController.navigate(ProRoutes.PROJECTS) },
                                onOpenLocalProject = { record: LocalProjectRecord ->
                                    editorVm.loadLocalProject(context, record)
                                    navController.navigate(
                                        if (record.projectType == "PHOTO") ProRoutes.PHOTO_EDITOR else ProRoutes.VIDEO_EDITOR
                                    )
                                },
                                onOpenNotifications = { navController.navigate(ProRoutes.CHAT) },
                                onOpenSettings = { navController.navigate(ProRoutes.SETTINGS) },
                                onOpenPremium = { navController.navigate(ProRoutes.PREMIUM) },
                                onOpenAboutCreator = { navController.navigate(ProRoutes.ABOUT_CREATOR) },
                                onApplyTemplate = { tmpl ->
                                    editorVm.applyTemplate(tmpl, context)
                                    navController.navigate(ProRoutes.VIDEO_EDITOR)
                                },
                                onOpenCollab = { navController.navigate(ProRoutes.COMMUNITY) },
                                onOpenUploadXml = { navController.navigate(ProRoutes.XML_IMPORT) },
                                onOpenImportCenter = { navController.navigate(ProRoutes.IMPORT_CENTER) },
                                onOpenMyFonts = { navController.navigate(ProRoutes.MY_FONTS) },
                                onOpenExportHistory = { navController.navigate(ProRoutes.EXPORT_HISTORY) },
                                onOpenEmojiStudio = { navController.navigate(ProRoutes.EMOJI_STUDIO) },
                                onOpenEditDoctor = { navController.navigate(ProRoutes.AI_EDIT_DOCTOR) },
                                onOpenStyleDna = { navController.navigate(ProRoutes.STYLE_DNA) },
                                onOpenEmotionSync = { navController.navigate(ProRoutes.EMOTION_SYNC) },
                                onOpenTimeMachine = { navController.navigate(ProRoutes.TIMELINE_TIME_MACHINE) },
                                onOpenMultiVersion = { navController.navigate(ProRoutes.MULTI_VERSION_STUDIO) }
                            )
                        }

                        composable(ProRoutes.VIDEO_EDITOR) {
                            VideoEditorScreen(
                                state = editorState,
                                editorViewModel = editorVm,
                                onBack = navigateBackFromEditor,
                                onSaveProject = { saveCurrentProject(true) },
                                onSaveCustomPreset = { name, grade ->
                                    scope.launch {
                                        localProjectStore.saveCustomPreset(name, grade)
                                        if (cloudVm != null) {
                                            cloudVm.saveColorPreset(name, grade)
                                        } else {
                                            snackbarHostState.showSnackbar("Saved custom preset \"$name\" locally")
                                        }
                                    }
                                },
                                onOpenExport = {
                                    if (autoSavePref && editorVm.hasEditableContent()) {
                                        saveCurrentProject(false)
                                    }
                                    navController.navigate(ProRoutes.EXPORT)
                                },
                                previewMaxDecodePx = PreviewQuality.fromId(previewQualityPref).maxDecodePx,
                                defaultAudioVolume = defaultAudioVolPref,
                                defaultAudioFadeMs = defaultAudioFadePref,
                                importedFonts = importedFonts,
                                favoriteFontIds = favoriteFontIds,
                                onToggleFavoriteFont = { fontId ->
                                    scope.launch { libraryStore.toggleFavoriteFont(fontId) }
                                },
                                onImportFontUri = { uri, onResult ->
                                    scope.launch {
                                        val res = libraryStore.importFontFromUri(context, uri)
                                        res.fold(
                                            onSuccess = { rec ->
                                                editorVm.postStatusMessage("Imported font \"${rec.displayName}\" (${rec.extension})")
                                                onResult(rec.filePath)
                                            },
                                            onFailure = { err ->
                                                editorVm.postStatusMessage(err.message ?: "Invalid font file")
                                                onResult(null)
                                            }
                                        )
                                    }
                                },
                                onOpenXmlImportScreen = { navController.navigate(ProRoutes.XML_IMPORT) },
                                onOpenTemplates = { navController.navigate(ProRoutes.TEMPLATES) },
                                onOpenAiLab = { navController.navigate(ProRoutes.AI_TOOLS) },
                                emojiStore = emojiStore,
                                onOpenEmojiStudio = { navController.navigate(ProRoutes.EMOJI_STUDIO) },
                                defaultEmojiStyle = emojiStylePref,
                                onChangeEmojiStyle = { mode ->
                                    scope.launch { prefs.setEmojiStyleMode(mode) }
                                },
                                onOpenTimeMachine = { navController.navigate(ProRoutes.TIMELINE_TIME_MACHINE) },
                                onOpenMultiVersion = { navController.navigate(ProRoutes.MULTI_VERSION_STUDIO) }
                            )
                        }

                        composable(ProRoutes.PHOTO_EDITOR) {
                            PhotoEditorScreen(
                                state = editorState,
                                editorViewModel = editorVm,
                                onBack = navigateBackFromEditor,
                                onSaveProject = { saveCurrentProject(true) },
                                onSaveCustomPreset = { name, grade ->
                                    scope.launch {
                                        localProjectStore.saveCustomPreset(name, grade)
                                        if (cloudVm != null) {
                                            cloudVm.saveColorPreset(name, grade)
                                        } else {
                                            snackbarHostState.showSnackbar("Saved custom preset \"$name\" locally")
                                        }
                                    }
                                },
                                onOpenExport = {
                                    if (autoSavePref && editorVm.hasEditableContent()) {
                                        saveCurrentProject(false)
                                    }
                                    navController.navigate(ProRoutes.EXPORT)
                                },
                                onOpenAiTools = { navController.navigate(ProRoutes.AI_TOOLS) }
                            )
                        }

                        composable(ProRoutes.AI_TOOLS) {
                            AiToolsCenterScreen(
                                aiCredits = profile?.aiCredits ?: 25L,
                                textState = aiTextState,
                                gradeState = aiGradeState,
                                imageState = aiImageState,
                                aiViewModel = aiVm,
                                onConsumeCredit = { cloudVm?.consumeCreditIfAvailable() },
                                onApplySuggestedGrade = { grade ->
                                    editorVm.setGrade(grade, context, recordUndo = true)
                                    navController.navigate(ProRoutes.PHOTO_EDITOR)
                                },
                                onLoadGeneratedBitmapToPhotoStudio = { bmp ->
                                    editorVm.setDirectPhotoBitmap(context, bmp, "AI Generated Image")
                                    navController.navigate(ProRoutes.PHOTO_EDITOR)
                                },
                                onBack = { navController.popBackStack() },
                                enhanceState = aiEnhanceState,
                                bgRemovalState = aiBgRemovalState,
                                captionsState = aiCaptionsState,
                                importedFonts = importedFonts,
                                onAddCaptionLayersToTimeline = { layers ->
                                    editorVm.addStudioLayersBatch(layers, context)
                                    navController.navigate(ProRoutes.VIDEO_EDITOR)
                                },
                                onOpenEditDoctor = { navController.navigate(ProRoutes.AI_EDIT_DOCTOR) },
                                onOpenStyleDna = { navController.navigate(ProRoutes.STYLE_DNA) },
                                onOpenEmotionSync = { navController.navigate(ProRoutes.EMOTION_SYNC) }
                            )
                        }

                        composable(ProRoutes.EFFECTS_STORE) {
                            EffectsAndFiltersStoreScreen(
                                customPresets = mergedPresets,
                                onBack = { navController.popBackStack() },
                                onApplyFilter = { filter ->
                                    editorVm.applyFilter(filter, context)
                                    navController.navigate(
                                        if (editorState.projectType == "PHOTO") ProRoutes.PHOTO_EDITOR else ProRoutes.VIDEO_EDITOR
                                    )
                                }
                            )
                        }

                        composable(ProRoutes.TEMPLATES) {
                            TemplatesLibraryScreen(
                                onBack = { navController.popBackStack() },
                                onSelectTemplate = { tmpl ->
                                    editorVm.applyTemplate(tmpl, context)
                                    navController.navigate(ProRoutes.VIDEO_EDITOR)
                                },
                                userTemplates = userTemplates,
                                onDeleteUserTemplate = { id ->
                                    scope.launch { libraryStore.deleteUserTemplate(id) }
                                }
                            )
                        }

                        composable(ProRoutes.PROJECTS) {
                            MyProjectsScreen(
                                isGuestMode = isGuestMode,
                                projectsState = projectsState,
                                localProjects = localProjects,
                                onBack = { navController.popBackStack() },
                                onNewVideo = {
                                    editorVm.setProjectMode("VIDEO")
                                    navController.navigate(ProRoutes.VIDEO_EDITOR)
                                },
                                onNewPhoto = {
                                    editorVm.setProjectMode("PHOTO")
                                    navController.navigate(ProRoutes.PHOTO_EDITOR)
                                },
                                onOpenLocalProject = { record ->
                                    editorVm.loadLocalProject(context, record)
                                    navController.navigate(
                                        if (record.projectType == "PHOTO") ProRoutes.PHOTO_EDITOR else ProRoutes.VIDEO_EDITOR
                                    )
                                },
                                onRenameLocalProject = { id, newTitle ->
                                    scope.launch {
                                        val res = localProjectStore.rename(id, newTitle)
                                        val msg = res.fold(
                                            onSuccess = { "Renamed project to \"${it.title}\"" },
                                            onFailure = { it.message ?: "Could not rename project." }
                                        )
                                        snackbarHostState.showSnackbar(msg)
                                    }
                                },
                                onDuplicateLocalProject = { id ->
                                    scope.launch {
                                        val res = localProjectStore.duplicate(id)
                                        val msg = res.fold(
                                            onSuccess = { "Duplicated \"${it.title}\"" },
                                            onFailure = { it.message ?: "Could not duplicate project." }
                                        )
                                        snackbarHostState.showSnackbar(msg)
                                    }
                                },
                                onDeleteLocalProject = { id ->
                                    scope.launch {
                                        val res = localProjectStore.delete(id)
                                        val msg = res.fold(
                                            onSuccess = { "Local project deleted" },
                                            onFailure = { it.message ?: "Could not delete project." }
                                        )
                                        snackbarHostState.showSnackbar(msg)
                                    }
                                },
                                onDeleteCloudProject = { id -> cloudVm?.deleteProject(id) },
                                onOpenUploadXml = { navController.navigate(ProRoutes.XML_IMPORT) },
                                showBackButton = false
                            )
                        }

                        composable(ProRoutes.EXPORT) {
                            ExportScreen(
                                state = editorState,
                                editorViewModel = editorVm,
                                onExportSuccessNotify = { msg ->
                                    if (cloudVm != null) {
                                        cloudVm.addExportNotification(msg)
                                    } else {
                                        scope.launch { snackbarHostState.showSnackbar("Export Complete: $msg") }
                                    }
                                },
                                onBack = { navController.popBackStack() },
                                onExportRecorded = { rec ->
                                    scope.launch { libraryStore.recordExport(rec) }
                                },
                                onOpenEditDoctor = { navController.navigate(ProRoutes.AI_EDIT_DOCTOR) }
                            )
                        }

                        composable(ProRoutes.COMMUNITY) {
                            CreatorCommunityScreen(
                                isGuestMode = isGuestMode,
                                postsState = postsState,
                                cloudVm = cloudVm,
                                onOpenChat = { navController.navigate(ProRoutes.CHAT) },
                                onSignInWithGoogle = triggerOptionalGoogleSignIn,
                                authLoading = authLoading,
                                authError = authError
                            )
                        }

                        composable(ProRoutes.CHAT) {
                            ChatAndNotificationsScreen(
                                isGuestMode = isGuestMode,
                                messagesState = messagesState,
                                notificationsState = notificationsState,
                                onSendMessage = { to, body -> cloudVm?.sendMessage(to, body) },
                                onSignInWithGoogle = triggerOptionalGoogleSignIn,
                                onBack = { navController.popBackStack() },
                                authLoading = authLoading,
                                authError = authError
                            )
                        }

                        composable(ProRoutes.PROFILE) {
                            UserProfileScreen(
                                isGuestMode = isGuestMode,
                                profile = profile,
                                email = currentUser?.email.orEmpty(),
                                projectCount = totalProjectCount,
                                adminAccess = adminAccess,
                                authLoading = authLoading,
                                authError = authError,
                                firebaseConfigWarning = firebaseConfigWarning,
                                onUpdateProfile = { name, handle, bio, wm ->
                                    cloudVm?.updateProfile(name, handle, bio, wm)
                                    scope.launch { prefs.setWatermarkEnabled(wm) }
                                },
                                onOpenPremium = { navController.navigate(ProRoutes.PREMIUM) },
                                onOpenSettings = { navController.navigate(ProRoutes.SETTINGS) },
                                onOpenAboutCreator = { navController.navigate(ProRoutes.ABOUT_CREATOR) },
                                onOpenAdmin = { navController.navigate(ProRoutes.ADMIN) },
                                onSignInWithGoogle = triggerOptionalGoogleSignIn,
                                onSignOut = handleSignOut,
                                onOpenMyImports = { navController.navigate(ProRoutes.IMPORT_CENTER) },
                                onOpenMyFonts = { navController.navigate(ProRoutes.MY_FONTS) },
                                onOpenMyTemplates = { navController.navigate(ProRoutes.TEMPLATES) },
                                onOpenExportHistory = { navController.navigate(ProRoutes.EXPORT_HISTORY) },
                                photoUrl = currentUser?.photoUrl?.toString(),
                                isEmailVerified = currentUser?.isEmailVerified == true,
                                linkedProviderIds = getLinkedProviderIds(currentUser),
                                onSignInWithProvider = triggerOAuthSignIn,
                                onLinkProvider = triggerLinkProvider,
                                onOpenEmojiStudio = { navController.navigate(ProRoutes.EMOJI_STUDIO) }
                            )
                        }

                        composable(ProRoutes.PREMIUM) {
                            PremiumMembershipScreen(onBack = { navController.popBackStack() })
                        }

                        composable(ProRoutes.SETTINGS) {
                            SettingsAndHelpScreen(
                                isGuestMode = isGuestMode,
                                watermarkEnabled = watermarkPref,
                                autoSaveEnabled = autoSavePref,
                                hapticsEnabled = hapticsPref,
                                previewQualityId = previewQualityPref,
                                defaultSnapGuides = snapGuidesPref,
                                defaultTimelineZoom = defaultZoomPref,
                                defaultAudioVolume = defaultAudioVolPref,
                                defaultAudioFadeMs = defaultAudioFadePref,
                                defaultResolution = defaultResPref,
                                defaultFps = defaultFpsPref,
                                defaultVideoCodec = defaultCodecPref,
                                defaultVideoBitrateMbps = defaultBitratePref,
                                localProjectCount = localProjects.size,
                                authLoading = authLoading,
                                authError = authError,
                                firebaseConfigWarning = firebaseConfigWarning,
                                onToggleWatermark = { enabled ->
                                    scope.launch { prefs.setWatermarkEnabled(enabled) }
                                    editorVm.updateExportSettings(editorState.exportSettings.copy(includeCreatorWatermark = enabled), context)
                                },
                                onToggleAutoSave = { enabled -> scope.launch { prefs.setAutoSaveEnabled(enabled) } },
                                onToggleHaptics = { enabled -> scope.launch { prefs.setHapticsEnabled(enabled) } },
                                onSelectPreviewQuality = { q -> scope.launch { prefs.setPreviewQuality(q) } },
                                onToggleSnapGuides = { enabled ->
                                    scope.launch { prefs.setDefaultSnapGuides(enabled) }
                                    editorVm.setSnapGuidesEnabled(enabled)
                                },
                                onChangeTimelineZoom = { z ->
                                    scope.launch { prefs.setDefaultTimelineZoom(z) }
                                    editorVm.setTimelineZoom(z)
                                },
                                onChangeAudioVolume = { v -> scope.launch { prefs.setDefaultAudioVolume(v) } },
                                onChangeAudioFadeMs = { ms -> scope.launch { prefs.setDefaultAudioFadeMs(ms) } },
                                onChangeDefaultResolution = { res -> scope.launch { prefs.setDefaultResolution(res) } },
                                onChangeDefaultFps = { fps -> scope.launch { prefs.setDefaultFps(fps) } },
                                onChangeDefaultCodec = { codec -> scope.launch { prefs.setDefaultVideoCodec(codec) } },
                                onChangeDefaultBitrateMbps = { mbps -> scope.launch { prefs.setDefaultVideoBitrateMbps(mbps) } },
                                onCacheCleared = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
                                onSignInWithGoogle = triggerOptionalGoogleSignIn,
                                onSignOut = handleSignOut,
                                onOpenAboutCreator = { navController.navigate(ProRoutes.ABOUT_CREATOR) },
                                onBack = { navController.popBackStack() },
                                appearance = appearance,
                                onApplyTheme = { themeId ->
                                    scope.launch {
                                        appearanceStore.applyTheme(themeId)
                                        snackbarHostState.showSnackbar("Applied theme: ${com.example.ui.theme.StudioThemeCatalog.byId(themeId).name}")
                                    }
                                },
                                onSelectBuiltInWallpaper = { wpId ->
                                    scope.launch {
                                        appearanceStore.applyBuiltInWallpaper(wpId)
                                        snackbarHostState.showSnackbar("Wallpaper updated")
                                    }
                                },
                                onImportWallpaperUri = { uri ->
                                    scope.launch {
                                        val res = appearanceStore.importWallpaperFromUri(uri)
                                        res.fold(
                                            onSuccess = { snackbarHostState.showSnackbar("Custom wallpaper applied") },
                                            onFailure = { snackbarHostState.showSnackbar(it.message ?: "Failed to import wallpaper") }
                                        )
                                    }
                                },
                                onUpdateWallpaperAdjustments = { op, bl, br, ov ->
                                    scope.launch {
                                        appearanceStore.updateWallpaperAdjustments(op, bl, br, ov)
                                    }
                                },
                                onRemoveCustomWallpaper = {
                                    scope.launch {
                                        appearanceStore.removeCustomWallpaper()
                                        snackbarHostState.showSnackbar("Custom wallpaper removed")
                                    }
                                },
                                onResetWallpaper = {
                                    scope.launch {
                                        appearanceStore.resetWallpaperToDefault()
                                        snackbarHostState.showSnackbar("Wallpaper reset to theme default")
                                    }
                                },
                                onSaveAppearance = { updated ->
                                    scope.launch {
                                        appearanceStore.saveAppearance(updated)
                                        snackbarHostState.showSnackbar("Appearance settings saved")
                                    }
                                },
                                onResetAllAppearanceDefaults = {
                                    scope.launch {
                                        appearanceStore.resetAllToDefaults()
                                        snackbarHostState.showSnackbar("Restored Midnight Violet defaults")
                                    }
                                },
                                userDisplayName = currentUser?.displayName ?: profile?.displayName,
                                userEmail = currentUser?.email,
                                userPhotoUrl = currentUser?.photoUrl?.toString(),
                                userEmailVerified = currentUser?.isEmailVerified == true,
                                appLanguage = appLanguagePref,
                                privacyLocalOnly = privacyLocalOnlyPref,
                                crashRecoveryEnabled = crashRecoveryPref,
                                notifyExports = notifyExportsPref,
                                notifyAutoSave = notifyAutoSavePref,
                                notifyCommunity = notifyCommunityPref,
                                onChangeAppLanguage = { code ->
                                    scope.launch {
                                        prefs.setAppLanguage(code)
                                        snackbarHostState.showSnackbar("Studio language preference updated")
                                    }
                                },
                                onTogglePrivacyLocalOnly = { enabled ->
                                    scope.launch { prefs.setPrivacyLocalOnly(enabled) }
                                },
                                onToggleCrashRecovery = { enabled ->
                                    scope.launch { prefs.setCrashRecoveryEnabled(enabled) }
                                },
                                onToggleNotifyExports = { enabled ->
                                    scope.launch { prefs.setNotifyExports(enabled) }
                                },
                                onToggleNotifyAutoSave = { enabled ->
                                    scope.launch { prefs.setNotifyAutoSave(enabled) }
                                },
                                onToggleNotifyCommunity = { enabled ->
                                    scope.launch { prefs.setNotifyCommunity(enabled) }
                                },
                                onOpenEmojiStudio = { navController.navigate(ProRoutes.EMOJI_STUDIO) },
                                defaultEmojiStyle = emojiStylePref,
                                onChangeEmojiStyle = { mode ->
                                    scope.launch {
                                        prefs.setEmojiStyleMode(mode)
                                        val label = com.example.data.EmojiStyleMode.fromId(mode).label
                                        snackbarHostState.showSnackbar("Default emoji style set to $label")
                                    }
                                },
                                doctorAutoScan = doctorAutoScanPref,
                                doctorAllowAutoFix = doctorAllowAutoFixPref,
                                doctorReportCount = doctorReportHistory.size,
                                styleAutoExtractGrade = styleAutoExtractGradePref,
                                styleProfileCount = styleDnaProfiles.size,
                                defaultEmotionCategory = defaultEmotionCategoryPref,
                                emotionAutoAnalyze = emotionAutoAnalyzePref,
                                emotionBeatSync = emotionBeatSyncPref,
                                emotionAnimationIntensity = emotionIntensityPref,
                                emotionApplyGrade = emotionApplyGradePref,
                                onToggleDoctorAutoScan = { enabled ->
                                    scope.launch { prefs.setDoctorAutoScan(enabled) }
                                },
                                onToggleDoctorAllowAutoFix = { enabled ->
                                    scope.launch { prefs.setDoctorAllowAutoFix(enabled) }
                                },
                                onClearDoctorHistory = {
                                    scope.launch {
                                        featuresStore.clearAllReports()
                                        snackbarHostState.showSnackbar("Cleared AI Edit Doctor history")
                                    }
                                },
                                onToggleStyleAutoExtractGrade = { enabled ->
                                    scope.launch { prefs.setStyleAutoExtractGrade(enabled) }
                                },
                                onChangeDefaultEmotionCategory = { id ->
                                    scope.launch { prefs.setDefaultEmotionCategory(id) }
                                },
                                onToggleEmotionAutoAnalyze = { enabled ->
                                    scope.launch { prefs.setEmotionAutoAnalyze(enabled) }
                                },
                                onToggleEmotionBeatSync = { enabled ->
                                    scope.launch { prefs.setEmotionBeatSync(enabled) }
                                },
                                onChangeEmotionIntensity = { value ->
                                    scope.launch { prefs.setEmotionAnimationIntensity(value) }
                                },
                                onToggleEmotionApplyGrade = { enabled ->
                                    scope.launch { prefs.setEmotionApplyGrade(enabled) }
                                },
                                onOpenEditDoctor = { navController.navigate(ProRoutes.AI_EDIT_DOCTOR) },
                                onOpenStyleDna = { navController.navigate(ProRoutes.STYLE_DNA) },
                                onOpenEmotionSync = { navController.navigate(ProRoutes.EMOTION_SYNC) },
                                onOpenTimeMachine = { navController.navigate(ProRoutes.TIMELINE_TIME_MACHINE) },
                                onOpenMultiVersion = { navController.navigate(ProRoutes.MULTI_VERSION_STUDIO) }
                            )
                        }

                        composable(ProRoutes.ABOUT_CREATOR) {
                            AboutDeveloperScreen(onBack = { navController.popBackStack() })
                        }

                        composable(ProRoutes.ADMIN) {
                            AdminDashboardScreen(
                                adminAccess = adminAccess,
                                reportsState = adminReportsState,
                                usersState = adminUsersState,
                                studioConfig = studioConfig,
                                onResolveReport = { id, status -> cloudVm?.resolveReportAsAdmin(id, status) },
                                onUpdateStudioConfig = { ann, feat, wm -> cloudVm?.updateStudioConfigAsAdmin(ann, feat, wm) },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable(ProRoutes.IMPORT_CENTER) {
                            ImportCenterScreen(
                                libraryStore = libraryStore,
                                imports = importedAssets,
                                onBack = { navController.popBackStack() },
                                onOpenXmlImport = { navController.navigate(ProRoutes.XML_IMPORT) },
                                onOpenMyFonts = { navController.navigate(ProRoutes.MY_FONTS) },
                                onOpenVideoWithUri = { uri ->
                                    editorVm.setProjectMode("VIDEO")
                                    editorVm.importVideoUri(context, uri)
                                    navController.navigate(ProRoutes.VIDEO_EDITOR)
                                },
                                onOpenPhotoWithUri = { uri ->
                                    editorVm.setProjectMode("PHOTO")
                                    editorVm.loadPhotoUri(context, uri)
                                    navController.navigate(ProRoutes.PHOTO_EDITOR)
                                },
                                onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                            )
                        }

                        composable(ProRoutes.MY_FONTS) {
                            MyFontsScreen(
                                libraryStore = libraryStore,
                                fonts = importedFonts,
                                onBack = { navController.popBackStack() },
                                onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                            )
                        }

                        composable(ProRoutes.EXPORT_HISTORY) {
                            ExportHistoryScreen(
                                libraryStore = libraryStore,
                                exports = exportHistory,
                                onBack = { navController.popBackStack() },
                                onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                            )
                        }

                        composable(ProRoutes.XML_IMPORT) {
                            XmlImportScreen(
                                libraryStore = libraryStore,
                                onBack = { navController.popBackStack() },
                                onImportAndOpenProject = { record ->
                                    scope.launch {
                                        val saved = localProjectStore.saveOrUpdate(
                                            record.copy(id = if (record.id.startsWith("xml_")) record.id else "xml_${record.id}")
                                        )
                                        editorVm.loadLocalProject(context, saved)
                                        navController.navigate(ProRoutes.VIDEO_EDITOR)
                                    }
                                },
                                onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                            )
                        }

                        composable(ProRoutes.EMOJI_STUDIO) {
                            val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
                            CustomEmojiStudioScreen(
                                store = emojiStore,
                                onBack = { navController.popBackStack() },
                                onAddStickerToEditor = { asset ->
                                    editorVm.setProjectMode("VIDEO")
                                    editorVm.addCustomEmojiStickerLayer(asset)
                                    scope.launch { emojiStore.recordRecentlyUsed(asset.id) }
                                    navController.navigate(ProRoutes.VIDEO_EDITOR)
                                },
                                onCopyInlineToken = { token ->
                                    clipboard.setText(androidx.compose.ui.text.AnnotatedString(token))
                                    scope.launch { snackbarHostState.showSnackbar("Copied $token — paste in Text Studio") }
                                },
                                defaultEmojiStyle = emojiStylePref,
                                onChangeEmojiStyle = { mode ->
                                    scope.launch { prefs.setEmojiStyleMode(mode) }
                                },
                                onAddIosStickerToEditor = { entry ->
                                    editorVm.setProjectMode("VIDEO")
                                    editorVm.addIosEmojiStickerLayer(context, entry)
                                    scope.launch { emojiStore.recordRecentlyUsed("ios:${entry.id}") }
                                    navController.navigate(ProRoutes.VIDEO_EDITOR)
                                }
                            )
                        }

                        composable(ProRoutes.AI_EDIT_DOCTOR) {
                            val enabledCategories = remember(doctorCategoriesCsvPref) {
                                val parsed = doctorCategoriesCsvPref
                                    .split(",")
                                    .mapNotNull { token ->
                                        DoctorCategory.entries.firstOrNull { it.name == token.trim() }
                                    }
                                    .toSet()
                                parsed.ifEmpty { DoctorCategory.entries.toSet() }
                            }
                            AiEditDoctorScreen(
                                editorState = editorState,
                                featuresStore = featuresStore,
                                enabledCategories = enabledCategories,
                                autoScanOnOpen = doctorAutoScanPref,
                                allowAutoFix = doctorAllowAutoFixPref,
                                onApplyFix = { fix ->
                                    editorVm.applyDoctorFix(fix)
                                    scope.launch { snackbarHostState.showSnackbar(fix.summary) }
                                },
                                onUndoLastFix = { editorVm.undo() },
                                onJumpToTimelineMs = { ms ->
                                    editorVm.seekToPosition(ms)
                                    navController.navigate(ProRoutes.VIDEO_EDITOR)
                                },
                                onProceedToExport = { navController.navigate(ProRoutes.EXPORT) },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable(ProRoutes.STYLE_DNA) {
                            StyleDnaStudioScreen(
                                store = styleDnaStore,
                                editorState = editorState,
                                defaultStyleId = defaultStyleDnaIdPref,
                                onSetDefaultStyle = { id ->
                                    scope.launch {
                                        prefs.setDefaultStyleDnaId(id)
                                        snackbarHostState.showSnackbar("Default Style DNA updated")
                                    }
                                },
                                onApplyStyle = { profile, opts ->
                                    val result = editorVm.applyStyleDna(profile, opts)
                                    scope.launch { snackbarHostState.showSnackbar(result.appliedSummary) }
                                    result
                                },
                                onUndo = { editorVm.undo() },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable(ProRoutes.EMOTION_SYNC) {
                            EmotionSyncStudioScreen(
                                presetStore = emotionPresetStore,
                                editorState = editorState,
                                defaultEmotionId = defaultEmotionCategoryPref,
                                autoAnalyzeText = emotionAutoAnalyzePref,
                                beatSyncEnabled = emotionBeatSyncPref,
                                defaultAnimationIntensity = emotionIntensityPref,
                                defaultApplyGrade = emotionApplyGradePref,
                                onApplySuggestions = { plan, selectedIds, applyGrade, applyTransitions ->
                                    editorVm.applyEmotionSyncPlan(plan, selectedIds, applyGrade, applyTransitions)
                                    scope.launch {
                                        snackbarHostState.showSnackbar("Applied ${selectedIds.size} Emotion Sync suggestion(s)")
                                    }
                                },
                                onUndo = { editorVm.undo() },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable(ProRoutes.TIMELINE_TIME_MACHINE) {
                            TimelineTimeMachineScreen(
                                editorState = editorState,
                                onRecordCheckpoint = { label ->
                                    val entry = editorVm.recordTimeMachineCheckpoint(label = label, category = "MANUAL")
                                    scope.launch {
                                        snackbarHostState.showSnackbar("Saved checkpoint \"${entry.label}\"")
                                    }
                                },
                                onRestoreEntry = { entryId ->
                                    val ok = editorVm.restoreHistoryEntry(entryId, context)
                                    scope.launch {
                                        snackbarHostState.showSnackbar(
                                            if (ok) "Timeline restored (Undo available)" else "Unable to restore checkpoint"
                                        )
                                    }
                                },
                                onDeleteEntry = { entryId -> editorVm.deleteHistoryEntry(entryId) },
                                onClearHistory = { editorVm.clearProjectHistory() },
                                onUndo = { editorVm.undo(context) },
                                onRedo = { editorVm.redo(context) },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable(ProRoutes.MULTI_VERSION_STUDIO) {
                            val activeRecord = editorVm.buildLocalProjectRecord()
                            val parentId = activeRecord.id
                            var versions by remember(parentId) {
                                mutableStateOf(projectVersionStore.listVersions(parentId))
                            }
                            MultiVersionStudioScreen(
                                editorState = editorState,
                                versions = versions,
                                onCreateVersion = { name, notes ->
                                    val created = projectVersionStore.createVersion(
                                        parentProjectId = parentId,
                                        name = name,
                                        notes = notes,
                                        snapshot = editorVm.buildLocalProjectRecord()
                                    )
                                    versions = projectVersionStore.listVersions(parentId)
                                    scope.launch { snackbarHostState.showSnackbar("Created \"${created.name}\"") }
                                },
                                onDuplicateVersion = { versionId ->
                                    val copy = projectVersionStore.duplicateVersion(parentId, versionId)
                                    versions = projectVersionStore.listVersions(parentId)
                                    if (copy != null) {
                                        scope.launch { snackbarHostState.showSnackbar("Duplicated as \"${copy.name}\"") }
                                    }
                                },
                                onRenameVersion = { versionId, newName, newNotes ->
                                    projectVersionStore.renameVersion(parentId, versionId, newName, newNotes)
                                    versions = projectVersionStore.listVersions(parentId)
                                    scope.launch { snackbarHostState.showSnackbar("Renamed version to \"$newName\"") }
                                },
                                onDeleteVersion = { versionId ->
                                    projectVersionStore.deleteVersion(parentId, versionId)
                                    versions = projectVersionStore.listVersions(parentId)
                                    scope.launch { snackbarHostState.showSnackbar("Deleted version") }
                                },
                                onSwitchVersion = { versionId, autoBackup ->
                                    val res = projectVersionStore.switchToVersion(
                                        parentProjectId = parentId,
                                        targetVersionId = versionId,
                                        activeSnapshot = editorVm.buildLocalProjectRecord(),
                                        backupActiveSnapshot = autoBackup
                                    )
                                    if (res != null) {
                                        editorVm.loadLocalProject(context, res.targetVersion.snapshot)
                                        versions = projectVersionStore.listVersions(parentId)
                                        scope.launch {
                                            val suffix = if (res.autoBackupVersion != null) " (active work backed up)" else ""
                                            snackbarHostState.showSnackbar("Switched to \"${res.targetVersion.name}\"$suffix")
                                        }
                                    }
                                },
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }
                }
            }
        }
    }
}
