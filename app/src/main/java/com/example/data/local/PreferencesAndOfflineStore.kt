package com.example.data.local

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.io.File
import com.example.data.model.AppLanguage
import com.example.data.model.BackupRetentionPolicy
import com.example.data.model.BackupScheduleFrequency
import com.example.data.model.BackupType
import com.example.data.model.LocalBackupSnapshotMeta
import com.example.data.model.LocalDraftNote
import com.example.data.model.PhoneAuthProviderType
import com.example.data.model.PhoneOtpGuardSnapshot
import com.example.data.model.ThemePreference
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.registerDataStore: DataStore<Preferences> by preferencesDataStore(name = "ics_register_prefs")

class PreferencesAndOfflineStore(context: Context) {
    private val appContext = context.applicationContext

    private val languageKey = stringPreferencesKey("language_code")
    private val themeKey = stringPreferencesKey("theme_mode")
    private val draftsKey = stringPreferencesKey("offline_draft_notes_json")
    private val loginHistoryKey = stringPreferencesKey("login_activity_json")
    private val lastSyncKey = stringPreferencesKey("last_sync_status")
    private val lastActiveMillisKey = longPreferencesKey("last_active_millis")
    private val backupScheduleKey = stringPreferencesKey("backup_schedule_frequency")
    private val lastBackupAtMillisKey = longPreferencesKey("last_backup_at_millis")
    private val lastBackupSummaryKey = stringPreferencesKey("last_backup_summary")
    private val phoneOtpGuardKey = stringPreferencesKey("phone_otp_guard_json")
    private val phoneAuthProviderKey = stringPreferencesKey("phone_auth_provider_mode")
    private val smsOtpEnabledKey = booleanPreferencesKey("sms_otp_enabled")
    private val activeLocalAccountUidKey = stringPreferencesKey("active_local_account_uid")
    private val retentionPolicyKey = stringPreferencesKey("backup_retention_policy_json")
    private val lastBackupFailureKey = stringPreferencesKey("last_backup_failure_msg")
    private val aiPrivacyConsentKey = booleanPreferencesKey("ai_assistant_privacy_consent")

    val languageFlow: Flow<AppLanguage> = appContext.registerDataStore.data.map { prefs ->
        AppLanguage.fromCode(prefs[languageKey])
    }

    val themeFlow: Flow<ThemePreference> = appContext.registerDataStore.data.map { prefs ->
        ThemePreference.fromRaw(prefs[themeKey])
    }

    val draftsFlow: Flow<List<LocalDraftNote>> = appContext.registerDataStore.data.map { prefs ->
        parseDrafts(prefs[draftsKey])
    }

    val loginHistoryFlow: Flow<List<String>> = appContext.registerDataStore.data.map { prefs ->
        parseLoginHistory(prefs[loginHistoryKey])
    }

    val lastSyncFlow: Flow<String> = appContext.registerDataStore.data.map { prefs ->
        prefs[lastSyncKey] ?: "Synced"
    }

    val lastActiveMillisFlow: Flow<Long> = appContext.registerDataStore.data.map { prefs ->
        prefs[lastActiveMillisKey] ?: 0L
    }

    val backupScheduleFlow: Flow<BackupScheduleFrequency> = appContext.registerDataStore.data.map { prefs ->
        BackupScheduleFrequency.fromRaw(prefs[backupScheduleKey])
    }

    val lastBackupAtMillisFlow: Flow<Long> = appContext.registerDataStore.data.map { prefs ->
        prefs[lastBackupAtMillisKey] ?: 0L
    }

    val lastBackupSummaryFlow: Flow<String> = appContext.registerDataStore.data.map { prefs ->
        prefs[lastBackupSummaryKey] ?: ""
    }

    val phoneOtpGuardFlow: Flow<PhoneOtpGuardSnapshot> = appContext.registerDataStore.data.map { prefs ->
        parsePhoneGuard(prefs[phoneOtpGuardKey])
    }

    val phoneProviderConfigFlow: Flow<Pair<PhoneAuthProviderType, Boolean>> = appContext.registerDataStore.data.map { prefs ->
        PhoneAuthProviderType.fromRaw(prefs[phoneAuthProviderKey]) to (prefs[smsOtpEnabledKey] ?: true)
    }

