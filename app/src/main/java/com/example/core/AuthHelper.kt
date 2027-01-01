package com.example.core

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.OAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

const val ADMIN_EMAIL = "arainbrandarainbrand152@gmail.com"
const val CREATOR_NAME = "Yaseen EditX"
private const val AUTH_TAG = "ProEditorAuth"

fun isUserAdmin(user: FirebaseUser?): Boolean {
    return user != null &&
        user.email?.equals(ADMIN_EMAIL, ignoreCase = true) == true &&
        user.isEmailVerified
}

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

internal fun resolveWebClientId(context: Context): String? {
    return try {
        val resId = context.resources.getIdentifier(
            "default_web_client_id",
            "string",
            context.packageName
        )
        if (resId == 0) {
            null
        } else {
            context.getString(resId).trim().takeIf { it.isNotEmpty() }
        }
    } catch (e: Exception) {
        Log.w(AUTH_TAG, "Unable to resolve default_web_client_id resource: ${e.message}", e)
        null
    }
}

private fun isFirebaseInitialized(context: Context): Boolean {
    return try {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
        FirebaseApp.getApps(context).isNotEmpty()
    } catch (e: Exception) {
        Log.e(AUTH_TAG, "FirebaseApp initialization check failed: ${e::class.java.simpleName}: ${e.message}", e)
        false
    }
}

internal fun isBenignUserCancellation(error: GetCredentialCancellationException): Boolean {
    val msg = error.message.orEmpty().lowercase()
    if (error.cause != null) return false
    val configFailureIndicators = listOf(
        "developer",
        "reauth",
        "28444",
        "error",
        "failed",
        "mismatch",
        "unauthorized",
        "blocked",
        "not configured",
        "restricted",
        "app check"
    )
    if (configFailureIndicators.any { msg.contains(it) }) return false
    return msg.isBlank() ||
        msg.contains("cancel") ||
        msg.contains("dismiss")
}

internal fun formatAuthError(stage: String, error: Throwable): String {
    val className = error::class.java.simpleName
    val code = when (error) {
        is FirebaseAuthException -> error.errorCode
        is GetCredentialException -> error.type
        else -> null
    }
    val rawMessage = error.localizedMessage?.takeIf { it.isNotBlank() }
        ?: error.message?.takeIf { it.isNotBlank() }
        ?: "No error details returned."
    val causeSummary = error.cause?.let { cause ->
        val causeMsg = cause.message?.takeIf { it.isNotBlank() } ?: cause::class.java.simpleName
        " (cause: ${cause::class.java.simpleName}: $causeMsg)"
    }.orEmpty()

    val combined = "$code $rawMessage $causeSummary".lowercase()
    val hint = when {
        combined.contains("28444") ||
            combined.contains("developer_error") ||
            combined.contains("developer console") ||
            combined.contains("sha-1") ||
            combined.contains("10:") ->
            "\nFix: Register this APK signing key's SHA-1 fingerprint in Firebase Console and update google-services.json."
        combined.contains("app check") || combined.contains("appcheck") || combined.contains("attestation") ->
            "\nFix: Verify Firebase App Check debug token or reCAPTCHA configuration for this build."
        combined.contains("operation_not_allowed") || combined.contains("operation not allowed") ->
            "\nFix: Enable Google Sign-In under Firebase Console > Authentication > Sign-in method."
        combined.contains("invalid_credential") || combined.contains("invalid-credential") || combined.contains("audience") ->
            "\nFix: Confirm default_web_client_id matches Firebase project's Web OAuth client (client_type 3)."
        combined.contains("network") ->
            "\nFix: Check internet connection and Google Play Services availability."
        else -> ""
    }

    val codePart = if (!code.isNullOrBlank()) " [$code]" else ""
    return "$stage failed ($className$codePart): $rawMessage$causeSummary$hint"
}

