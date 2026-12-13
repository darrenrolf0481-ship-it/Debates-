package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.DebateAiRepository
import com.example.ai.configureAppCheck
import com.example.auth.signOutUser
import com.example.data.DebateFirestoreRepository
import com.example.data.DebatePreferencesRepository
import com.example.tts.DebateSpeechQueue
import com.example.ui.AuthScreen
import com.example.ui.DebateArenaScreen
import com.example.ui.theme.DebateArenaTheme
import com.example.viewmodel.DebateViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before any UI or ViewModel creation.
        configureAppCheck(this, intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        setContent {
            DebateArenaTheme {
                DebateArenaRoot()
            }
        }
    }
}

@Composable
private fun DebateArenaRoot() {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose {
            Firebase.auth.removeAuthStateListener(listener)
        }
    }

    val signedInUser = currentUser
    if (signedInUser == null) {
        AuthScreen(
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    } else {
        val uid = signedInUser.uid
        key(uid) {
            val debateViewModel: DebateViewModel = viewModel(
                key = uid,
                factory = viewModelFactory {
                    initializer {
                        DebateViewModel(
                            currentUserId = uid,
                            prefsRepo = DebatePreferencesRepository(appContext),
                            firestoreRepo = DebateFirestoreRepository(appContext),
                            aiRepo = DebateAiRepository(),
                            speechQueue = DebateSpeechQueue(appContext)
                        )
                    }
                }
            )

            DebateArenaScreen(
                viewModel = debateViewModel,
                userEmail = signedInUser.email,
                onSignOut = {
                    signOutUser(
                        credentialManager = credentialManager,
                        scope = scope,
                        onBeforeSignOut = { debateViewModel.detachListenersBeforeSignOut() }
                    )
                }
            )
        }
    }
}
