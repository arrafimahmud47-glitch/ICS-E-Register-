package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.PreferencesAndOfflineStore
import com.example.data.model.AppLanguage
import com.example.data.model.ThemePreference
import com.example.security.configureAppCheck
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOutUser
import com.example.ui.screens.RegisterAppShell
import com.example.ui.theme.IcsRegisterTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay
import com.example.ui.screens.BrandedSplashScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Initialize App Check strictly before UI/Firebase logic
        configureAppCheck(this, intent)
        enableEdgeToEdge()

        setContent {
            val context = LocalContext.current
            val scope = rememberCoroutineScope()
            val localStore = remember(context) { PreferencesAndOfflineStore(context) }
            val language by localStore.languageFlow.collectAsStateWithLifecycle(initialValue = AppLanguage.BENGALI)
            val themePreference by localStore.themeFlow.collectAsStateWithLifecycle(initialValue = ThemePreference.LIGHT)
            val activeLocalUid by localStore.activeLocalAccountUidFlow.collectAsStateWithLifecycle(initialValue = null)

            var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
            var showSplash by remember { mutableStateOf(true) }

            LaunchedEffect(Unit) {
                delay(320)
                showSplash = false
            }

            DisposableEffect(Unit) {
                val listener = FirebaseAuth.AuthStateListener { auth ->
                    currentUser = auth.currentUser
                }
                Firebase.auth.addAuthStateListener(listener)
                onDispose {
                    Firebase.auth.removeAuthStateListener(listener)
                }
            }

            val initialVerifyCode = remember(intent) {
                intent?.data?.getQueryParameter("code")?.trim().orEmpty()
            }

            IcsRegisterTheme(
                language = language,
                themePreference = themePreference
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    val activeUid = currentUser?.uid ?: activeLocalUid
                    if (activeUid.isNullOrBlank()) {
                        AuthScreen(
                            language = language,
                            onToggleLanguage = {
                                scope.launch {
                                    val next = if (language == AppLanguage.BENGALI) AppLanguage.ENGLISH else AppLanguage.BENGALI
                                    localStore.setLanguage(next)
                                }
                            },
                            onAuthSuccess = {
                                currentUser = Firebase.auth.currentUser
                            },
                            onLocalPhoneAuthSuccess = { uid ->
                                scope.launch {
                                    localStore.setActiveLocalAccountUid(uid)
                                }
                            }
                        )
                    } else {
                        key(activeUid) {
                            RegisterAppShell(
                                currentUserId = activeUid,
                                initialDeepLinkVerifyCode = initialVerifyCode,
                                onSignOut = {
                                    scope.launch {
                                        localStore.setActiveLocalAccountUid(null)
                                        localStore.updateLastActiveMillis(0L)
                                    }
                                    signOutUser(
                                        credentialManager = CredentialManager.create(context),
                                        scope = scope,
                                        onSignOutComplete = { currentUser = null }
                                    )
                                }
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = showSplash,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        BrandedSplashScreen(language = language)
                    }
                }
            }
        }
    }
}
