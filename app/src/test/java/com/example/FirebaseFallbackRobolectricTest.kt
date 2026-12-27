package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.credentials.CredentialManager
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.test.core.app.ApplicationProvider
import com.example.core.attemptAutoSignIn
import com.example.core.configureAppCheck
import com.example.core.formatAuthError
import com.example.core.isBenignUserCancellation
import com.example.core.onGoogleSignInClicked
import com.example.core.resolveWebClientId
import com.example.navigation.ProEditorAppRoot
import com.example.ui.screens.AuthScreen
import com.example.ui.theme.ProEditorTheme
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuthException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@OptIn(ExperimentalCoroutinesApi::class)
class FirebaseFallbackRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        FirebaseApp.getApps(context).forEach { it.delete() }
    }

    @After
    fun tearDown() {
        FirebaseApp.getApps(context).forEach { it.delete() }
    }

    @Test
    fun `configureAppCheck does not crash when Firebase is unconfigured`() {
        configureAppCheck(context, null)
        assertTrue(
            "Expected no crash during configureAppCheck",
            true
        )
    }

    @Test
    fun `attemptAutoSignIn falls back cleanly when Firebase is unconfigured`() {
        val scope = TestScope()
        val credentialManager = CredentialManager.create(context)
        var unauthenticatedCalled = false

        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {},
            onUnauthenticated = { unauthenticatedCalled = true },
            scope = scope
        )
        scope.advanceUntilIdle()

        assertTrue("Expected onUnauthenticated to be invoked cleanly", unauthenticatedCalled)
    }

    @Test
    fun `authScreen renders configuration warning and sign in button`() {
        val warning = "Firebase is not configured for this build."
        composeRule.setContent {
            ProEditorTheme {
                AuthScreen(
                    onAuthSuccess = {},
                    configWarning = warning
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText(warning).assertIsDisplayed()
        composeRule.onNodeWithTag("google_sign_in_button").assertIsDisplayed()
    }

    @Test
    fun `proEditorAppRoot initializes without crashing`() {
        composeRule.setContent {
            ProEditorTheme {
                ProEditorAppRoot()
            }
        }
        composeRule.mainClock.advanceTimeBy(2000L)
        composeRule.waitForIdle()

        assertNotNull("Expected ProEditorAppRoot to stay composed without throwing", composeRule)
    }

    @Test
    fun `onGoogleSignInClicked returns graceful error without activity context`() {
        val scope = TestScope()
        val credentialManager = CredentialManager.create(context)
        var errorMessage: String? = null

        onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {},
            onAuthError = { errorMessage = it },
            scope = scope
        )

        assertEquals(
            "Unable to launch Google Sign-In without an Activity context.",
            errorMessage
        )
    }

    @Test
    fun `formatAuthError includes exception class, error code, and SHA-1 guidance`() {
        val err = FirebaseAuthException("ERROR_INVALID_CREDENTIAL", "Developer console error [28444]")
        val formatted = formatAuthError("Firebase Auth credential exchange", err)

        assertTrue(formatted.contains("FirebaseAuthException"))
        assertTrue(formatted.contains("ERROR_INVALID_CREDENTIAL"))
        assertTrue(formatted.contains("28444"))
        assertTrue(formatted.contains("SHA-1"))
    }

    @Test
    fun `isBenignUserCancellation distinguishes dismiss from config failure`() {
        assertTrue(isBenignUserCancellation(GetCredentialCancellationException("activity is cancelled by the user.")))
        assertFalse(isBenignUserCancellation(GetCredentialCancellationException("[28444] Developer console is not set up correctly.")))
    }

    @Test
    fun `resolveWebClientId returns generated Google OAuth Web client ID`() {
        val clientId = resolveWebClientId(context)
        assertNotNull("Expected default_web_client_id to be resolved from google-services.json", clientId)
        assertTrue(
            "Expected Web client ID to end with .apps.googleusercontent.com",
            clientId!!.endsWith(".apps.googleusercontent.com")
        )
    }
}
