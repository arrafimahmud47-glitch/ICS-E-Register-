package com.example.ui.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.example.data.model.AppLanguage
import com.example.data.model.PhoneIdentityEngine
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.FirebaseException
import com.google.firebase.auth.AuthResult
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.util.concurrent.TimeUnit

sealed interface PhoneOtpSendOutcome {
    data class CodeSent(
        val verificationId: String,
        val resendToken: PhoneAuthProvider.ForceResendingToken?
    ) : PhoneOtpSendOutcome

    data class AutoVerified(val credential: PhoneAuthCredential) : PhoneOtpSendOutcome
    data class Error(val message: String) : PhoneOtpSendOutcome
}

private tailrec fun Context.findHostActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findHostActivity()
    else -> null
}

object PhoneAuthController {

    fun startPhoneOtpVerification(
        context: Context,
        e164Phone: String,
        language: AppLanguage,
        resendToken: PhoneAuthProvider.ForceResendingToken? = null,
        onOutcome: (PhoneOtpSendOutcome) -> Unit
    ) {
        val activity = context.findHostActivity()
        if (activity == null) {
            val msg = if (language == AppLanguage.BENGALI) {
                "সক্রিয় স্ক্রিন পাওয়া যায়নি। আবার চেষ্টা করুন।"
            } else {
                "Foreground Activity unavailable for phone verification."
            }
            onOutcome(PhoneOtpSendOutcome.Error(msg))
            return
        }

        val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
            override fun onVerificationCompleted(credential: PhoneAuthCredential) {
                onOutcome(PhoneOtpSendOutcome.AutoVerified(credential))
            }

            override fun onVerificationFailed(e: FirebaseException) {
                onOutcome(PhoneOtpSendOutcome.Error(PhoneIdentityEngine.mapFirebasePhoneError(e, language)))
            }

            override fun onCodeSent(
                verificationId: String,
                token: PhoneAuthProvider.ForceResendingToken
            ) {
                onOutcome(PhoneOtpSendOutcome.CodeSent(verificationId, token))
            }
        }

        val builder = PhoneAuthOptions.newBuilder(Firebase.auth)
            .setPhoneNumber(e164Phone)
            .setTimeout(120L, TimeUnit.SECONDS)
            .setActivity(activity)
            .setCallbacks(callbacks)
        if (resendToken != null) {
            builder.setForceResendingToken(resendToken)
        }
        PhoneAuthProvider.verifyPhoneNumber(builder.build())
    }

    fun buildCredentialFromCode(verificationId: String, smsCode: String): PhoneAuthCredential =
        PhoneAuthProvider.getCredential(verificationId, smsCode.trim())

    suspend fun signInWithPhoneCredential(
        credential: PhoneAuthCredential,
        language: AppLanguage
    ): Result<AuthResult> = try {
        val result = Firebase.auth.signInWithCredential(credential).await()
        Result.success(result)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(IllegalStateException(PhoneIdentityEngine.mapFirebasePhoneError(e, language), e))
    }

    suspend fun linkPhoneToCurrentUser(
        credential: PhoneAuthCredential,
        language: AppLanguage
    ): Result<AuthResult> {
        val user = Firebase.auth.currentUser
            ?: return Result.failure(IllegalStateException("Unauthenticated"))
        return try {
            val result = user.linkWithCredential(credential).await()
            Result.success(result)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(PhoneIdentityEngine.mapFirebasePhoneError(e, language), e))
        }
    }

    suspend fun updatePhoneOnCurrentUser(
        credential: PhoneAuthCredential,
        language: AppLanguage
    ): Result<Unit> {
        val user = Firebase.auth.currentUser
            ?: return Result.failure(IllegalStateException("Unauthenticated"))
        return try {
            user.updatePhoneNumber(credential).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(PhoneIdentityEngine.mapFirebasePhoneError(e, language), e))
        }
    }

    suspend fun unlinkPhoneFromCurrentUser(language: AppLanguage): Result<Unit> {
        val user = Firebase.auth.currentUser
            ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val providerIds = user.providerData.map { it.providerId }.filter { it != "firebase" }
        val otherProviders = providerIds.filter { it != "phone" }
        if (otherProviders.isEmpty()) {
            val msg = if (language == AppLanguage.BENGALI) {
                "মোবাইল নম্বর সরানোর আগে অনুগ্রহ করে Google অ্যাকাউন্ট লিংক করুন যাতে লগইন অ্যাক্সেস হারিয়ে না যায়।"
            } else {
                "Link a Google account before removing your mobile number so you do not lose access to your account."
            }
            return Result.failure(IllegalStateException(msg))
        }
        return try {
            user.unlink("phone").await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(PhoneIdentityEngine.mapFirebasePhoneError(e, language), e))
        }
    }

    suspend fun linkGoogleToCurrentUser(
        context: Context,
        credentialManager: CredentialManager,
        language: AppLanguage
    ): Result<String> {
        val user = Firebase.auth.currentUser
            ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val activity = context.findHostActivity()
            ?: return Result.failure(IllegalStateException("Activity not found"))
        val clientId = runCatching { context.getString(R.string.default_web_client_id) }.getOrNull()
            ?: return Result.failure(IllegalStateException("Missing default_web_client_id"))
        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val request = GetCredentialRequest.Builder().addCredentialOption(signInOption).build()
        return try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val idToken = GoogleIdTokenCredential.createFrom(cred.data).idToken
                val res = user.linkWithCredential(GoogleAuthProvider.getCredential(idToken, null)).await()
                val email = res.user?.email ?: ""
                Result.success(email)
            } else {
                Result.failure(IllegalStateException("Unexpected credential type"))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: GetCredentialCancellationException) {
            val msg = if (language == AppLanguage.BENGALI) "Google লিংক বাতিল করা হয়েছে।" else "Google linking cancelled."
            Result.failure(IllegalStateException(msg))
        } catch (e: Exception) {
            Result.failure(IllegalStateException(PhoneIdentityEngine.mapFirebasePhoneError(e, language), e))
        }
    }

    suspend fun signInWithGoogleCredential(
        context: Context,
        credentialManager: CredentialManager,
        language: AppLanguage
    ): Result<String> {
        val activity = context.findHostActivity()
            ?: return Result.failure(IllegalStateException("Activity not found"))
        val clientId = runCatching { context.getString(R.string.default_web_client_id) }.getOrNull()
            ?: return Result.failure(IllegalStateException("Missing default_web_client_id"))
        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val request = GetCredentialRequest.Builder().addCredentialOption(signInOption).build()
        return try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val idToken = GoogleIdTokenCredential.createFrom(cred.data).idToken
                val res = Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null)).await()
                Result.success(res.user?.email ?: "")
            } else {
                Result.failure(IllegalStateException("Unexpected credential type"))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: GetCredentialCancellationException) {
            val msg = if (language == AppLanguage.BENGALI) "Google সাইন-ইন বাতিল করা হয়েছে।" else "Google sign-in cancelled."
            Result.failure(IllegalStateException(msg))
        } catch (e: Exception) {
            Result.failure(IllegalStateException(e.localizedMessage ?: "Google sign-in failed", e))
        }
    }
}
