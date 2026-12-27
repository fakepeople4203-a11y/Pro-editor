package com.example.navigation

import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MovieCreation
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.core.StudioPreferences
import com.example.core.isUserAdmin
import com.example.core.signOutUser
import com.example.data.ProEditorRepository
import com.example.ui.screens.AboutDeveloperScreen
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.AiToolsCenterScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ChatAndNotificationsScreen
import com.example.ui.screens.CreatorCommunityScreen
import com.example.ui.screens.EffectsAndFiltersStoreScreen
import com.example.ui.screens.ExportScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.MyProjectsScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PhotoEditorScreen
import com.example.ui.screens.PremiumMembershipScreen
import com.example.ui.screens.SettingsAndHelpScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.TemplatesLibraryScreen
import com.example.ui.screens.UserProfileScreen
import com.example.ui.screens.VideoEditorScreen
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
import kotlinx.coroutines.awaitCancellation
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
}

private data class TopNavItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val bottomNavItems = listOf(
    TopNavItem(ProRoutes.HOME, "Home", Icons.Filled.Home, Icons.Outlined.Home),
    TopNavItem(ProRoutes.VIDEO_EDITOR, "Studio", Icons.Filled.MovieCreation, Icons.Outlined.MovieCreation),
    TopNavItem(ProRoutes.AI_TOOLS, "AI Lab", Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome),
    TopNavItem(ProRoutes.COMMUNITY, "Feed", Icons.Filled.Explore, Icons.Outlined.Explore),
    TopNavItem(ProRoutes.PROFILE, "Profile", Icons.Filled.Person, Icons.Outlined.Person)
)