    val activeLocalAccountUidFlow: Flow<String?> = appContext.registerDataStore.data.map { prefs ->
        prefs[activeLocalAccountUidKey]?.takeIf { it.isNotBlank() }
    }

    val retentionPolicyFlow: Flow<BackupRetentionPolicy> = appContext.registerDataStore.data.map { prefs ->
        parseRetentionPolicy(prefs[retentionPolicyKey])
    }

    val lastBackupFailureFlow: Flow<String?> = appContext.registerDataStore.data.map { prefs ->
        prefs[lastBackupFailureKey]?.takeIf { it.isNotBlank() }
    }

    val aiPrivacyConsentFlow: Flow<Boolean> = appContext.registerDataStore.data.map { prefs ->
        prefs[aiPrivacyConsentKey] ?: false
    }

    suspend fun setLanguage(language: AppLanguage) {
        appContext.registerDataStore.edit { prefs ->
            prefs[languageKey] = language.code
        }
    }

    suspend fun setTheme(theme: ThemePreference) {
        appContext.registerDataStore.edit { prefs ->
            prefs[themeKey] = theme.name
        }
    }

    suspend fun setLastSyncStatus(status: String) {
        appContext.registerDataStore.edit { prefs ->
            prefs[lastSyncKey] = status
        }
    }

    suspend fun updateLastActiveMillis(millis: Long) {
        appContext.registerDataStore.edit { prefs ->
            prefs[lastActiveMillisKey] = millis
        }
    }

    suspend fun setBackupScheduleFrequency(frequency: BackupScheduleFrequency) {
        appContext.registerDataStore.edit { prefs ->
            prefs[backupScheduleKey] = frequency.name
        }
    }

    suspend fun recordBackupTimestamp(millis: Long, summary: String) {
        appContext.registerDataStore.edit { prefs ->
            prefs[lastBackupAtMillisKey] = millis
            prefs[lastBackupSummaryKey] = summary.take(240)
        }
    }

    fun saveLocalRecoverySnapshotJson(json: String): Boolean = try {
        val dir = File(appContext.filesDir, "backups").apply { mkdirs() }
        File(dir, "recovery_latest.json").writeText(json)
        true
    } catch (_: Exception) {
        false
    }

    fun readLocalRecoverySnapshotJson(): String? = try {
        val f = File(File(appContext.filesDir, "backups"), "recovery_latest.json")
        if (f.exists()) f.readText() else null
    } catch (_: Exception) {
        null
    }

    fun saveLocalSnapshotArchive(
        jsonText: String,
        checksum: String,
        recordCount: Int,
        backupType: BackupType
    ): Boolean = try {
        saveLocalRecoverySnapshotJson(jsonText)
        val snapDir = File(File(appContext.filesDir, "backups"), "snapshots").apply { mkdirs() }
        val ts = System.currentTimeMillis()
        val fileName = "snap_${ts}_${backupType.name.lowercase()}_${recordCount}_${checksum.take(8)}.json"
        File(snapDir, fileName).writeText(jsonText)
        // Retain up to 25 local snapshot archives cleanly
        val sorted = snapDir.listFiles()?.sortedByDescending { it.lastModified() } ?: emptyList()
        sorted.drop(25).forEach { it.delete() }
        true
    } catch (_: Exception) {
        false
    }

    fun listLocalBackupSnapshots(): List<LocalBackupSnapshotMeta> = try {
        val snapDir = File(File(appContext.filesDir, "backups"), "snapshots")
        if (!snapDir.exists()) emptyList()
        else {
            snapDir.listFiles()
                ?.filter { it.isFile && it.name.endsWith(".json") }
                ?.sortedByDescending { it.lastModified() }
                ?.mapNotNull { f ->
                    val parts = f.nameWithoutExtension.split("_")
                    val ts = parts.getOrNull(1)?.toLongOrNull() ?: f.lastModified()
                    val typeRaw = parts.getOrNull(2)?.uppercase()
                    val recCount = parts.getOrNull(3)?.toIntOrNull() ?: 0
                    val shaShort = parts.getOrNull(4).orEmpty()
                    LocalBackupSnapshotMeta(
                        fileName = f.name,
                        createdAtMillis = ts,
                        sizeBytes = f.length(),
                        sha256 = shaShort,
                        recordCount = recCount,
                        backupType = BackupType.fromRaw(typeRaw)
                    )
                } ?: emptyList()
        }
    } catch (_: Exception) {
        emptyList()
    }

