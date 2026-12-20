package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AdminReport
import com.example.data.model.AiAssistantMode
import com.example.data.model.AiAssistantSession
import com.example.data.model.AiChatTurn
import com.example.data.model.AppLanguage
import com.example.ui.theme.DeepForestGreen
import com.example.ui.theme.DeepRoyalBlue
import com.example.ui.theme.MutedGold
import com.example.ui.theme.StatusIncome
import com.example.ui.theme.StatusWarning

@Composable
fun SmartAiAssistantScreen(
    language: AppLanguage,
    privacyConsentAccepted: Boolean,
    chatTurns: List<AiChatTurn>,
    streamingText: String,
    isLoading: Boolean,
    formIssues: List<String>,
    savedSessions: List<AiAssistantSession>,
    activeDraftReport: AdminReport?,
    onSetPrivacyConsent: (Boolean) -> Unit,
    onAskAssistant: (String, AiAssistantMode, String, String) -> Unit,
    onRunFormCheck: (String, String, String) -> Unit,
    onApplySuggestionToDraft: (Int, String) -> Unit,
    onLoadSession: (AiAssistantSession) -> Unit,
    onNewSession: () -> Unit,
    onDeleteSession: (String) -> Unit,
    onOpenReportWizard: () -> Unit
) {
    val bn = language == AppLanguage.BENGALI
    var selectedMode by remember { mutableStateOf(AiAssistantMode.GUIDE) }
    var promptInput by remember { mutableStateOf("") }
    var draftTitleInput by remember(activeDraftReport?.title) {
        mutableStateOf(activeDraftReport?.title.orEmpty())
    }
    var draftPeriodInput by remember(activeDraftReport?.periodLabel) {
        mutableStateOf(activeDraftReport?.periodLabel.orEmpty())
    }
    var draftBodyInput by remember(activeDraftReport?.generalSummary) {
        mutableStateOf(activeDraftReport?.generalSummary.orEmpty())
    }
    var showFormInspector by remember { mutableStateOf(false) }

    val quickPrompts = if (bn) {
        listOf(
            "অ্যাপের প্রধান ফিচার ও নতুন রিপোর্ট তৈরির ধাপগুলো বুঝিয়ে দিন।" to AiAssistantMode.GUIDE,
            "আমার খসড়া রিপোর্টের ভাষা, বানান ও বিন্যাস উন্নত করে দিন।" to AiAssistantMode.SPELL_GRAMMAR,
            "সর্বশেষ প্রশাসনিক ও আর্থিক রিপোর্টের সারসংক্ষেপ দিন।" to AiAssistantMode.REPORT_SUMMARY,
            "PDF ও Excel রিপোর্টের আয়, ব্যয় ও স্থিতি হিসাব বুঝিয়ে দিন।" to AiAssistantMode.PDF_EXCEL_EXPLAIN
        )
    } else {
        listOf(
            "Explain E-Register modules and how to create a new report." to AiAssistantMode.GUIDE,
            "Improve spelling, grammar, and formatting of my draft summary." to AiAssistantMode.SPELL_GRAMMAR,
            "Summarize the latest administrative report concisely." to AiAssistantMode.REPORT_SUMMARY,
            "Explain PDF & Excel income, expenditure, and balance metrics." to AiAssistantMode.PDF_EXCEL_EXPLAIN
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("smart_ai_assistant_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Safety & Non-Autonomous Policy Notice
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = DeepRoyalBlue.copy(alpha = 0.08f)),
                border = BorderStroke(1.dp, DeepRoyalBlue.copy(alpha = 0.35f))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Shield, contentDescription = null, tint = DeepRoyalBlue)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (bn) "স্মার্ট AI সহায়ক — নিরাপত্তা ও নিয়ন্ত্রণ নীতি" else "Smart AI Assistant — Safety & User Control",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = DeepRoyalBlue
                        )
                    }
                    Text(
                        text = if (bn) {
                            "AI কখনোই নিজে থেকে রিপোর্ট জমা দেয় না, অনুমোদন করে না, সার্টিফিকেট ইস্যু করে না বা আপনার অনুমতি ছাড়া কোনো তথ্য পরিবর্তন করে না।"
                        } else {
                            "AI never submits or approves reports, never auto-issues certificates, and never modifies records without your explicit confirmation."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        // Explicit Privacy Consent Card
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (privacyConsentAccepted) {
                        StatusIncome.copy(alpha = 0.08f)
                    } else {
                        StatusWarning.copy(alpha = 0.12f)
                    }
                ),
                border = BorderStroke(1.dp, if (privacyConsentAccepted) StatusIncome else MutedGold)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.PrivacyTip, contentDescription = null, tint = DeepForestGreen, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (bn) "গোপনীয়তা ও PII সুরক্ষা সম্মতি" else "Privacy & PII Protection Consent",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = if (bn) {
                                "ফোন, ইমেইল ও ব্যক্তিগত তথ্য স্বয়ংক্রিয়ভাবে গোপন (Redact) করে কেবল প্রশাসনিক নির্দেশনা ও সারসংক্ষেপের জন্য AI ব্যবহৃত হবে।"
                            } else {
                                "Phone numbers, emails & identifiers are automatically redacted before AI requests; responses remain advisory only."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Switch(
                        checked = privacyConsentAccepted,
                        onCheckedChange = onSetPrivacyConsent,
                        modifier = Modifier.testTag("ai_privacy_consent_switch")
                    )
                }
            }
        }

        // Mode Filter Strip + Quick Actions
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (bn) "সহায়তার ধরন নির্বাচন করুন" else "Select Assistant Mode",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AiAssistantMode.entries.forEach { mode ->
                        FilterChip(
                            selected = selectedMode == mode,
                            onClick = { selectedMode = mode },
                            label = { Text(mode.label(language)) },
                            modifier = Modifier.testTag("ai_mode_${mode.name.lowercase()}")
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    quickPrompts.forEachIndexed { idx, (qText, qMode) ->
                        OutlinedButton(
                            onClick = {
                                selectedMode = qMode
                                promptInput = qText
                            },
                            modifier = Modifier.testTag("ai_quick_prompt_$idx")
                        ) {
                            Text(qText.take(36) + if (qText.length > 36) "..." else "")
                        }
                    }
                }
            }
        }

        // Form Completeness & Draft Text Checker
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Checklist, contentDescription = null, tint = DeepForestGreen)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (bn) "খসড়া ফর্ম যাচাই ও ভাষা উন্নয়ন" else "Draft Completeness & Text Helper",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        TextButton(onClick = { showFormInspector = !showFormInspector }) {
                            Text(if (showFormInspector) (if (bn) "সংকুচিত" else "Hide") else (if (bn) "খুলুন" else "Expand"))
                        }
                    }

                    if (showFormInspector) {
                        OutlinedTextField(
                            value = draftTitleInput,
                            onValueChange = { draftTitleInput = it },
                            label = { Text(if (bn) "রিপোর্টের শিরোনাম (ঐচ্ছিক)" else "Draft Report Title (optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("ai_draft_title_input")
                        )
                        OutlinedTextField(
                            value = draftPeriodInput,
                            onValueChange = { draftPeriodInput = it },
                            label = { Text(if (bn) "সময়কাল (যেমন 2026-12)" else "Period (e.g. 2026-12)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = draftBodyInput,
                            onValueChange = { draftBodyInput = it },
                            label = { Text(if (bn) "খসড়া অনুচ্ছেদ / সারসংক্ষেপ" else "Draft Text / Summary to Polish") },
                            minLines = 3,
                            modifier = Modifier.fillMaxWidth().testTag("ai_draft_body_input")
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    onRunFormCheck(draftTitleInput, draftPeriodInput, draftBodyInput)
                                },
                                modifier = Modifier.weight(1f).testTag("ai_run_form_check_button")
                            ) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (bn) "অসম্পূর্ণ তথ্য খুঁজুন" else "Check Completeness")
                            }
                            OutlinedButton(
                                onClick = onOpenReportWizard,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.EditNote, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (bn) "রিপোর্ট উইজার্ড" else "Report Wizard")
                            }
                        }
                        if (formIssues.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = StatusWarning.copy(alpha = 0.12f),
                                modifier = Modifier.fillMaxWidth().testTag("ai_form_issues_box")
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    formIssues.forEach { issue ->
                                        Text("• $issue", style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Question & Prompt Composer
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = promptInput,
                        onValueChange = { promptInput = it },
                        label = {
                            Text(
                                if (bn) "বাংলা বা ইংরেজিতে আপনার প্রশ্ন বা নির্দেশনা লিখুন..." else "Ask a question or paste report instructions (BN/EN)..."
                            )
                        },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth().testTag("ai_prompt_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = onNewSession,
                            modifier = Modifier.testTag("ai_new_session_button")
                        ) {
                            Icon(Icons.Filled.AddComment, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (bn) "নতুন কথোপকথন" else "New Thread")
                        }
                        Button(
                            onClick = {
                                val q = promptInput.trim()
                                if (q.isNotEmpty()) {
                                    onAskAssistant(q, selectedMode, draftTitleInput, draftBodyInput)
                                    promptInput = ""
                                }
                            },
                            enabled = privacyConsentAccepted && !isLoading && promptInput.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = DeepForestGreen),
                            modifier = Modifier.testTag("ai_send_button")
                        ) {
                            if (isLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                            Spacer(Modifier.width(6.dp))
                            Text(if (bn) "জিজ্ঞাসা করুন" else "Ask Assistant")
                        }
                    }
                }
            }
        }

        // Chat Turns
        if (chatTurns.isEmpty() && streamingText.isBlank()) {
            item {
                EmptyRegisterState(
                    title = if (bn) "AI সহায়ক প্রস্তুত" else "AI Assistant Ready",
                    hint = if (bn) "উপরের গোপনীয়তা সম্মতি চালু করে যেকোনো প্রশ্ন বা খসড়া উন্নয়নের অনুরোধ পাঠান।" else "Enable privacy consent above and ask about features, report polish, summaries, or PDF/Excel metrics.",
                    icon = Icons.Filled.AutoAwesome
                )
            }
        }

        itemsIndexed(chatTurns) { index, turn ->
            val isAssistant = turn.role == "assistant"
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isAssistant) {
                        MaterialTheme.colorScheme.surface
                    } else {
                        DeepRoyalBlue.copy(alpha = 0.08f)
                    }
                ),
                border = BorderStroke(
                    1.dp,
                    if (isAssistant) MaterialTheme.colorScheme.outline else DeepRoyalBlue.copy(alpha = 0.3f)
                ),
                modifier = Modifier.fillMaxWidth().testTag("ai_turn_card_$index")
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (isAssistant) (if (bn) "স্মার্ট AI সহায়ক" else "Smart AI Assistant") else (if (bn) "আপনি" else "You"),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (isAssistant) DeepForestGreen else DeepRoyalBlue
                        )
                        Text(
                            text = turn.timestampLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = turn.text,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    if (isAssistant && turn.suggestedDraftText.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = DeepForestGreen.copy(alpha = 0.08f),
                            border = BorderStroke(1.dp, DeepForestGreen.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = if (bn) "প্রস্তাবিত সংশোধিত খসড়া (সম্মতি সাপেক্ষে প্রয়োগ করুন)" else "Suggested Draft Revision (Requires Confirmation)",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = DeepForestGreen
                                )
                                Text(turn.suggestedDraftText, style = MaterialTheme.typography.bodySmall)
                                Button(
                                    onClick = { onApplySuggestionToDraft(index, turn.suggestedDraftText) },
                                    enabled = !turn.appliedToDraft,
                                    colors = ButtonDefaults.buttonColors(containerColor = DeepForestGreen),
                                    modifier = Modifier.testTag("ai_apply_suggestion_$index")
                                ) {
                                    Text(
                                        if (turn.appliedToDraft) {
                                            if (bn) "খসড়ায় যুক্ত হয়েছে" else "Applied to Draft"
                                        } else {
                                            if (bn) "নিশ্চিত করে খসড়ায় যুক্ত করুন" else "Confirm & Apply to Draft"
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (streamingText.isNotBlank()) {
            item {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, DeepForestGreen)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = if (bn) "উত্তর তৈরি হচ্ছে..." else "Generating response...",
                            style = MaterialTheme.typography.labelMedium,
                            color = DeepForestGreen,
                            fontWeight = FontWeight.Bold
                        )
                        Text(streamingText, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }

        // Saved Assistant History Sessions
        if (savedSessions.isNotEmpty()) {
            item {
                Spacer(Modifier.height(4.dp))
                SectionTitleRow(title = if (bn) "সংরক্ষিত AI সেশনসমূহ" else "Saved Assistant Threads")
                Spacer(Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    savedSessions.take(8).forEach { sess ->
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.History, contentDescription = null, tint = DeepRoyalBlue, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Column {
                                        Text(sess.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            "${AiAssistantMode.fromRaw(sess.mode).label(language)} • ${sess.turns.size} turns",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Row {
                                    TextButton(onClick = { onLoadSession(sess) }) {
                                        Text(if (bn) "খুলুন" else "Open")
                                    }
                                    IconButton(onClick = { onDeleteSession(sess.id) }) {
                                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete session")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
