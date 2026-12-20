package com.example.security

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.util.Log
import com.example.data.local.LocalAccountWorkspaceStore
import com.example.data.local.PreferencesAndOfflineStore
import com.example.data.model.BackupScheduleFrequency
import com.example.data.model.BackupType
import com.example.data.model.PhonePasswordAccountEngine
import com.example.data.firestore.RegisterRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * OS-level Android JobScheduler service for periodic background backups.
 * Avoids unnecessary WorkManager/background-permission bloat while ensuring reliable
 * network-aware, battery-friendly scheduled backup execution on Android 7.0+ (API 24+).
 */
class ScheduledBackupJobService : JobService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onStartJob(params: JobParameters?): Boolean {
        val ctx = applicationContext
        serviceScope.launch {
            var shouldReschedule = false
            try {
                val prefs = PreferencesAndOfflineStore(ctx)
                val freq = prefs.backupScheduleFlow.first()
                if (freq == BackupScheduleFrequency.OFF) {
                    jobFinished(params, false)
                    return@launch
                }
                val activeLocalUid = prefs.activeLocalAccountUidFlow.first()
                val firebaseUid = runCatching { Firebase.auth.currentUser?.uid }.getOrNull()
                val targetUid = firebaseUid ?: activeLocalUid
                if (targetUid.isNullOrBlank()) {
                    jobFinished(params, false)
                    return@launch
                }

                val workspaceStore = LocalAccountWorkspaceStore(ctx)
                val isLocal = PhonePasswordAccountEngine.isLocalPhoneUid(targetUid)
                if (isLocal) {
                    val bundle = workspaceStore.snapshot(targetUid)
                    val (jsonText, checksum) = RegisterRepository.buildBackupJsonPayload(
                        ownerUid = targetUid,
                        notes = bundle.notes,
                        meetings = bundle.meetings,
                        activities = bundle.activities,
                        transactions = bundle.transactions,
                        decisions = bundle.decisions,
                        documents = bundle.documents,
                        customRegisters = bundle.customRegisters,
                        reportDesigns = bundle.reportDesigns,
                        adminWorkspaces = bundle.adminWorkspaces,
                        adminReports = bundle.adminReports,
                        columnTemplates = bundle.columnTemplates,
                        registerTemplates = bundle.registerTemplates,
                        members = bundle.members,
                        profile = bundle.profile
                    )
                    val total = bundle.notes.size + bundle.meetings.size + bundle.activities.size +
                        bundle.transactions.size + bundle.decisions.size + bundle.documents.size +
                        bundle.customRegisters.size + bundle.reportDesigns.size +
                        bundle.adminWorkspaces.size + bundle.adminReports.size
                    prefs.saveLocalSnapshotArchive(
                        jsonText = jsonText,
                        checksum = checksum,
                        recordCount = total,
                        backupType = BackupType.SCHEDULED
                    )
                    prefs.recordBackupTimestamp(System.currentTimeMillis(), "SCHEDULED JSON ($total)")
                    prefs.recordLastBackupFailure(null)
                } else {
                    // For Google-signed cloud accounts, refresh local snapshot from cached recovery store or mark due for foreground cloud sync
                    val localSnap = prefs.readLocalRecoverySnapshotJson()
                    if (!localSnap.isNullOrBlank()) {
                        prefs.recordBackupTimestamp(System.currentTimeMillis(), "SCHEDULED_LOCAL_CHECK")
                    }
                }
            } catch (e: Exception) {
                val safe = SecurityRedactor.safeThrowableSummary(e, "Scheduled backup check failed")
                AppHealthMonitor.recordEvent("ScheduledBackupJob", "WARN", safe)
                Log.w("ScheduledBackupJob", "Background backup check failed: $safe")
                runCatching {
                    PreferencesAndOfflineStore(ctx).recordLastBackupFailure(
                        SecurityRedactor.redact(e.localizedMessage, 180).ifBlank { "Background scheduled backup interrupted" }
                    )
                }
                shouldReschedule = true
            } finally {
                jobFinished(params, shouldReschedule)
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters?): Boolean = true

    companion object {
        private const val JOB_ID = 13001

        fun schedule(context: Context, frequency: BackupScheduleFrequency) {
            val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
            if (frequency == BackupScheduleFrequency.OFF || frequency.intervalMillis <= 0L) {
                scheduler.cancel(JOB_ID)
                return
            }
            val component = ComponentName(context, ScheduledBackupJobService::class.java)
            val intervalMs = frequency.intervalMillis.coerceAtLeast(15L * 60L * 1000L)
            val info = JobInfo.Builder(JOB_ID, component)
                .setPeriodic(intervalMs)
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setRequiresBatteryNotLow(true)
                .build()
            scheduler.schedule(info)
        }
    }
}