    fun readLocalSnapshotArchive(fileName: String): String? = try {
        val safeName = File(fileName).name
        val f = File(File(File(appContext.filesDir, "backups"), "snapshots"), safeName)
        if (f.exists()) f.readText() else null
    } catch (_: Exception) {
        null
    }

    fun deleteLocalSnapshotArchive(fileName: String): Boolean = try {
        val safeName = File(fileName).name
        val f = File(File(File(appContext.filesDir, "backups"), "snapshots"), safeName)
        if (f.exists()) f.delete() else false
    } catch (_: Exception) {
        false
    }

    suspend fun setRetentionPolicy(policy: BackupRetentionPolicy) {
        appContext.registerDataStore.edit { prefs ->
            prefs[retentionPolicyKey] = JSONObject().apply {
                put("dailyCount", policy.dailyCount.coerceIn(1, 30))
                put("weeklyCount", policy.weeklyCount.coerceIn(1, 24))
                put("monthlyCount", policy.monthlyCount.coerceIn(1, 36))
                put("autoPruneEnabled", policy.autoPruneEnabled)
            }.toString()
        }
    }

    suspend fun recordLastBackupFailure(message: String?) {
        appContext.registerDataStore.edit { prefs ->
            if (message.isNullOrBlank()) {
                prefs.remove(lastBackupFailureKey)
            } else {
                prefs[lastBackupFailureKey] = message.take(300)
            }
        }
    }

    private fun parseRetentionPolicy(raw: String?): BackupRetentionPolicy {
        if (raw.isNullOrBlank()) return BackupRetentionPolicy()
        return try {
            val obj = JSONObject(raw)
            BackupRetentionPolicy(
                dailyCount = obj.optInt("dailyCount", 7).coerceIn(1, 30),
                weeklyCount = obj.optInt("weeklyCount", 4).coerceIn(1, 24),
                monthlyCount = obj.optInt("monthlyCount", 12).coerceIn(1, 36),
                autoPruneEnabled = obj.optBoolean("autoPruneEnabled", false)
            )
        } catch (_: Exception) {
            BackupRetentionPolicy()
        }
    }

    fun computeLocalStorageBytes(): Long {
        fun dirSize(dir: File?): Long {
            if (dir == null || !dir.exists()) return 0L
            return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        }
        return dirSize(File(appContext.filesDir, "optimized_docs")) +
            dirSize(File(appContext.filesDir, "backups")) +
            dirSize(appContext.cacheDir)
    }

    suspend fun recordLoginEvent(entry: String) {
        appContext.registerDataStore.edit { prefs ->
            val current = parseLoginHistory(prefs[loginHistoryKey]).toMutableList()
            current.add(0, entry)
            val trimmed = current.take(15)
            val arr = JSONArray()
            trimmed.forEach { arr.put(it) }
            prefs[loginHistoryKey] = arr.toString()
        }
    }

    suspend fun saveDraft(draft: LocalDraftNote) {
        appContext.registerDataStore.edit { prefs ->
            val list = parseDrafts(prefs[draftsKey]).filterNot { it.localId == draft.localId }.toMutableList()
            list.add(0, draft)
            prefs[draftsKey] = encodeDrafts(list)
        }
    }

    suspend fun removeDraft(localId: String) {
        appContext.registerDataStore.edit { prefs ->
            val list = parseDrafts(prefs[draftsKey]).filterNot { it.localId == localId }
            prefs[draftsKey] = encodeDrafts(list)
        }
    }

    fun observeOnlineStatus(): Flow<Boolean> = callbackFlow {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

        fun checkOnline(): Boolean {
            val net = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(net) ?: return false
            return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }

        trySend(checkOnline())

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                trySend(true)
            }

