package com.example.data.firestore

import android.util.Log
import com.example.security.AppHealthMonitor
import com.example.security.SecurityRedactor
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

fun handleFirestoreError(
    exception: Throwable,
    operationType: OperationType,
    path: String?
): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val auth = FirebaseAuth.getInstance()
    val currentUser = auth.currentUser

    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("emailMasked", SecurityRedactor.maskEmail(provider.email))
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userIdMasked", SecurityRedactor.maskUid(currentUser?.uid))
        put("emailMasked", SecurityRedactor.maskEmail(currentUser?.email))
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val safeErrorSummary = SecurityRedactor.safeThrowableSummary(rootError, "Firestore operation failed")
    val safePath = SecurityRedactor.redact(path, 160)
    val errorInfoJson = JSONObject().apply {
        put("error", safeErrorSummary)
        put("operationType", operationType.value)
        put("path", safePath)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    AppHealthMonitor.recordEvent("Firestore", "ERROR", "${operationType.value} on $safePath: $safeErrorSummary")
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}
