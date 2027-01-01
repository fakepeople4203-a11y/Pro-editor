package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Comment
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.FontDownload
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.SentimentSatisfiedAlt
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import com.example.ui.components.StatusPill
import com.example.ui.components.StudioIconBadge
import com.example.ui.theme.LocalStudioPalette
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.SocialAuthProvider
import com.example.core.providerDisplayLabel
import com.example.model.AppNotification
import com.example.model.CommunityPost
import com.example.model.DirectMessage
import com.example.model.ModerationReport
import com.example.model.StudioConfig
import com.example.model.UserProfile
import com.example.ui.components.GradientActionButton
import com.example.ui.components.StudioAsyncAsset
import com.example.ui.components.StudioCard
import com.example.ui.components.StudioTopBar
import com.example.ui.components.YaseenEditXCreatorBadge
import com.example.ui.components.YaseenEditXCreatorMark
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.CharcoalHigh
import com.example.ui.theme.CharcoalOutline
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.ErrorRose
import com.example.ui.theme.GoldCreator
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.SuccessEmerald
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.CloudStudioViewModel
import com.example.viewmodel.CloudUiState

@Composable
fun CreatorCommunityScreen(
    isGuestMode: Boolean,
    postsState: CloudUiState<List<CommunityPost>>,
    cloudVm: CloudStudioViewModel?,
    onOpenChat: () -> Unit,
    onSignInWithGoogle: () -> Unit,
    authLoading: Boolean = false,
    authError: String? = null
) {
    var showPublishDialog by remember { mutableStateOf(false) }
    var activePostForComments by remember { mutableStateOf<CommunityPost?>(null) }
    var activePostForReport by remember { mutableStateOf<CommunityPost?>(null) }

    Column(modifier = Modifier.fillMaxSize().background(Color.Transparent)) {
        Row(
            modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text("Creator Community", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
                Text("Share edits, LUTs & feedback worldwide", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
            if (!isGuestMode) {
                Row {
                    IconButton(onClick = onOpenChat, modifier = Modifier.testTag("community_chat_button")) {
                        Icon(Icons.Default.ChatBubbleOutline, "Messages", tint = SkyCyan)
                    }
                    IconButton(onClick = { showPublishDialog = true }, modifier = Modifier.testTag("community_publish_button")) {
                        Icon(Icons.Default.Add, "Publish post", tint = ElectricViolet)
                    }
                }
            }
        }

        if (isGuestMode || cloudVm == null) {
            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                StudioCard(Modifier.fillMaxWidth()) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.VerifiedUser, null, tint = SkyCyan, modifier = Modifier.size(44.dp))
                        Spacer(Modifier.height(10.dp))
                        Text("Optional Cloud Community", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "You're editing in Guest Mode with full local studio tools. Sign in with Google whenever you want to browse, publish, like, or comment in the community.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        if (!authError.isNullOrBlank()) {
                            Spacer(Modifier.height(10.dp))
                            Text(authError, style = MaterialTheme.typography.bodySmall, color = ErrorRose)
                        }
                        Spacer(Modifier.height(14.dp))
                        Button(
                            onClick = onSignInWithGoogle,
                            enabled = !authLoading,
                            colors = ButtonDefaults.buttonColors(containerColor = TextPrimary, contentColor = ObsidianBlack),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("community_sign_in_button")
                        ) {
                            if (authLoading) {
                                CircularProgressIndicator(Modifier.size(20.dp), ObsidianBlack, strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Default.VerifiedUser, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Sign in with Google", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
            return@Column
        }

        when (postsState) {
            is CloudUiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = ElectricViolet)
            }
            is CloudUiState.Error -> Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(postsState.message, color = ErrorRose)
            }
            is CloudUiState.Success -> {
                val posts = postsState.data
                if (posts.isEmpty()) {
                    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        StudioCard(Modifier.fillMaxWidth()) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                                Icon(Icons.Default.AutoAwesome, null, tint = GoldCreator, modifier = Modifier.size(44.dp))
                                Spacer(Modifier.height(8.dp))
                                Text("Be the first creator to post!", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                                Text("Showcase your graded reel, LUT pack, or collage.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                Spacer(Modifier.height(12.dp))
                                GradientActionButton("Publish Showcase", { showPublishDialog = true }, Modifier.fillMaxWidth())
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 110.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(posts, key = { it.id }) { post ->
                            StudioCard(modifier = Modifier.fillMaxWidth()) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier.size(36.dp).clip(CircleShape).background(ElectricViolet.copy(0.25f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(post.authorName.take(1).uppercase(), color = TextPrimary, fontWeight = FontWeight.Bold)
                                        }
                                        Spacer(Modifier.width(10.dp))
                                        Column {
                                            Text(post.authorName, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                            Text("${post.mediaType} • ${post.aspectRatio} • ${post.filterUsed}", style = MaterialTheme.typography.labelSmall, color = SkyCyan)
                                        }
                                    }
                                    IconButton(onClick = { activePostForReport = post }) {
                                        Icon(Icons.Default.Flag, "Report post", tint = TextSecondary, modifier = Modifier.size(18.dp))
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                                Text(post.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                if (post.caption.isNotBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(post.caption, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                }
                                Spacer(Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    TextButton(onClick = { cloudVm.likePost(post.id) }) {
                                        Icon(Icons.Default.Favorite, null, tint = ErrorRose, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(5.dp))
                                        Text("${post.likesCount}", color = TextPrimary)
                                    }
                                    TextButton(onClick = { activePostForComments = post }) {
                                        Icon(Icons.Default.Comment, null, tint = SkyCyan, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(5.dp))
                                        Text("${post.commentsCount}", color = TextPrimary)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPublishDialog) {
        var title by remember { mutableStateOf("") }
        var caption by remember { mutableStateOf("") }
        var mediaType by remember { mutableStateOf("VIDEO") }
        AlertDialog(
            onDismissRequest = { showPublishDialog = false },
            containerColor = CharcoalElevated,
            title = { Text("Publish to Community", color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Edit Title") })
                    OutlinedTextField(value = caption, onValueChange = { caption = it }, label = { Text("Notes / LUT used") })
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(mediaType == "VIDEO", { mediaType = "VIDEO" }, { Text("VIDEO") })
                        FilterChip(mediaType == "PHOTO", { mediaType = "PHOTO" }, { Text("PHOTO") })
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (title.isNotBlank()) {
                        cloudVm?.publishPost(title, caption, mediaType, "9:16", "Golden Hour")
                        showPublishDialog = false
                    }
                }) { Text("Publish", color = SkyCyan) }
            },
            dismissButton = {
                TextButton(onClick = { showPublishDialog = false }) { Text("Cancel", color = TextSecondary) }
            }
        )
    }

    if (activePostForComments != null && cloudVm != null) {
        val post = activePostForComments!!
        val commentsFlow = remember(post.id, cloudVm) { cloudVm.observeComments(post.id) }
        val comments by commentsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
        var commentInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { activePostForComments = null },
            containerColor = CharcoalElevated,
            title = { Text("Comments • ${post.title}", color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (comments.isEmpty()) {
                        Text("No comments yet. Start the discussion!", color = TextSecondary, style = MaterialTheme.typography.bodySmall)
                    } else {
                        comments.take(6).forEach { c ->
                            Column {
                                Text(c.authorName, style = MaterialTheme.typography.labelSmall, color = SkyCyan)
                                Text(c.body, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                            }
                        }
                    }
                    OutlinedTextField(
                        value = commentInput,
                        onValueChange = { commentInput = it },
                        label = { Text("Write a comment") }
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (commentInput.isNotBlank()) {
                        cloudVm.addComment(post.id, commentInput)
                        commentInput = ""
                    }
                }) { Text("Send", color = SkyCyan) }
            },
            dismissButton = {
                TextButton(onClick = { activePostForComments = null }) { Text("Close", color = TextSecondary) }
            }
        )
    }

    if (activePostForReport != null) {
        val post = activePostForReport!!
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { activePostForReport = null },
            containerColor = CharcoalElevated,
            title = { Text("Report Content", color = ErrorRose) },
            text = {
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Reason for report") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (reason.trim().length >= 3) {
                        cloudVm?.submitReport(post.id, "POST", reason)
                        activePostForReport = null
                    }
                }) { Text("Submit Report", color = ErrorRose) }
            },
            dismissButton = {
                TextButton(onClick = { activePostForReport = null }) { Text("Cancel", color = TextSecondary) }
            }
        )
    }
}

@Composable
fun ChatAndNotificationsScreen(
    isGuestMode: Boolean,
    messagesState: CloudUiState<List<DirectMessage>>,
    notificationsState: CloudUiState<List<AppNotification>>,
    onSendMessage: (String, String) -> Unit,
    onSignInWithGoogle: () -> Unit,
    onBack: () -> Unit,
    authLoading: Boolean = false,
    authError: String? = null
) {
    var tab by remember { mutableStateOf("NOTIFICATIONS") }
    var recipientUid by remember { mutableStateOf("") }
    var msgBody by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize().background(Color.Transparent)) {
        StudioTopBar(title = "Inbox & Activity", subtitle = if (isGuestMode) "Cloud messaging (optional sign-in)" else "Private encrypted cloud messaging", onBack = onBack)
        if (isGuestMode) {
            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                StudioCard(Modifier.fillMaxWidth()) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Notifications, null, tint = SkyCyan, modifier = Modifier.size(44.dp))
                        Spacer(Modifier.height(10.dp))
                        Text("Cloud Inbox & Sync", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Sign in with Google optionally to access private messages and cloud export notifications. All local exports and editing remain available without an account.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        if (!authError.isNullOrBlank()) {
                            Spacer(Modifier.height(10.dp))
                            Text(authError, style = MaterialTheme.typography.bodySmall, color = ErrorRose)
                        }
                        Spacer(Modifier.height(14.dp))
                        Button(
                            onClick = onSignInWithGoogle,
                            enabled = !authLoading,
                            colors = ButtonDefaults.buttonColors(containerColor = TextPrimary, contentColor = ObsidianBlack),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().height(50.dp)
                        ) {
                            Icon(Icons.Default.VerifiedUser, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Sign in with Google", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
            return@Column
        }
        Row(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(tab == "NOTIFICATIONS", { tab = "NOTIFICATIONS" }, { Text("Notifications") })
            FilterChip(tab == "CHAT", { tab = "CHAT" }, { Text("Private Chat") })
        }

        if (tab == "NOTIFICATIONS") {
            when (notificationsState) {
                is CloudUiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                is CloudUiState.Error -> Text(notificationsState.message, color = ErrorRose, modifier = Modifier.padding(16.dp))
                is CloudUiState.Success -> {
                    if (notificationsState.data.isEmpty()) {
                        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Default.Notifications, null, tint = SkyCyan, modifier = Modifier.size(44.dp))
                                Spacer(Modifier.height(8.dp))
                                Text("You're all caught up", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            }
                        }
                    } else {
                        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(notificationsState.data, key = { it.id }) { n ->
                                StudioCard(Modifier.fillMaxWidth()) {
                                    Text(n.category, style = MaterialTheme.typography.labelSmall, color = SkyCyan)
                                    Text(n.title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                    Text(n.body, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                }
                            }
                        }
                    }
                }
            }
        } else {
            Column(modifier = Modifier.fillMaxSize().navigationBarsPadding().padding(16.dp)) {
                LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val msgs = (messagesState as? CloudUiState.Success)?.data.orEmpty()
                    if (msgs.isEmpty()) {
                        item {
                            Text("No private messages yet. Enter a creator UID below to message securely.", color = TextSecondary, style = MaterialTheme.typography.bodySmall)
                        }
                    } else {
                        items(msgs, key = { it.id }) { m ->
                            StudioCard(Modifier.fillMaxWidth()) {
                                Text(m.senderName, style = MaterialTheme.typography.labelSmall, color = ElectricViolet)
                                Text(m.body, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = recipientUid,
                    onValueChange = { recipientUid = it },
                    label = { Text("Recipient UID (blank = Notes to Self)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = msgBody,
                        onValueChange = { msgBody = it },
                        label = { Text("Message") },
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = {
                        if (msgBody.isNotBlank()) {
                            onSendMessage(recipientUid, msgBody)
                            msgBody = ""
                        }
                    }) {
                        Icon(Icons.AutoMirrored.Filled.Send, "Send message", tint = SkyCyan)
                    }
                }
            }
        }
    }
}

@Composable
fun UserProfileScreen(
    isGuestMode: Boolean,
    profile: UserProfile?,
    email: String,
    projectCount: Int,
    adminAccess: Boolean,
    authLoading: Boolean = false,
    authError: String? = null,
    firebaseConfigWarning: String? = null,
    onUpdateProfile: (String, String, String, Boolean) -> Unit,
    onOpenPremium: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAboutCreator: () -> Unit,
    onOpenAdmin: () -> Unit,
    onSignInWithGoogle: () -> Unit,
    onSignOut: () -> Unit,
    onOpenMyImports: () -> Unit = onOpenSettings,
    onOpenMyFonts: () -> Unit = onOpenSettings,
    onOpenMyTemplates: () -> Unit = onOpenSettings,
    onOpenExportHistory: () -> Unit = onOpenSettings,
    onOpenEmojiStudio: () -> Unit = onOpenSettings,
    photoUrl: String? = null,
    isEmailVerified: Boolean = false,
    linkedProviderIds: Set<String> = emptySet(),
    onSignInWithProvider: (SocialAuthProvider) -> Unit = {},
    onLinkProvider: (SocialAuthProvider) -> Unit = {}
) {
    val palette = LocalStudioPalette.current
    var showEditDialog by remember { mutableStateOf(false) }
    var showSignOutConfirm by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(Color.Transparent),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(Modifier.statusBarsPadding())
            StudioCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(66.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(listOf(palette.primary, palette.secondary))
                            )
                            .border(1.5.dp, palette.gold.copy(alpha = 0.55f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!isGuestMode && !photoUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = photoUrl,
                                contentDescription = "Google profile picture",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize().clip(CircleShape)
                            )
                        } else {
                            Text(
                                if (isGuestMode) "G" else (profile?.displayName ?: email).take(1).uppercase().ifBlank { "C" },
                                style = MaterialTheme.typography.headlineLarge,
                                color = palette.onPrimary
                            )
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                if (isGuestMode) "Guest Creator" else (profile?.displayName?.ifBlank { "Creator" } ?: "Creator"),
                                style = MaterialTheme.typography.titleLarge,
                                color = palette.textPrimary
                            )
                            if (!isGuestMode && isEmailVerified) {
                                Icon(
                                    Icons.Default.Verified,
                                    contentDescription = "Verified Google account",
                                    tint = palette.secondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Text(
                            if (isGuestMode) "Offline / Local Mode" else "@${profile?.handle ?: "creator"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.secondary
                        )
                        Text(
                            if (isGuestMode) "All editing features unlocked locally" else email,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                    if (!isGuestMode) {
                        IconButton(onClick = { showEditDialog = true }, modifier = Modifier.testTag("profile_edit_button")) {
                            Icon(Icons.Default.Edit, "Edit profile", tint = palette.primary)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    if (isGuestMode) {
                        "Projects save on this device. Continue with Google anytime to sync local projects securely to the cloud."
                    } else {
                        profile?.bio?.ifBlank { "Editing with Pro Editor by Yaseen EditX." } ?: ""
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    StatColumn("$projectCount", if (isGuestMode) "Local Projects" else "Projects")
                    StatColumn(if (isGuestMode) "Local" else "${profile?.aiCredits ?: 25}", if (isGuestMode) "Storage" else "AI Credits")
                    StatColumn(if (isGuestMode) "GUEST" else (profile?.membershipTier ?: "FREE"), "Mode")
                }
            }
        }

        if (isGuestMode) {
            item {
                val visibleAuthMessage = authError ?: firebaseConfigWarning
                StudioCard(Modifier.fillMaxWidth(), borderColor = palette.secondary.copy(0.45f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Google Account", style = MaterialTheme.typography.titleMedium, color = palette.secondary)
                        StatusPill(label = "OPTIONAL SYNC", accent = palette.primary)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Continue with Google to back up and sync projects across devices, use Creator Community, and keep local copies safe.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                    if (!visibleAuthMessage.isNullOrBlank()) {
                        Spacer(Modifier.height(10.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = ErrorRose.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, ErrorRose.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = visibleAuthMessage,
                                color = ErrorRose,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = onSignInWithGoogle,
                        enabled = !authLoading,
                        colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = palette.onPrimary),
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("profile_google_sign_in_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        if (authLoading) {
                            CircularProgressIndicator(Modifier.size(20.dp), palette.onPrimary, strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("Connecting Account...", fontWeight = FontWeight.SemiBold)
                        } else {
                            Icon(Icons.Default.VerifiedUser, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Continue with Google", fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            SocialAuthProvider.APPLE to "profile_apple_sign_in_button",
                            SocialAuthProvider.FACEBOOK to "profile_facebook_sign_in_button",
                            SocialAuthProvider.MICROSOFT to "profile_microsoft_sign_in_button"
                        ).forEach { (provider, tag) ->
                            Button(
                                onClick = { onSignInWithProvider(provider) },
                                enabled = !authLoading,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.cardSurfaceSolid,
                                    contentColor = palette.textPrimary
                                ),
                                border = BorderStroke(1.dp, palette.border),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                                modifier = Modifier.weight(1f).height(48.dp).testTag(tag)
                            ) {
                                Text(provider.displayName, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Apple, Facebook & Microsoft require Firebase Console provider activation.",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                }
            }
        } else {
            item {
                StudioCard(
                    modifier = Modifier.fillMaxWidth().testTag("profile_linked_providers_card"),
                    borderColor = palette.secondary.copy(0.35f)
                ) {
                    Text("Connected Sign-In Methods", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                    Spacer(Modifier.height(6.dp))
                    if (linkedProviderIds.isEmpty()) {
                        Text("Signed in via federated account.", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            linkedProviderIds.sorted().forEach { id ->
                                StatusPill(label = providerDisplayLabel(id).uppercase(), accent = palette.secondary)
                            }
                        }
                    }
                    val unlinkable = listOf(SocialAuthProvider.APPLE, SocialAuthProvider.FACEBOOK, SocialAuthProvider.MICROSOFT)
                        .filter { it.providerId !in linkedProviderIds }
                    if (unlinkable.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Text("Link another provider:", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            unlinkable.forEach { provider ->
                                Button(
                                    onClick = { onLinkProvider(provider) },
                                    enabled = !authLoading,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = palette.cardSurfaceSolid,
                                        contentColor = palette.textPrimary
                                    ),
                                    border = BorderStroke(1.dp, palette.border),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("link_${provider.name.lowercase()}_button")
                                ) {
                                    Text("+ ${provider.displayName}", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            StudioCard(
                Modifier.fillMaxWidth().testTag("profile_emoji_studio_card"),
                onClick = onOpenEmojiStudio,
                borderColor = palette.primary.copy(0.45f)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StudioIconBadge(
                        icon = Icons.Default.SentimentSatisfiedAlt,
                        accent = palette.primary,
                        size = 40.dp,
                        iconSize = 21.dp
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Custom Emoji Studio", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                        Text("Import PNG, WebP, GIF & Lottie packs for text & stickers", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                    }
                    StatusPill(label = "PACKS", accent = palette.gold)
                }
            }
        }

        item {
            StudioCard(Modifier.fillMaxWidth(), onClick = onOpenPremium, borderColor = GoldCreator.copy(0.5f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.WorkspacePremium, null, tint = GoldCreator, modifier = Modifier.size(28.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Pro Editor Membership", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text("Compare Free vs Premium plans & watermark options", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                }
            }
        }

        item {
            StudioCard(Modifier.fillMaxWidth(), onClick = onOpenAboutCreator) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    YaseenEditXCreatorMark(size = 44.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("About Developer • Yaseen EditX", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text("Official creator identity & brand credits", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                    Icon(Icons.Default.Info, null, tint = SkyCyan)
                }
            }
        }

        item {
            StudioCard(Modifier.fillMaxWidth(), onClick = onOpenMyImports) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.FolderOpen, contentDescription = null, tint = SkyCyan)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("My Imports", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text("Videos, photos, audio, stickers & XML assets", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                }
            }
        }

        item {
            StudioCard(Modifier.fillMaxWidth(), onClick = onOpenMyFonts) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.FontDownload, contentDescription = null, tint = SkyCyan)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("My Fonts", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text("Import TTF/OTF fonts for previews & exports", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                }
            }
        }

        item {
            StudioCard(Modifier.fillMaxWidth(), onClick = onOpenMyTemplates) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.GridView, contentDescription = null, tint = SkyCyan)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("My Templates", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text("Browse and manage reusable templates", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                }
            }
        }

        item {
            StudioCard(Modifier.fillMaxWidth(), onClick = onOpenExportHistory) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.History, contentDescription = null, tint = SkyCyan)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Export History", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text("View and share completed videos & photos", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                }
            }
        }

        item {
            StudioCard(Modifier.fillMaxWidth(), onClick = onOpenSettings) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.HelpOutline, null, tint = SkyCyan)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Settings, Storage & Help", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text("Preferences, cache management & support", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                }
            }
        }

        if (adminAccess) {
            item {
                StudioCard(Modifier.fillMaxWidth(), onClick = onOpenAdmin, borderColor = SuccessEmerald.copy(0.6f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.AdminPanelSettings, null, tint = SuccessEmerald, modifier = Modifier.size(28.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Admin Dashboard", style = MaterialTheme.typography.titleMedium, color = SuccessEmerald)
                            Text("Manage users, reports & studio announcements", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                    }
                }
            }
        }

        if (!isGuestMode) {
            item {
                Button(
                    onClick = { showSignOutConfirm = true },
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorRose.copy(0.16f), contentColor = ErrorRose),
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("sign_out_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Sign Out (Return to Guest Mode)")
                }
            }
        }
    }

    if (showSignOutConfirm) {
        AlertDialog(
            onDismissRequest = { showSignOutConfirm = false },
            containerColor = palette.cardSurfaceSolid,
            title = { Text("Sign Out of Google Account?", color = palette.textPrimary) },
            text = {
                Text(
                    "You will return to offline Guest Mode. All projects saved locally on this device remain completely safe.",
                    color = palette.textSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSignOutConfirm = false
                        onSignOut()
                    },
                    modifier = Modifier.testTag("confirm_sign_out_button")
                ) { Text("Sign Out", color = ErrorRose) }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutConfirm = false }) { Text("Cancel", color = palette.textSecondary) }
            }
        )
    }

    if (showEditDialog) {
        var name by remember { mutableStateOf(profile?.displayName.orEmpty()) }
        var handle by remember { mutableStateOf(profile?.handle.orEmpty()) }
        var bio by remember { mutableStateOf(profile?.bio.orEmpty()) }
        var wm by remember { mutableStateOf(profile?.watermarkEnabled ?: true) }
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            containerColor = palette.cardSurfaceSolid,
            title = { Text("Edit Creator Profile", color = palette.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Display Name") })
                    OutlinedTextField(value = handle, onValueChange = { handle = it }, label = { Text("Handle") })
                    OutlinedTextField(value = bio, onValueChange = { bio = it }, label = { Text("Bio") })
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Yaseen EditX watermark", color = palette.textPrimary, style = MaterialTheme.typography.bodySmall)
                        Switch(checked = wm, onCheckedChange = { wm = it })
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onUpdateProfile(name, handle, bio, wm)
                    showEditDialog = false
                }) { Text("Save", color = palette.secondary) }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) { Text("Cancel", color = palette.textSecondary) }
            }
        )
    }
}

@Composable
private fun StatColumn(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
    }
}

@Composable
fun PremiumMembershipScreen(onBack: () -> Unit) {
    Column(modifier = Modifier.fillMaxSize().background(Color.Transparent)) {
        StudioTopBar(title = "Membership Plans", subtitle = "Transparent Free & Premium tiers", onBack = onBack)
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item {
                StudioCard(Modifier.fillMaxWidth()) {
                    Text("FREE TIER • $0 / month", style = MaterialTheme.typography.titleLarge, color = SkyCyan)
                    Spacer(Modifier.height(8.dp))
                    listOf(
                        "Multi-layer Video & Photo Studios",
                        "Real Media3 MP4 & PNG/JPEG export",
                        "Core color grading & Urdu/Arabic/English fonts",
                        "25 starter AI credits & cloud project sync"
                    ).forEach { PerkRow(it, SkyCyan) }
                }
            }
            item {
                StudioCard(Modifier.fillMaxWidth(), borderColor = GoldCreator.copy(0.6f)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("PREMIUM PRO • $9.99 / mo", style = MaterialTheme.typography.titleLarge, color = GoldCreator)
                        Surface(shape = RoundedCornerShape(6.dp), color = GoldCreator) {
                            Text("PRO", style = MaterialTheme.typography.labelSmall, color = ObsidianBlack, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    listOf(
                        "All Premium LUT packs & glitch transitions",
                        "Watermark-free eligible exports",
                        "Higher monthly AI Studio credit allocation",
                        "Priority 4K UHD export presets"
                    ).forEach { PerkRow(it, GoldCreator) }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "Note: Live payment processing and subscription restoration require Google Play Billing Library merchant configuration before publishing to Play Store. No charges are processed in this preview.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun PerkRow(label: String, tint: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
        Icon(Icons.Default.Check, null, tint = tint, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
    }
}

@Composable
fun AboutDeveloperScreen(onBack: () -> Unit) {
    Column(modifier = Modifier.fillMaxSize().background(Color.Transparent)) {
        StudioTopBar(title = "About Creator", subtitle = "Official Identity", onBack = onBack)
        LazyColumn(
            contentPadding = PaddingValues(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                YaseenEditXCreatorMark(size = 124.dp)
            }
            item {
                YaseenEditXCreatorBadge()
                Spacer(Modifier.height(8.dp))
                Text("Created by Yaseen EditX", style = MaterialTheme.typography.headlineLarge, color = TextPrimary)
                Text("Founder & Lead Creative Visionary", style = MaterialTheme.typography.bodyMedium, color = SkyCyan)
            }
            item {
                StudioCard(Modifier.fillMaxWidth()) {
                    Text("Creative Mission", style = MaterialTheme.typography.titleMedium, color = GoldCreator)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "PRO EDITOR was crafted to empower mobile creators with authentic studio-grade video editing, multi-script Urdu/Arabic/English typography, real color grading, and intelligent AI tools in one sleek Liquid Glass interface.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }
            item {
                StudioCard(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Star, null, tint = GoldCreator)
                        Spacer(Modifier.width(10.dp))
                        Text("Optional Yaseen EditX watermark can be toggled freely in Export & Settings.", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                    }
                }
            }
        }
    }
}

@Composable
fun AdminDashboardScreen(
    adminAccess: Boolean,
    reportsState: CloudUiState<List<ModerationReport>>,
    usersState: CloudUiState<List<UserProfile>>,
    studioConfig: StudioConfig?,
    onResolveReport: (String, String) -> Unit,
    onUpdateStudioConfig: (String, String, String) -> Unit,
    onBack: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize().background(Color.Transparent)) {
        StudioTopBar(title = "Admin Dashboard", subtitle = "Restricted authorized controls", onBack = onBack)
        if (!adminAccess) {
            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                StudioCard(Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Shield, null, tint = ErrorRose, modifier = Modifier.size(44.dp))
                    Spacer(Modifier.height(8.dp))
                    Text("Access Denied", style = MaterialTheme.typography.titleLarge, color = ErrorRose)
                    Text("Administrator controls are strictly locked to verified admin accounts.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
            }
            return@Column
        }

        var announcement by remember(studioConfig) { mutableStateOf(studioConfig?.announcement ?: "Welcome to Pro Editor by Yaseen EditX") }
        var featuredTitle by remember(studioConfig) { mutableStateOf(studioConfig?.featuredTemplateTitle ?: "Midnight Tokyo Reel") }
        var watermarkText by remember(studioConfig) { mutableStateOf(studioConfig?.creatorWatermarkText ?: "Yaseen EditX") }

        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                val userCount = (usersState as? CloudUiState.Success)?.data?.size ?: 0
                val reportCount = (reportsState as? CloudUiState.Success)?.data?.count { it.status == "OPEN" } ?: 0
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    StudioCard(Modifier.weight(1f)) {
                        Text("$userCount", style = MaterialTheme.typography.headlineLarge, color = SkyCyan)
                        Text("Users", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    }
                    StudioCard(Modifier.weight(1f)) {
                        Text("$reportCount", style = MaterialTheme.typography.headlineLarge, color = ErrorRose)
                        Text("Open Reports", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    }
                }
            }
            item {
                StudioCard(Modifier.fillMaxWidth()) {
                    Text("Global Studio Configuration", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = announcement, onValueChange = { announcement = it }, label = { Text("Home Announcement") }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = featuredTitle, onValueChange = { featuredTitle = it }, label = { Text("Featured Template") }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = watermarkText, onValueChange = { watermarkText = it }, label = { Text("Creator Watermark Text") }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(10.dp))
                    GradientActionButton(
                        text = "Publish Studio Config",
                        onClick = { onUpdateStudioConfig(announcement, featuredTitle, watermarkText) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            item {
                Text("Moderation Queue", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            }
            val reports = (reportsState as? CloudUiState.Success)?.data.orEmpty()
            if (reports.isEmpty()) {
                item {
                    StudioCard(Modifier.fillMaxWidth()) {
                        Text("No moderation reports submitted.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                }
            } else {
                items(reports, key = { it.id }) { report ->
                    StudioCard(Modifier.fillMaxWidth()) {
                        Text("${report.targetType} • ${report.status}", style = MaterialTheme.typography.labelSmall, color = if (report.status == "OPEN") ErrorRose else SuccessEmerald)
                        Text(report.reason, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                        if (report.status == "OPEN") {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = { onResolveReport(report.id, "RESOLVED") }) { Text("Resolve", color = SuccessEmerald) }
                                TextButton(onClick = { onResolveReport(report.id, "DISMISSED") }) { Text("Dismiss", color = TextSecondary) }
                            }
                        }
                    }
                }
            }
        }
    }
}