            override fun onLost(network: Network) {
                trySend(checkOnline())
            }

            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                trySend(networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET))
            }
        }

        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        cm.registerNetworkCallback(request, callback)
        awaitClose { cm.unregisterNetworkCallback(callback) }
    }.distinctUntilChanged()

    private fun parseDrafts(raw: String?): List<LocalDraftNote> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { idx ->
                val obj = arr.getJSONObject(idx)
                val tagsArr = obj.optJSONArray("tags") ?: JSONArray()
                val tags = (0 until tagsArr.length()).map { tagsArr.getString(it) }
                LocalDraftNote(
                    localId = obj.getString("localId"),
                    remoteNoteId = obj.optString("remoteNoteId").takeIf { it.isNotBlank() },
                    title = obj.optString("title"),
                    content = obj.optString("content"),
                    category = obj.optString("category", "General"),
                    tags = tags,
                    templateName = obj.optString("templateName", "Standard Register"),
                    highlighted = obj.optBoolean("highlighted", false),
                    baseRemoteUpdatedMillis = obj.optLong("baseRemoteUpdatedMillis", 0L),
                    savedAtMillis = obj.optLong("savedAtMillis", 0L)
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun encodeDrafts(drafts: List<LocalDraftNote>): String {
        val arr = JSONArray()
        drafts.forEach { d ->
            val obj = JSONObject().apply {
                put("localId", d.localId)
                put("remoteNoteId", d.remoteNoteId ?: "")
                put("title", d.title)
                put("content", d.content)
                put("category", d.category)
                put("tags", JSONArray(d.tags))
                put("templateName", d.templateName)
                put("highlighted", d.highlighted)
                put("baseRemoteUpdatedMillis", d.baseRemoteUpdatedMillis)
                put("savedAtMillis", d.savedAtMillis)
            }
            arr.put(obj)
        }
        return arr.toString()
    }

    private val pendingUploadsKey = stringPreferencesKey("pending_upload_queue_json")
    private val lastSyncMillisKey = longPreferencesKey("last_sync_millis")

    val pendingUploadsFlow: Flow<List<com.example.data.model.PendingUploadItem>> =
        appContext.registerDataStore.data.map { prefs ->
            parsePendingUploads(prefs[pendingUploadsKey])
        }

    val lastSyncMillisFlow: Flow<Long> = appContext.registerDataStore.data.map { prefs ->
        prefs[lastSyncMillisKey] ?: 0L
    }

    suspend fun enqueuePendingUpload(item: com.example.data.model.PendingUploadItem) {
        appContext.registerDataStore.edit { prefs ->
            val current = parsePendingUploads(prefs[pendingUploadsKey])
                .filterNot { it.localId == item.localId }
                .toMutableList()
            current.add(0, item)
            prefs[pendingUploadsKey] = encodePendingUploads(current)
        }
    }

    suspend fun removePendingUpload(localId: String) {
        appContext.registerDataStore.edit { prefs ->
            val current = parsePendingUploads(prefs[pendingUploadsKey])
                .filterNot { it.localId == localId }
            prefs[pendingUploadsKey] = encodePendingUploads(current)
        }
    }

    suspend fun markPendingUploadConflict(localId: String, reason: String) {
        appContext.registerDataStore.edit { prefs ->
            val current = parsePendingUploads(prefs[pendingUploadsKey]).map { item ->
                if (item.localId == localId) {
                    item.copy(
                        status = com.example.data.model.PendingUploadStatus.CONFLICT.name,
                        conflictReason = reason
                    )
                } else {
                    item
                }
            }
            prefs[pendingUploadsKey] = encodePendingUploads(current)
        }
    }

    suspend fun recordSyncCompletedMillis(millis: Long = System.currentTimeMillis()) {
        appContext.registerDataStore.edit { prefs ->
            prefs[lastSyncMillisKey] = millis
        }
    }

    private fun parsePendingUploads(raw: String?): List<com.example.data.model.PendingUploadItem> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { idx ->
                val obj = arr.getJSONObject(idx)
                com.example.data.model.PendingUploadItem(
                    localId = obj.getString("localId"),
                    existingDocId = obj.optString("existingDocId", ""),
                    title = obj.optString("title", ""),
                    category = obj.optString("category", "Administrative Documents"),
                    refNumber = obj.optString("refNumber", ""),
                    description = obj.optString("description", ""),
                    fileType = obj.optString("fileType", "PDF"),
                    fileSizeBytes = obj.optLong("fileSizeBytes", 0L),
                    compressedSizeBytes = obj.optLong("compressedSizeBytes", 0L),
                    contentHash = obj.optString("contentHash", ""),
                    localUriString = obj.optString("localUriString", ""),
                    workspaceId = obj.optString("workspaceId", "default"),
                    sharedScope = obj.optString("sharedScope", "PRIVATE"),
                    languageCode = obj.optString("languageCode", "bn"),
                    createdAtMillis = obj.optLong("createdAtMillis", 0L),
                    status = obj.optString("status", com.example.data.model.PendingUploadStatus.PENDING.name),
                    conflictReason = obj.optString("conflictReason", "")
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun encodePendingUploads(items: List<com.example.data.model.PendingUploadItem>): String {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(JSONObject().apply {
                put("localId", item.localId)
                put("existingDocId", item.existingDocId)
                put("title", item.title)
                put("category", item.category)
                put("refNumber", item.refNumber)
                put("description", item.description)
                put("fileType", item.fileType)
                put("fileSizeBytes", item.fileSizeBytes)
                put("compressedSizeBytes", item.compressedSizeBytes)
                put("contentHash", item.contentHash)
                put("localUriString", item.localUriString)
                put("workspaceId", item.workspaceId)
                put("sharedScope", item.sharedScope)
                put("languageCode", item.languageCode)
                put("createdAtMillis", item.createdAtMillis)
                put("status", item.status)
                put("conflictReason", item.conflictReason)
            })
        }
        return arr.toString()
    }

    suspend fun savePhoneOtpGuard(snapshot: PhoneOtpGuardSnapshot) {
        appContext.registerDataStore.edit { prefs ->
            val obj = JSONObject().apply {
                put("sendTimestampsMs", JSONArray(snapshot.sendTimestampsMs))
                put("resendAvailableAtMs", snapshot.resendAvailableAtMs)
                put("otpExpiresAtMs", snapshot.otpExpiresAtMs)
                put("failedVerifyAttempts", snapshot.failedVerifyAttempts)
            }
            prefs[phoneOtpGuardKey] = obj.toString()
        }
    }

    suspend fun setPhoneProviderConfig(provider: PhoneAuthProviderType, smsOtpEnabled: Boolean) {
        appContext.registerDataStore.edit { prefs ->
            prefs[phoneAuthProviderKey] = provider.name
            prefs[smsOtpEnabledKey] = smsOtpEnabled
        }
    }

    suspend fun setActiveLocalAccountUid(uid: String?) {
        appContext.registerDataStore.edit { prefs ->
            if (uid.isNullOrBlank()) {
                prefs.remove(activeLocalAccountUidKey)
            } else {
                prefs[activeLocalAccountUidKey] = uid.trim()
            }
        }
    }

    suspend fun setAiPrivacyConsent(accepted: Boolean) {
        appContext.registerDataStore.edit { prefs ->
            prefs[aiPrivacyConsentKey] = accepted
        }
    }

    private fun parsePhoneGuard(raw: String?): PhoneOtpGuardSnapshot {
        if (raw.isNullOrBlank()) return PhoneOtpGuardSnapshot()
        return try {
            val obj = JSONObject(raw)
            val arr = obj.optJSONArray("sendTimestampsMs") ?: JSONArray()
            val stamps = (0 until arr.length()).map { arr.optLong(it) }.filter { it > 0L }
            PhoneOtpGuardSnapshot(
                sendTimestampsMs = stamps,
                resendAvailableAtMs = obj.optLong("resendAvailableAtMs", 0L),
                otpExpiresAtMs = obj.optLong("otpExpiresAtMs", 0L),
                failedVerifyAttempts = obj.optInt("failedVerifyAttempts", 0)
            )
        } catch (_: Exception) {
            PhoneOtpGuardSnapshot()
        }
    }

    private fun parseLoginHistory(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { arr.getString(it) }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