private suspend fun exchangeGoogleIdTokenWithFirebase(
    context: Context,
    credential: androidx.credentials.Credential,
    onAuthSuccess: (FirebaseUser) -> Unit,
    onAuthError: (String) -> Unit
) {
    if (credential !is CustomCredential || credential.type != TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
        val msg = "Unexpected Google credential type: ${credential::class.java.simpleName} (${credential.type})."
        Log.e(AUTH_TAG, "[credential_parse] $msg")
        onAuthError(msg)
        return
    }

    val token = try {
        GoogleIdTokenCredential.createFrom(credential.data).idToken
    } catch (e: GoogleIdTokenParsingException) {
        val formatted = formatAuthError("Google ID token parsing", e)
        Log.e(AUTH_TAG, formatted, e)
        onAuthError(formatted)
        return
    } catch (e: Exception) {
        val formatted = formatAuthError("Google ID token parsing", e)
        Log.e(AUTH_TAG, formatted, e)
        onAuthError(formatted)
        return
    }

    if (token.isBlank()) {
        val msg = "Google ID token parsing failed: Google returned an empty ID token."
        Log.e(AUTH_TAG, "[credential_parse] $msg")
        onAuthError(msg)
        return
    }

    if (!isFirebaseInitialized(context)) {
        val msg = "Firebase credential exchange failed: Default FirebaseApp is not initialized. Check app/google-services.json."
        Log.e(AUTH_TAG, "[firebase_sign_in] $msg")
        onAuthError(msg)
        return
    }

    try {
        Log.d(AUTH_TAG, "[firebase_sign_in] Exchanging Google ID token with Firebase Auth (tokenLen=${token.length}).")
        val authResult = Firebase.auth
            .signInWithCredential(GoogleAuthProvider.getCredential(token, null))
            .await()
        val signedInUser = authResult.user ?: Firebase.auth.currentUser
        if (signedInUser != null) {
            Log.i(AUTH_TAG, "[firebase_sign_in] Success: uid=${signedInUser.uid}, emailVerified=${signedInUser.isEmailVerified}")
            onAuthSuccess(signedInUser)
        } else {
            val msg = "Firebase credential exchange completed, but no authenticated user was returned."
            Log.e(AUTH_TAG, "[firebase_sign_in] $msg")
            onAuthError(msg)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: FirebaseAuthException) {
        val formatted = formatAuthError("Firebase Auth credential exchange", e)
        Log.e(AUTH_TAG, formatted, e)
        onAuthError(formatted)
    } catch (e: FirebaseException) {
        val formatted = formatAuthError("Firebase Auth credential exchange", e)
        Log.e(AUTH_TAG, formatted, e)
        onAuthError(formatted)
    } catch (e: Exception) {
        val formatted = formatAuthError("Firebase Auth credential exchange", e)
        Log.e(AUTH_TAG, formatted, e)
        onAuthError(formatted)
    }
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: (FirebaseUser) -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope,
    onAuthError: (String) -> Unit = {}
): Job? {
    val activity = context.findActivity() ?: run {
        onUnauthenticated()
        return null
    }
    val clientId = resolveWebClientId(context) ?: run {
        onUnauthenticated()
        return null
    }
    if (!isFirebaseInitialized(context)) {
        onUnauthenticated()
        return null
    }
    val existingUser = try {
        Firebase.auth.currentUser
    } catch (e: Exception) {
        Log.w(AUTH_TAG, "[auto_sign_in] FirebaseAuth unavailable: ${e::class.java.simpleName}: ${e.message}", e)
        onUnauthenticated()
        return null
    }
    if (existingUser != null) {
        onAuthSuccess(existingUser)
        return null
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()

    return scope.launch {
        try {
            Log.d(
                AUTH_TAG,
                "[auto_sign_in] Requesting authorized Google credential for package=${context.packageName}, clientIdSuffix=${clientId.takeLast(18)}."
            )
            val credential = credentialManager.getCredential(activity, request).credential
            exchangeGoogleIdTokenWithFirebase(
                context = context,
                credential = credential,
                onAuthSuccess = onAuthSuccess,
                onAuthError = { err ->
                    onAuthError(err)
                    onUnauthenticated()
                }
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: NoCredentialException) {
            Log.d(AUTH_TAG, "[auto_sign_in] No authorized Google credential cached: ${e.type} - ${e.message}")
            onUnauthenticated()
        } catch (e: GetCredentialCancellationException) {
            if (isBenignUserCancellation(e)) {
                Log.d(AUTH_TAG, "[auto_sign_in] User dismissed credential chooser: ${e.type} - ${e.message}")
            } else {
                val formatted = formatAuthError("Google auto sign-in", e)
                Log.e(AUTH_TAG, formatted, e)
                onAuthError(formatted)
            }
            onUnauthenticated()
        } catch (e: GetCredentialException) {
            val formatted = formatAuthError("Google auto sign-in", e)
            Log.e(AUTH_TAG, formatted, e)
            onAuthError(formatted)
            onUnauthenticated()
        } catch (e: Exception) {
            val formatted = formatAuthError("Google auto sign-in", e)
            Log.e(AUTH_TAG, formatted, e)
            onAuthError(formatted)
            onUnauthenticated()
        }
    }
}

private suspend fun tryGoogleIdFallback(
    activity: Activity,
    context: Context,
    credentialManager: CredentialManager,
    clientId: String,
    onAuthSuccess: (FirebaseUser) -> Unit,
    onAuthError: (String) -> Unit,
    onAuthCancelled: (GetCredentialCancellationException) -> Unit
) {
    val fallbackOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(false)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(false)
        .build()
    val fallbackRequest = GetCredentialRequest.Builder()
        .addCredentialOption(fallbackOption)
        .build()
    Log.d(AUTH_TAG, "[sign_in_fallback] Retrying with GetGoogleIdOption(filterByAuthorizedAccounts=false).")
    try {
        val credential = credentialManager.getCredential(activity, fallbackRequest).credential
        exchangeGoogleIdTokenWithFirebase(
            context = context,
            credential = credential,
            onAuthSuccess = onAuthSuccess,
            onAuthError = onAuthError
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: GetCredentialCancellationException) {
        if (isBenignUserCancellation(e)) {
            Log.w(AUTH_TAG, "[sign_in_fallback] Cancelled: type=${e.type}, message=${e.message}", e)
            onAuthCancelled(e)
        } else {
            val formatted = formatAuthError("Google account chooser (fallback)", e)
            Log.e(AUTH_TAG, formatted, e)
            onAuthError(formatted)
        }
    } catch (e: Exception) {
        val formatted = formatAuthError("Google account chooser (fallback)", e)
        Log.e(AUTH_TAG, formatted, e)
        onAuthError(formatted)
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: (FirebaseUser) -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: (String?) -> Unit = {}
): Job? {
    val activity = context.findActivity() ?: run {
        onAuthError("Unable to launch Google Sign-In without an Activity context.")
        return null
    }
    val clientId = resolveWebClientId(context) ?: run {
        val msg = "Google Sign-In is not configured for this build (missing default_web_client_id). Add a valid app/google-services.json with a Web OAuth client (client_type 3) and rebuild."
        Log.e(AUTH_TAG, "[sign_in_click] $msg")
        onAuthError(msg)
        return null
    }
    if (!isFirebaseInitialized(context)) {
        val msg = "Firebase is not initialized for package ${context.packageName}. Check app/google-services.json and rebuild."
        Log.e(AUTH_TAG, "[sign_in_click] $msg")
        onAuthError(msg)
        return null
    }
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    return scope.launch {
        try {
            Log.d(
                AUTH_TAG,
                "[sign_in_click] Launching Google Sign-In for package=${context.packageName}, clientIdSuffix=${clientId.takeLast(18)}."
            )
            val credential = credentialManager.getCredential(activity, request).credential
            exchangeGoogleIdTokenWithFirebase(
                context = context,
                credential = credential,
                onAuthSuccess = onAuthSuccess,
                onAuthError = onAuthError
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: NoCredentialException) {
            Log.w(AUTH_TAG, "[sign_in_click] GetSignInWithGoogleOption returned NoCredentialException; trying GetGoogleIdOption fallback.", e)
            tryGoogleIdFallback(
                activity = activity,
                context = context,
                credentialManager = credentialManager,
                clientId = clientId,
                onAuthSuccess = onAuthSuccess,
                onAuthError = onAuthError,
                onAuthCancelled = { cancelErr ->
                    onAuthCancelled(cancelErr.message?.takeIf { it.isNotBlank() })
                }
            )
        } catch (e: GetCredentialUnsupportedException) {
            Log.w(AUTH_TAG, "[sign_in_click] GetSignInWithGoogleOption unsupported; trying GetGoogleIdOption fallback.", e)
            tryGoogleIdFallback(
                activity = activity,
                context = context,
                credentialManager = credentialManager,
                clientId = clientId,
                onAuthSuccess = onAuthSuccess,
                onAuthError = onAuthError,
                onAuthCancelled = { cancelErr ->
                    onAuthCancelled(cancelErr.message?.takeIf { it.isNotBlank() })
                }
            )
        } catch (e: GetCredentialCancellationException) {
            if (isBenignUserCancellation(e)) {
                Log.w(AUTH_TAG, "[sign_in_click] User cancelled Google Sign-In: type=${e.type}, message=${e.message}", e)
                onAuthCancelled(e.message?.takeIf { it.isNotBlank() })
            } else {
                val formatted = formatAuthError("Google account chooser", e)
                Log.e(AUTH_TAG, formatted, e)
                onAuthError(formatted)
            }
        } catch (e: GetCredentialException) {
            val formatted = formatAuthError("Google account chooser", e)
            Log.e(AUTH_TAG, formatted, e)
            onAuthError(formatted)
        } catch (e: Exception) {
            val formatted = formatAuthError("Google Sign-In", e)
            Log.e(AUTH_TAG, formatted, e)
            onAuthError(formatted)
        }
    }
}

fun signOutUser(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(AUTH_TAG, "Failed to clear credential state: ${e::class.java.simpleName}: ${e.message}", e)
            } finally {
                try {
                    Firebase.auth.signOut()
                } catch (e: Exception) {
                    Log.w(AUTH_TAG, "FirebaseAuth unavailable during sign-out: ${e::class.java.simpleName}: ${e.message}", e)
                }
                onSignOutComplete()
            }
        }
    }
}

/**
 * Supported federated authentication providers backed by real Firebase Authentication.
 * No private OAuth client secrets are ever stored in client code.
 */
enum class SocialAuthProvider(
    val providerId: String,
    val displayName: String,
    val consoleRequirement: String,
    val scopes: List<String> = emptyList()
) {
    GOOGLE(
        providerId = "google.com",
        displayName = "Google",
        consoleRequirement = "Enable Google in Firebase Console > Authentication > Sign-in method and register release/debug SHA-1 & SHA-256 fingerprints."
    ),
    APPLE(
        providerId = "apple.com",
        displayName = "Apple",
        consoleRequirement = "Enable Apple in Firebase Console using your Apple Developer Services ID, Team ID, Key ID, and redirect URL https://gen-lang-client-0688169533.firebaseapp.com/__/auth/handler.",
        scopes = listOf("email", "name")
    ),
    FACEBOOK(
        providerId = "facebook.com",
        displayName = "Facebook",
        consoleRequirement = "Enable Facebook in Firebase Console with your Meta App ID & App Secret (server-side in Firebase Console only) and add redirect URI https://gen-lang-client-0688169533.firebaseapp.com/__/auth/handler.",
        scopes = listOf("email", "public_profile")
    ),
    MICROSOFT(
        providerId = "microsoft.com",
        displayName = "Microsoft",
        consoleRequirement = "Enable Microsoft in Firebase Console with your Azure Entra App (Client) ID & secret (server-side in Firebase Console only) and add redirect URI https://gen-lang-client-0688169533.firebaseapp.com/__/auth/handler.",
        scopes = listOf("openid", "email", "profile")
    );

    companion object {
        fun fromProviderId(id: String): SocialAuthProvider? =
            entries.firstOrNull { it.providerId.equals(id, ignoreCase = true) }
    }
}

fun getLinkedProviderIds(user: FirebaseUser?): Set<String> {
    if (user == null) return emptySet()
    return user.providerData
        .mapNotNull { it.providerId.takeIf { id -> id.isNotBlank() && id != "firebase" } }
        .toSet()
}

fun providerDisplayLabel(providerId: String): String {
    return SocialAuthProvider.fromProviderId(providerId)?.displayName ?: providerId
}

internal fun formatProviderAuthError(
    provider: SocialAuthProvider,
    errorCode: String?,
    rawMessage: String?,
    isCollision: Boolean = false
): String {
    val msg = rawMessage?.takeIf { it.isNotBlank() } ?: "No error details returned."
    val codeLower = errorCode.orEmpty().lowercase()
    val msgLower = msg.lowercase()
    return when {
        isCollision || codeLower.contains("account_exists_with_different_credential") || codeLower.contains("credential_already_in_use") ->
            "An account with this email already exists using another sign-in provider. Sign in with your original provider first, then link ${provider.displayName} from your Profile."
        codeLower.contains("operation_not_allowed") || msgLower.contains("given sign-in provider is disabled") || msgLower.contains("operation is not allowed") ->
            "${provider.displayName} Sign-In is not enabled yet for this Firebase project.\nSetup required: ${provider.consoleRequirement}"
        codeLower.contains("web_context_canceled") || codeLower.contains("web_context_already_presented") || msgLower.contains("canceled") || msgLower.contains("cancelled") ->
            "${provider.displayName} Sign-In was cancelled before finishing."
        codeLower.contains("user_token_expired") || codeLower.contains("requires_recent_login") ->
            "Your session expired. Please sign in again with ${provider.displayName} to continue."
        codeLower.contains("network") || msgLower.contains("network") ->
            "Network error while contacting ${provider.displayName}. Check your internet connection and retry."
        codeLower.contains("internal_error") || msgLower.contains("redirect_uri") ->
            "${provider.displayName} OAuth configuration is incomplete.\nSetup required: ${provider.consoleRequirement}"
        else -> {
            val codeTag = if (!errorCode.isNullOrBlank()) " [$errorCode]" else ""
            "${provider.displayName} Sign-In failed$codeTag: $msg"
        }
    }
}

private fun formatProviderThrowable(provider: SocialAuthProvider, error: Throwable): String {
    val code = (error as? FirebaseAuthException)?.errorCode
    val isCollision = error is FirebaseAuthUserCollisionException
    return formatProviderAuthError(
        provider = provider,
        errorCode = code,
        rawMessage = error.localizedMessage ?: error.message,
        isCollision = isCollision
    )
}

private fun buildOAuthProvider(provider: SocialAuthProvider): OAuthProvider {
    require(provider != SocialAuthProvider.GOOGLE) { "Use Credential Manager for Google Sign-In." }
    return OAuthProvider.newBuilder(provider.providerId).apply {
        if (provider.scopes.isNotEmpty()) {
            scopes = provider.scopes
        }
        if (provider == SocialAuthProvider.MICROSOFT) {
            addCustomParameter("prompt", "select_account")
        }
    }.build()
}

/**
 * Checks whether Firebase has a pending web OAuth sign-in result after process/Activity recreation.
 */
fun checkPendingOAuthResult(
    context: Context,
    onAuthSuccess: (FirebaseUser) -> Unit,
    onAuthError: (String) -> Unit
) {
    if (!isFirebaseInitialized(context)) return
    val pending = runCatching { Firebase.auth.pendingAuthResult }.getOrNull() ?: return
    pending
        .addOnSuccessListener { result ->
            result.user?.let(onAuthSuccess)
        }
        .addOnFailureListener { error ->
            val msg = when {
                error is FirebaseAuthUserCollisionException ->
                    "An account already exists with this email under a different provider. Sign in with your original provider and link accounts in Profile."
                error is FirebaseAuthException ->
                    "Sign-in could not be completed [${error.errorCode}]: ${error.localizedMessage ?: error.message.orEmpty()}"
                else -> error.localizedMessage ?: "Pending sign-in could not be completed."
            }
            Log.e(AUTH_TAG, "[oauth_pending] $msg", error)
            onAuthError(msg)
        }
}

/**
 * Starts a genuine federated OAuth sign-in flow for Apple, Facebook, or Microsoft using
 * Firebase Auth's built-in [OAuthProvider] (zero client secrets stored in app code).
 */
fun signInWithOAuthProvider(
    context: Context,
    provider: SocialAuthProvider,
    onAuthSuccess: (FirebaseUser) -> Unit,
    onAuthError: (String) -> Unit,
    onAuthCancelled: () -> Unit = {}
) {
    val activity = context.findActivity() ?: run {
        onAuthError("Unable to launch ${provider.displayName} Sign-In without an Activity context.")
        return
    }
    if (provider == SocialAuthProvider.GOOGLE) {
        onAuthError("Use Google Sign-In button for Google accounts.")
        return
    }
    if (!isFirebaseInitialized(context)) {
        onAuthError("Firebase is not initialized for package ${context.packageName}. Check app/google-services.json.")
        return
    }

    try {
        val oauthProvider = buildOAuthProvider(provider)
        Log.d(AUTH_TAG, "[oauth_sign_in] Starting ${provider.providerId} flow.")
        Firebase.auth
            .startActivityForSignInWithProvider(activity, oauthProvider)
            .addOnSuccessListener { result ->
                val user = result.user ?: Firebase.auth.currentUser
                if (user != null) {
                    Log.i(AUTH_TAG, "[oauth_sign_in] Success (${provider.providerId}): uid=${user.uid}")
                    onAuthSuccess(user)
                } else {
                    onAuthError("${provider.displayName} Sign-In completed, but no user session was returned.")
                }
            }
            .addOnFailureListener { error ->
                val code = (error as? FirebaseAuthException)?.errorCode.orEmpty()
                if (code.equals("ERROR_WEB_CONTEXT_CANCELED", ignoreCase = true) ||
                    error.message?.contains("cancel", ignoreCase = true) == true
                ) {
                    Log.d(AUTH_TAG, "[oauth_sign_in] Cancelled (${provider.providerId}): ${error.message}")
                    onAuthCancelled()
                } else {
                    val formatted = formatProviderThrowable(provider, error)
                    Log.e(AUTH_TAG, "[oauth_sign_in] $formatted", error)
                    onAuthError(formatted)
                }
            }
    } catch (e: Exception) {
        val formatted = formatProviderThrowable(provider, e)
        Log.e(AUTH_TAG, "[oauth_sign_in] Launch error: $formatted", e)
        onAuthError(formatted)
    }
}

/**
 * Links an additional federated provider (Apple, Facebook, or Microsoft) to the currently signed-in account.
 */
fun linkOAuthProvider(
    context: Context,
    provider: SocialAuthProvider,
    onLinkSuccess: (FirebaseUser) -> Unit,
    onLinkError: (String) -> Unit
) {
    val activity = context.findActivity() ?: run {
        onLinkError("Unable to link ${provider.displayName} without an Activity context.")
        return
    }
    if (provider == SocialAuthProvider.GOOGLE) {
        onLinkError("Google accounts can be linked during sign-in via your primary Google account.")
        return
    }
    val currentUser = runCatching { Firebase.auth.currentUser }.getOrNull() ?: run {
        onLinkError("Sign in first before linking ${provider.displayName}.")
        return
    }
    try {
        val oauthProvider = buildOAuthProvider(provider)
        currentUser
            .startActivityForLinkWithProvider(activity, oauthProvider)
            .addOnSuccessListener { result ->
                val updated = result.user ?: currentUser
                onLinkSuccess(updated)
            }
            .addOnFailureListener { error ->
                val formatted = formatProviderThrowable(provider, error)
                Log.e(AUTH_TAG, "[oauth_link] $formatted", error)
                onLinkError(formatted)
            }
    } catch (e: Exception) {
        onLinkError(formatProviderThrowable(provider, e))
    }
}