@Composable
fun ProEditorAppRoot() {
    val context = LocalContext.current
    val prefs = remember(context) { StudioPreferences(context) }
    val onboardingDone by prefs.onboardingCompleted.collectAsStateWithLifecycle(initialValue = false)
    val scope = rememberCoroutineScope()

    var showSplash by remember { mutableStateOf(true) }
    var currentUser by remember { mutableStateOf<FirebaseUser?>(null) }
    var firebaseConfigWarning by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        withFrameNanos {}
        val auth = try {
            if (FirebaseApp.getApps(context).isEmpty()) {
                FirebaseApp.initializeApp(context)
            }
            if (FirebaseApp.getApps(context).isEmpty()) {
                firebaseConfigWarning =
                    "Firebase is not configured for this build. Add a valid google-services.json and rebuild to enable Google Sign-In and cloud sync."
                Log.w("ProEditorApp", "FirebaseApp is not initialized; skipping AuthStateListener.")
                return@LaunchedEffect
            }
            Firebase.auth
        } catch (e: Exception) {
            firebaseConfigWarning =
                "Firebase could not initialize in this build. Please verify google-services.json configuration."
            Log.e("ProEditorApp", "Failed to initialize FirebaseAuth", e)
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

    val activeUser = currentUser
    when {
        showSplash -> SplashScreen(onFinished = { showSplash = false })
        !onboardingDone -> OnboardingScreen(
            onComplete = { scope.launch { prefs.setOnboardingCompleted(true) } }
        )
        activeUser == null -> AuthScreen(
            configWarning = firebaseConfigWarning,
            onAuthSuccess = {
                currentUser = try {
                    if (FirebaseApp.getApps(context).isNotEmpty()) Firebase.auth.currentUser else null
                } catch (e: Exception) {
                    Log.e("ProEditorApp", "Failed to read authenticated Firebase user", e)
                    null
                }
            }
        )
        else -> {
            key(activeUser.uid) {
                AuthenticatedStudioShell(user = activeUser, prefs = prefs)
            }
        }
    }
}

@Composable
private fun AuthenticatedStudioShell(
    user: FirebaseUser,
    prefs: StudioPreferences
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val repository = remember(context) { ProEditorRepository(context) }
    val adminAccess = remember(user) { isUserAdmin(user) }

    val cloudVm: CloudStudioViewModel = viewModel(
        key = user.uid,
        factory = CloudStudioViewModel.factory(
            repository = repository,
            uid = user.uid,
            displayName = user.displayName.orEmpty(),
            email = user.email.orEmpty(),
            adminAccess = adminAccess
        )
    )
    val editorVm: EditorViewModel = viewModel(key = "editor_${user.uid}")
    val aiVm: AiToolsViewModel = viewModel(key = "ai_${user.uid}")

    val editorState by editorVm.state.collectAsStateWithLifecycle()
    val profileState by cloudVm.profileState.collectAsStateWithLifecycle()
    val projectsState by cloudVm.projectsState.collectAsStateWithLifecycle()
    val presetsState by cloudVm.presetsState.collectAsStateWithLifecycle()
    val postsState by cloudVm.communityPostsState.collectAsStateWithLifecycle()
    val messagesState by cloudVm.messagesState.collectAsStateWithLifecycle()
    val notificationsState by cloudVm.notificationsState.collectAsStateWithLifecycle()
    val studioConfigState by cloudVm.studioConfigState.collectAsStateWithLifecycle()
    val adminReportsState by cloudVm.adminReportsState.collectAsStateWithLifecycle()
    val adminUsersState by cloudVm.adminUsersState.collectAsStateWithLifecycle()

    val aiTextState by aiVm.textState.collectAsStateWithLifecycle()
    val aiGradeState by aiVm.gradeState.collectAsStateWithLifecycle()
    val aiImageState by aiVm.imageState.collectAsStateWithLifecycle()

    val cloudToast by cloudVm.toastMessage.collectAsStateWithLifecycle()
    val watermarkPref by prefs.watermarkEnabled.collectAsStateWithLifecycle(initialValue = true)
    val autoSavePref by prefs.autoSaveEnabled.collectAsStateWithLifecycle(initialValue = true)

    val profile = (profileState as? CloudUiState.Success)?.data
    val studioConfig = (studioConfigState as? CloudUiState.Success)?.data
    val customPresets = (presetsState as? CloudUiState.Success)?.data.orEmpty()
    val unreadCount = (notificationsState as? CloudUiState.Success)?.data?.count { !it.seen } ?: 0
    val projectCount = (projectsState as? CloudUiState.Success)?.data?.size ?: 0

    LaunchedEffect(watermarkPref) {
        editorVm.updateExportSettings(editorState.exportSettings.copy(includeCreatorWatermark = watermarkPref), context)
    }

    LaunchedEffect(cloudToast) {
        cloudToast?.let {
            snackbarHostState.showSnackbar(it)
            cloudVm.clearToast()
        }
    }

    val navBackStack by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStack?.destination?.route ?: ProRoutes.HOME
    val showTopLevelNav = currentRoute in listOf(
        ProRoutes.HOME, ProRoutes.AI_TOOLS, ProRoutes.COMMUNITY, ProRoutes.PROFILE
    )

    val saveCurrentProjectAction = {
        cloudVm.saveProject(
            existingId = editorState.projectId,
            title = editorState.projectTitle,
            projectType = editorState.projectType,
            aspectRatio = editorState.aspectRatio.label,
            durationMs = editorState.totalDurationMs,
            clipCount = editorState.clips.size.toLong(),
            mediaUri = editorState.selectedClip?.uri?.toString() ?: editorState.photoUri?.toString().orEmpty(),
            adjustmentsSummary = editorState.grade.summary(),
            watermarkEnabled = editorState.exportSettings.includeCreatorWatermark
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(ObsidianBlack)) {
        val isExpanded = maxWidth >= 600.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (isExpanded && showTopLevelNav) {
                NavigationRail(
                    containerColor = CharcoalBase,
                    contentColor = TextPrimary,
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
                                selectedIconColor = SkyCyan,
                                selectedTextColor = SkyCyan,
                                unselectedIconColor = TextSecondary,
                                unselectedTextColor = TextSecondary,
                                indicatorColor = ElectricViolet.copy(0.28f)
                            )
                        )
                    }
                }
            }

            Scaffold(
                containerColor = ObsidianBlack,
                snackbarHost = {
                    SnackbarHost(snackbarHostState) { data ->
                        Snackbar(
                            snackbarData = data,
                            containerColor = CharcoalBase,
                            contentColor = TextPrimary
                        )
                    }
                },
                bottomBar = {
                    if (!isExpanded && showTopLevelNav) {
                        NavigationBar(
                            containerColor = CharcoalBase,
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
                                    label = { Text(item.label) },
                                    modifier = Modifier.testTag("nav_${item.route}"),
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = TextPrimary,
                                        selectedTextColor = SkyCyan,
                                        unselectedIconColor = TextSecondary,
                                        unselectedTextColor = TextSecondary,
                                        indicatorColor = ElectricViolet
                                    )
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Box(modifier = Modifier.fillMaxSize().padding(bottom = if (showTopLevelNav && !isExpanded) innerPadding.calculateBottomPadding() else 0.dp)) {
                    NavHost(
                        navController = navController,
                        startDestination = ProRoutes.HOME
                    ) {
                        composable(ProRoutes.HOME) {
                            HomeDashboardScreen(
                                profile = profile,
                                studioConfig = studioConfig,
                                projectsState = projectsState,
                                unreadNotifications = unreadCount,
                                onOpenVideoStudio = {
                                    editorVm.setProjectMode("VIDEO")
                                    navController.navigate(ProRoutes.VIDEO_EDITOR)
                                },
                                onOpenPhotoStudio = {
                                    editorVm.setProjectMode("PHOTO")
                                    navController.navigate(ProRoutes.PHOTO_EDITOR)
                                },
                                onOpenAiTools = { navController.navigate(ProRoutes.AI_TOOLS) },
                                onOpenEffectsStore = { navController.navigate(ProRoutes.EFFECTS_STORE) },
                                onOpenTemplates = { navController.navigate(ProRoutes.TEMPLATES) },
                                onOpenProjects = { navController.navigate(ProRoutes.PROJECTS) },
                                onOpenNotifications = { navController.navigate(ProRoutes.CHAT) },
                                onOpenSettings = { navController.navigate(ProRoutes.SETTINGS) },
                                onOpenPremium = { navController.navigate(ProRoutes.PREMIUM) },
                                onOpenAboutCreator = { navController.navigate(ProRoutes.ABOUT_CREATOR) },
                                onApplyTemplate = { tmpl ->
                                    editorVm.applyTemplate(tmpl, context)
                                    navController.navigate(ProRoutes.VIDEO_EDITOR)
                                }
                            )
                        }

                        composable(ProRoutes.VIDEO_EDITOR) {
                            VideoEditorScreen(
                                state = editorState,
                                editorViewModel = editorVm,
                                onBack = { navController.popBackStack() },
                                onSaveProject = saveCurrentProjectAction,
                                onSaveCustomPreset = { name, grade -> cloudVm.saveColorPreset(name, grade) },
                                onOpenExport = { navController.navigate(ProRoutes.EXPORT) }
                            )
                        }

                        composable(ProRoutes.PHOTO_EDITOR) {
                            PhotoEditorScreen(
                                state = editorState,
                                editorViewModel = editorVm,
                                onBack = { navController.popBackStack() },
                                onSaveProject = saveCurrentProjectAction,
                                onSaveCustomPreset = { name, grade -> cloudVm.saveColorPreset(name, grade) },
                                onOpenExport = { navController.navigate(ProRoutes.EXPORT) },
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
                                onConsumeCredit = { cloudVm.consumeCreditIfAvailable() },
                                onApplySuggestedGrade = { grade ->
                                    editorVm.setGrade(grade, context, recordUndo = true)
                                    navController.navigate(ProRoutes.PHOTO_EDITOR)
                                },
                                onLoadGeneratedBitmapToPhotoStudio = { bmp ->
                                    editorVm.setDirectPhotoBitmap(context, bmp, "AI Generated Image")
                                    navController.navigate(ProRoutes.PHOTO_EDITOR)
                                },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable(ProRoutes.EFFECTS_STORE) {
                            EffectsAndFiltersStoreScreen(
                                customPresets = customPresets,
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
                                }
                            )
                        }

                        composable(ProRoutes.PROJECTS) {
                            MyProjectsScreen(
                                projectsState = projectsState,
                                onBack = { navController.popBackStack() },
                                onNewVideo = {
                                    editorVm.setProjectMode("VIDEO")
                                    navController.navigate(ProRoutes.VIDEO_EDITOR)
                                },
                                onNewPhoto = {
                                    editorVm.setProjectMode("PHOTO")
                                    navController.navigate(ProRoutes.PHOTO_EDITOR)
                                },
                                onDeleteProject = { id -> cloudVm.deleteProject(id) }
                            )
                        }

                        composable(ProRoutes.EXPORT) {
                            ExportScreen(
                                state = editorState,
                                editorViewModel = editorVm,
                                onExportSuccessNotify = { msg -> cloudVm.addExportNotification(msg) },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable(ProRoutes.COMMUNITY) {
                            CreatorCommunityScreen(
                                postsState = postsState,
                                cloudVm = cloudVm,
                                onOpenChat = { navController.navigate(ProRoutes.CHAT) }
                            )
                        }

                        composable(ProRoutes.CHAT) {
                            ChatAndNotificationsScreen(
                                messagesState = messagesState,
                                notificationsState = notificationsState,
                                onSendMessage = { to, body -> cloudVm.sendMessage(to, body) },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable(ProRoutes.PROFILE) {
                            UserProfileScreen(
                                profile = profile,
                                email = user.email.orEmpty(),
                                projectCount = projectCount,
                                adminAccess = adminAccess,
                                onUpdateProfile = { name, handle, bio, wm ->
                                    cloudVm.updateProfile(name, handle, bio, wm)
                                    scope.launch { prefs.setWatermarkEnabled(wm) }
                                },
                                onOpenPremium = { navController.navigate(ProRoutes.PREMIUM) },
                                onOpenSettings = { navController.navigate(ProRoutes.SETTINGS) },
                                onOpenAboutCreator = { navController.navigate(ProRoutes.ABOUT_CREATOR) },
                                onOpenAdmin = { navController.navigate(ProRoutes.ADMIN) },
                                onSignOut = { signOutUser(credentialManager, scope) }
                            )
                        }

                        composable(ProRoutes.PREMIUM) {
                            PremiumMembershipScreen(onBack = { navController.popBackStack() })
                        }

                        composable(ProRoutes.SETTINGS) {
                            SettingsAndHelpScreen(
                                watermarkEnabled = watermarkPref,
                                autoSaveEnabled = autoSavePref,
                                onToggleWatermark = { enabled ->
                                    scope.launch { prefs.setWatermarkEnabled(enabled) }
                                    editorVm.updateExportSettings(editorState.exportSettings.copy(includeCreatorWatermark = enabled), context)
                                },
                                onToggleAutoSave = { enabled -> scope.launch { prefs.setAutoSaveEnabled(enabled) } },
                                onOpenAboutCreator = { navController.navigate(ProRoutes.ABOUT_CREATOR) },
                                onBack = { navController.popBackStack() }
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
                                onResolveReport = { id, status -> cloudVm.resolveReportAsAdmin(id, status) },
                                onUpdateStudioConfig = { ann, feat, wm -> cloudVm.updateStudioConfigAsAdmin(ann, feat, wm) },
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }
                }
            }
        }
    }
}
