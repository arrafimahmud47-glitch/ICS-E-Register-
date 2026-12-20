package com.example.ui.auth

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.PreferencesAndOfflineStore
import com.example.data.model.AppLanguage
import com.example.data.model.PhoneAuthProviderType
import com.example.data.model.PhoneIdentityEngine
import com.example.ui.theme.DeepForestGreen
import com.example.ui.theme.MutedGold
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthProvider
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun PhoneOtpVerificationFlow(
    language: AppLanguage,
    submitButtonLabel: String,
    isLoadingExternal: Boolean = false,
    checkAvailabilityBeforeSend: (suspend (phoneHash: String) -> Result<Boolean>)? = null,
    onError: (String) -> Unit,
    onVerifiedCredential: suspend (credential: PhoneAuthCredential, normalizedE164: String, dialCode: String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val localStore = remember(context) { PreferencesAndOfflineStore(context) }
    val guard by localStore.phoneOtpGuardFlow.collectAsStateWithLifecycle(
        initialValue = com.example.data.model.PhoneOtpGuardSnapshot()
    )
    val providerConfig by localStore.phoneProviderConfigFlow.collectAsStateWithLifecycle(
        initialValue = PhoneAuthProviderType.FIREBASE_PHONE_AUTH to true
    )

    val bn = language == AppLanguage.BENGALI
    var selectedCountry by remember { mutableStateOf(PhoneIdentityEngine.supportedCountries.first()) }
    var countryMenuExpanded by remember { mutableStateOf(false) }
    var rawPhoneInput by remember { mutableStateOf("") }
    var otpCodeInput by remember { mutableStateOf("") }
    var verificationId by remember { mutableStateOf<String?>(null) }
    var resendToken by remember { mutableStateOf<PhoneAuthProvider.ForceResendingToken?>(null) }
    var activeE164 by remember { mutableStateOf("") }
    var activeMasked by remember { mutableStateOf("") }
    var isWorking by remember { mutableStateOf(false) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    val otpSentStage = verificationId != null

    LaunchedEffect(otpSentStage, guard.resendAvailableAtMs, guard.otpExpiresAtMs) {
        while (otpSentStage || guard.resendAvailableAtMs > System.currentTimeMillis()) {
            nowMs = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val livePreview = remember(rawPhoneInput, selectedCountry) {
        if (rawPhoneInput.isBlank()) null
        else PhoneIdentityEngine.normalizeAndValidate(rawPhoneInput, selectedCountry.dialCode)
    }

    val resendRemainingSec = remember(guard, nowMs) {
        PhoneIdentityEngine.remainingResendSeconds(guard, nowMs)
    }
    val expiryRemainingSec = remember(guard, nowMs) {
        PhoneIdentityEngine.remainingExpirySeconds(guard, nowMs)
    }

    val activeProvider = providerConfig.first
    val smsEnabled = providerConfig.second && activeProvider != PhoneAuthProviderType.DISABLED

    fun dispatchOtp(isResend: Boolean) {
        val norm = PhoneIdentityEngine.normalizeAndValidate(rawPhoneInput, selectedCountry.dialCode)
        if (!norm.valid) {
            onError(norm.errorMessage(language))
            return
        }
        if (!smsEnabled) {
            onError(
                if (bn) {
                    "বর্তমানে SMS OTP বন্ধ রয়েছে (Free-First মোড)। অ্যাডমিন সেটিংস থেকে সক্রিয় করুন অথবা Google দিয়ে সাইন-ইন করুন।"
                } else {
                    "SMS OTP is currently paused in Free-First provider configuration. Re-enable it in Settings or sign in with Google."
                }
            )
            return
        }

        val currentNow = System.currentTimeMillis()
        val rateDecision = PhoneIdentityEngine.evaluateSendRateLimit(guard, currentNow)
        if (!rateDecision.allowed) {
            onError(rateDecision.message(language))
            return
        }

        onError("")
        isWorking = true
        scope.launch {
            if (checkAvailabilityBeforeSend != null) {
                val availRes = checkAvailabilityBeforeSend(norm.phoneHash)
                val available = availRes.getOrElse { err ->
                    isWorking = false
                    onError(err.localizedMessage ?: "Failed to check phone availability.")
                    return@launch
                }
                if (!available) {
                    isWorking = false
                    onError(
                        if (bn) {
                            "এই মোবাইল নম্বরটি ইতিমধ্যে অন্য একটি E-Register অ্যাকাউন্টের সাথে যুক্ত। ডুপ্লিকেট সংযোগ অনুমোদিত নয়।"
                        } else {
                            "This mobile number is already linked to another E-Register account. Duplicate assignment is blocked."
                        }
                    )
                    return@launch
                }
            }

            PhoneAuthController.startPhoneOtpVerification(
                context = context,
                e164Phone = norm.e164,
                language = language,
                resendToken = if (isResend) resendToken else null
            ) { outcome ->
                when (outcome) {
                    is PhoneOtpSendOutcome.CodeSent -> {
                        scope.launch {
                            localStore.savePhoneOtpGuard(
                                PhoneIdentityEngine.recordOtpDispatched(guard, System.currentTimeMillis())
                            )
                        }
                        activeE164 = norm.e164
                        activeMasked = norm.masked
                        verificationId = outcome.verificationId
                        resendToken = outcome.resendToken
                        otpCodeInput = ""
                        isWorking = false
                    }

                    is PhoneOtpSendOutcome.AutoVerified -> {
                        scope.launch {
                            localStore.savePhoneOtpGuard(
                                PhoneIdentityEngine.recordOtpDispatched(guard, System.currentTimeMillis())
                            )
                            activeE164 = norm.e164
                            activeMasked = norm.masked
                            onVerifiedCredential(outcome.credential, norm.e164, norm.countryDialCode)
                            isWorking = false
                        }
                    }

                    is PhoneOtpSendOutcome.Error -> {
                        isWorking = false
                        onError(outcome.message)
                    }
                }
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Free-Tier & SMS Provider Cost Transparency Banner
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, DeepForestGreen.copy(alpha = 0.25f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(10.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Info,
                    contentDescription = null,
                    tint = DeepForestGreen,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = if (bn) {
                        "প্রোভাইডার: ${activeProvider.labelBn} • Blaze প্ল্যানে প্রথম ১০টি SMS/দিন বিনামূল্যে (এরপর +৮৮০ নম্বরে ~${PhoneIdentityEngine.ESTIMATED_BD_SMS_COST_USD}/SMS)। Firebase Console টেস্ট নম্বর সম্পূর্ণ ফ্রি।"
                    } else {
                        "Provider: ${activeProvider.labelEn} • First ${PhoneIdentityEngine.FREE_SMS_DAILY_QUOTA_BLAZE} SMS/day free on Blaze (~${PhoneIdentityEngine.ESTIMATED_BD_SMS_COST_USD}/SMS for +880 beyond free quota; Console test numbers = $0)."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        if (!otpSentStage) {
            // Country code selector + Phone number input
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
                    label = { Text(if (bn) "মোবাইল নম্বর" else "Mobile Number") },
                    placeholder = { Text(selectedCountry.sampleLocal) },
                    leadingIcon = { Icon(Icons.Filled.PhoneAndroid, contentDescription = null) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("phone_number_input")
                )
            }

            if (livePreview != null) {
                Text(
                    text = if (livePreview.valid) {
                        if (bn) "স্বাভাবিকীকৃত E.164: ${livePreview.e164} (${livePreview.masked})" else "Normalized E.164: ${livePreview.e164} (${livePreview.masked})"
                    } else {
                        livePreview.errorMessage(language)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (livePreview.valid) DeepForestGreen else MaterialTheme.colorScheme.error
                )
            }

            Button(
                onClick = { dispatchOtp(isResend = false) },
                enabled = !isWorking && !isLoadingExternal && smsEnabled,
                colors = ButtonDefaults.buttonColors(containerColor = DeepForestGreen, contentColor = Color.White),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("send_otp_button")
            ) {
                if (isWorking || isLoadingExternal) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Filled.Sms, contentDescription = null, tint = MutedGold, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (resendRemainingSec > 0) {
                            if (bn) "অপেক্ষা করুন (${resendRemainingSec}s)" else "Wait (${resendRemainingSec}s)"
                        } else {
                            if (bn) "OTP কোড পাঠান" else "Send OTP Code"
                        },
                        style = MaterialTheme.typography.titleSmall
                    )
                }
            }
        } else {
            // OTP Verification View
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("otp_verification_panel")
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (bn) "OTP পাঠানো হয়েছে: $activeMasked" else "OTP sent to $activeMasked",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            val min = expiryRemainingSec / 60
                            val sec = expiryRemainingSec % 60
                            Text(
                                text = if (expiryRemainingSec > 0) {
                                    if (bn) "মেয়াদ বাকি: %02d:%02d".format(min, sec) else "Expires in %02d:%02d".format(min, sec)
                                } else {
                                    if (bn) "OTP-এর মেয়াদ শেষ। পুনরায় পাঠান।" else "OTP expired. Please resend."
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (expiryRemainingSec > 0) DeepForestGreen else MaterialTheme.colorScheme.error
                            )
                        }
                        TextButton(onClick = {
                            verificationId = null
                            otpCodeInput = ""
                        }) {
                            Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (bn) "পরিবর্তন" else "Edit")
                        }
                    }

                    OutlinedTextField(
                        value = otpCodeInput,
                        onValueChange = { next ->
                            val ascii = PhoneIdentityEngine.convertBengaliDigitsToAscii(next).filter { it.isDigit() }.take(6)
                            otpCodeInput = ascii
                        },
                        label = { Text(if (bn) "৬-অঙ্কের OTP কোড" else "6-Digit OTP Code") },
                        placeholder = { Text("123456") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("otp_code_input")
                    )

                    Button(
                        onClick = {
                            val vId = verificationId ?: return@Button
                            val check = PhoneIdentityEngine.evaluateVerifyAttempt(otpCodeInput, guard, System.currentTimeMillis())
                            if (!check.allowed) {
                                onError(check.message(language))
                                return@Button
                            }
                            onError("")
                            isWorking = true
                            scope.launch {
                                try {
                                    val cred = PhoneAuthController.buildCredentialFromCode(vId, otpCodeInput)
                                    onVerifiedCredential(cred, activeE164, selectedCountry.dialCode)
                                } catch (e: Exception) {
                                    localStore.savePhoneOtpGuard(PhoneIdentityEngine.recordFailedVerifyAttempt(guard))
                                    onError(PhoneIdentityEngine.mapFirebasePhoneError(e, language))
                                } finally {
                                    isWorking = false
                                }
                            }
                        },
                        enabled = !isWorking && !isLoadingExternal && otpCodeInput.length == 6,
                        colors = ButtonDefaults.buttonColors(containerColor = DeepForestGreen, contentColor = Color.White),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("verify_otp_button")
                    ) {
                        if (isWorking || isLoadingExternal) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                        } else {
                            Text(submitButtonLabel, style = MaterialTheme.typography.titleSmall)
                        }
                    }

                    OutlinedButton(
                        onClick = { dispatchOtp(isResend = true) },
                        enabled = !isWorking && !isLoadingExternal && resendRemainingSec <= 0L,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("resend_otp_button")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (resendRemainingSec > 0) {
                                if (bn) "পুনরায় OTP পাঠান (${resendRemainingSec}s)" else "Resend OTP in ${resendRemainingSec}s"
                            } else {
                                if (bn) "পুনরায় OTP পাঠান" else "Resend OTP"
                            }
                        )
                    }
                }
            }
        }
    }
}
