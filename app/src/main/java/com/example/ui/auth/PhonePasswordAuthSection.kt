package com.example.ui.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.local.LocalAccountVaultStore
import com.example.data.local.LocalAccountWorkspaceStore
import com.example.data.local.LocalRepositoryDelegate
import com.example.data.local.PreferencesAndOfflineStore
import com.example.data.model.AppLanguage
import com.example.data.model.PhoneIdentityEngine
import com.example.data.model.PhonePasswordAccountEngine
import com.example.data.model.UserRole
import com.example.ui.theme.DeepForestGreen
import com.example.ui.theme.MutedGold
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PhonePasswordAuthSection(
    language: AppLanguage,
    isLoadingExternal: Boolean = false,
    onError: (String) -> Unit,
    onAuthenticated: (uid: String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val localStore = remember(context) { PreferencesAndOfflineStore(context) }
    val vaultStore = remember(context) { LocalAccountVaultStore(context) }
    val workspaceStore = remember(context) { LocalAccountWorkspaceStore(context) }
    val bn = language == AppLanguage.BENGALI

    var isSignupMode by remember { mutableStateOf(false) }
    var selectedCountry by remember { mutableStateOf(PhoneIdentityEngine.supportedCountries.first()) }
    var countryMenuExpanded by remember { mutableStateOf(false) }

    var fullName by remember { mutableStateOf("") }
    var workspaceName by remember { mutableStateOf("") }
    var selectedRole by remember { mutableStateOf(UserRole.ADMIN) }
    var rawPhoneInput by remember { mutableStateOf("") }
    var passwordInput by remember { mutableStateOf("") }
    var confirmPasswordInput by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var showConfirmPassword by remember { mutableStateOf(false) }
    var isWorking by remember { mutableStateOf(false) }

    val livePhonePreview = remember(rawPhoneInput, selectedCountry) {
        if (rawPhoneInput.isBlank()) null
        else PhoneIdentityEngine.normalizeAndValidate(rawPhoneInput, selectedCountry.dialCode)
    }

    val confirmMatchError = remember(isSignupMode, passwordInput, confirmPasswordInput, bn) {
        if (!isSignupMode || confirmPasswordInput.isEmpty()) null
        else if (passwordInput != confirmPasswordInput) {
            if (bn) "পাসওয়ার্ড দুবার মেলেনি" else "Passwords do not match"
        } else null
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Mode Switcher: Sign In (Mobile + Password) vs Create New Account
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = !isSignupMode,
                onClick = {
                    isSignupMode = false
                    onError("")
                },
                label = {
                    Text(
                        if (bn) "লগইন (মোবাইল + পাসওয়ার্ড)" else "Sign In",
                        maxLines = 1
                    )
                },
                leadingIcon = {
                    Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("auth_mode_login")
            )
            FilterChip(
                selected = isSignupMode,
                onClick = {
                    isSignupMode = true
                    onError("")
                },
                label = {
                    Text(
                        if (bn) "নতুন অ্যাকাউন্ট" else "Create Account",
                        maxLines = 1
                    )
                },
                leadingIcon = {
                    Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("auth_mode_signup")
            )
        }

        Surface(
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, DeepForestGreen.copy(alpha = 0.22f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = if (isSignupMode) {
                    if (bn) {
                        "নাম, দপ্তর, মোবাইল নম্বর এবং দুইবার পাসওয়ার্ড দিয়ে নিরাপদ অ্যাকাউন্ট তৈরি করুন (কোনো OTP প্রয়োজন নেই)।"
                    } else {
                        "Create your account with your name, workspace, mobile number, and confirmed password (no OTP required)."
                    }
                } else {
                    if (bn) {
                        "সরাসরি আপনার নিবন্ধিত মোবাইল নম্বর ও পাসওয়ার্ড দিয়ে লগইন করুন।"
                    } else {
                        "Sign in directly using your registered mobile number and password."
                    }
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(10.dp)
            )
        }

        if (isSignupMode) {
            OutlinedTextField(
                value = fullName,
                onValueChange = { fullName = it },
                label = { Text(if (bn) "পূর্ণ নাম *" else "Full Name *") },
                placeholder = { Text(if (bn) "আপনার নাম লিখুন" else "Enter your full name") },
                leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("signup_full_name_input")
            )

            OutlinedTextField(
                value = workspaceName,
                onValueChange = { workspaceName = it },
                label = { Text(if (bn) "দপ্তর / কার্যালয়ের নাম" else "Office / Workspace Name") },
                placeholder = { Text(if (bn) "যেমন: কেন্দ্রীয় রেজিস্টার" else "e.g., Central Register") },
                leadingIcon = { Icon(Icons.Filled.Business, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("signup_workspace_input")
            )

            Text(
                text = if (bn) "অ্যাকাউন্টের ভূমিকা" else "Account Role",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                UserRole.entries.filter { it != UserRole.SUPER_ADMIN }.forEach { role ->
                    val label = when (role) {
                        UserRole.SUPER_ADMIN -> if (bn) "সুপার অ্যাডমিন" else "Super Admin"
                        UserRole.ADMIN -> if (bn) "প্রশাসক (Admin)" else "Admin"
                        UserRole.EDITOR -> if (bn) "সম্পাদক (Editor)" else "Editor"
                        UserRole.VIEWER -> if (bn) "দর্শক (Viewer)" else "Viewer"
                    }
                    FilterChip(
                        selected = selectedRole == role,
                        onClick = { selectedRole = role },
                        label = { Text(label) },
                        modifier = Modifier.testTag("signup_role_${role.name.lowercase()}")
                    )
                }
            }
        }

        // Country Code Selector + Mobile Number Input
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box {
                OutlinedButton(
                    onClick = { countryMenuExpanded = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .height(56.dp)
                        .testTag("country_code_selector")
                ) {
                    Text("${selectedCountry.isoCode} ${selectedCountry.dialCode}", fontWeight = FontWeight.Bold)
                    Icon(Icons.Filled.ArrowDropDown, contentDescription = "Select country code")
                }
                DropdownMenu(
                    expanded = countryMenuExpanded,
                    onDismissRequest = { countryMenuExpanded = false }
                ) {
                    PhoneIdentityEngine.supportedCountries.forEach { option ->
                        DropdownMenuItem(
                            text = {
                                val name = if (bn) option.nameBn else option.nameEn
                                Text("${option.dialCode} • $name (${option.isoCode})")
                            },
                            onClick = {
                                selectedCountry = option
                                countryMenuExpanded = false
                            }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = rawPhoneInput,
                onValueChange = { rawPhoneInput = it },
                label = {
                    Text(
                        if (isSignupMode) {
                            if (bn) "লগইন মোবাইল নম্বর *" else "Login Mobile Number *"
                        } else {
                            if (bn) "মোবাইল নম্বর" else "Mobile Number"
                        }
                    )
                },
                placeholder = { Text(selectedCountry.sampleLocal) },
                leadingIcon = { Icon(Icons.Filled.PhoneAndroid, contentDescription = null) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("phone_number_input")
            )
        }

        if (livePhonePreview != null) {
            Text(
                text = if (livePhonePreview.valid) {
                    if (bn) "স্বাভাবিকীকৃত নম্বর: ${livePhonePreview.e164} (${livePhonePreview.masked})"
                    else "Normalized: ${livePhonePreview.e164} (${livePhonePreview.masked})"
                } else {
                    livePhonePreview.errorMessage(language)
                },
                style = MaterialTheme.typography.labelSmall,
                color = if (livePhonePreview.valid) DeepForestGreen else MaterialTheme.colorScheme.error
            )
        }

        OutlinedTextField(
            value = passwordInput,
            onValueChange = { passwordInput = it },
            label = {
                Text(
                    if (isSignupMode) {
                        if (bn) "পাসওয়ার্ড (কমপক্ষে ৮ অক্ষর) *" else "Password (min 8 chars) *"
                    } else {
                        if (bn) "পাসওয়ার্ড" else "Password"
                    }
                )
            },
            leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
            trailingIcon = {
                IconButton(onClick = { showPassword = !showPassword }) {
                    Icon(
                        imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                        contentDescription = if (showPassword) "Hide password" else "Show password"
                    )
                }
            },
            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag(if (isSignupMode) "signup_password_input" else "login_password_input")
        )

        if (isSignupMode) {
            OutlinedTextField(
                value = confirmPasswordInput,
                onValueChange = { confirmPasswordInput = it },
                label = { Text(if (bn) "কনফার্ম পাসওয়ার্ড (পুনরায় দিন) *" else "Confirm Password (Re-enter) *") },
                leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                trailingIcon = {
                    IconButton(onClick = { showConfirmPassword = !showConfirmPassword }) {
                        Icon(
                            imageVector = if (showConfirmPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                            contentDescription = if (showConfirmPassword) "Hide password" else "Show password"
                        )
                    }
                },
                isError = confirmMatchError != null,
                supportingText = if (confirmMatchError != null) {
                    { Text(confirmMatchError, color = MaterialTheme.colorScheme.error) }
                } else if (confirmPasswordInput.isNotEmpty() && passwordInput == confirmPasswordInput && passwordInput.length >= PhonePasswordAccountEngine.MIN_PASSWORD_LENGTH) {
                    {
                        Text(
                            if (bn) "দুইবারের পাসওয়ার্ড মিলেছে" else "Passwords match",
                            color = DeepForestGreen
                        )
                    }
                } else null,
                visualTransformation = if (showConfirmPassword) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("signup_confirm_password_input")
            )
        }

        Button(
            onClick = {
                onError("")
                isWorking = true
                scope.launch {
                    if (isSignupMode) {
                        val regRes = vaultStore.registerAccount(
                            fullName = fullName,
                            workspaceName = workspaceName,
                            role = selectedRole,
                            rawPhone = rawPhoneInput,
                            dialCode = selectedCountry.dialCode,
                            password = passwordInput,
                            confirmPassword = confirmPasswordInput,
                            language = language
                        )
                        regRes.fold(
                            onSuccess = { rec ->
                                val delegate = LocalRepositoryDelegate(workspaceStore, vaultStore)
                                delegate.ensureUserProfile(
                                    uid = rec.uid,
                                    fallbackName = rec.displayName,
                                    fallbackEmail = "",
                                    fallbackPhone = rec.phoneMasked
                                )
                                val ts = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
                                localStore.recordLoginEvent("$ts • ${rec.phoneMasked} (Signup)")
                                localStore.updateLastActiveMillis(System.currentTimeMillis())
                                localStore.setActiveLocalAccountUid(rec.uid)
                                isWorking = false
                                onAuthenticated(rec.uid)
                            },
                            onFailure = { err ->
                                isWorking = false
                                onError(err.localizedMessage ?: "Account creation failed")
                            }
                        )
                    } else {
                        val loginRes = vaultStore.authenticate(
                            rawPhone = rawPhoneInput,
                            dialCode = selectedCountry.dialCode,
                            password = passwordInput,
                            language = language
                        )
                        loginRes.fold(
                            onSuccess = { rec ->
                                val delegate = LocalRepositoryDelegate(workspaceStore, vaultStore)
                                delegate.ensureUserProfile(
                                    uid = rec.uid,
                                    fallbackName = rec.displayName,
                                    fallbackEmail = "",
                                    fallbackPhone = rec.phoneMasked
                                )
                                val ts = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
                                localStore.recordLoginEvent("$ts • ${rec.phoneMasked} (Mobile)")
                                localStore.updateLastActiveMillis(System.currentTimeMillis())
                                localStore.setActiveLocalAccountUid(rec.uid)
                                isWorking = false
                                onAuthenticated(rec.uid)
                            },
                            onFailure = { err ->
                                isWorking = false
                                onError(err.localizedMessage ?: "Login failed")
                            }
                        )
                    }
                }
            },
            enabled = !isWorking && !isLoadingExternal,
            colors = ButtonDefaults.buttonColors(containerColor = DeepForestGreen, contentColor = Color.White),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag(if (isSignupMode) "phone_password_signup_button" else "phone_password_login_button")
        ) {
            if (isWorking || isLoadingExternal) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
            } else {
                Icon(
                    imageVector = if (isSignupMode) Icons.Filled.PersonAdd else Icons.Filled.Lock,
                    contentDescription = null,
                    tint = MutedGold,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (isSignupMode) {
                        if (bn) "অ্যাকাউন্ট তৈরি করুন" else "Create Account"
                    } else {
                        if (bn) "লগইন করুন" else "Sign In"
                    },
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    }
}
