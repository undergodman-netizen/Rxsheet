package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.ai.AiChatMessage
import com.example.domain.ai.AiChatRole
import com.example.domain.ai.AiChatSession
import com.example.domain.ai.ClinicalAiPromptRegistry
import com.example.ui.designsystem.rxCanvasBackground
import com.example.ui.state.AiChatAction
import com.example.ui.state.AiChatUiState
import com.example.ui.theme.RxCorners
import com.example.ui.theme.RxSpacing
import com.example.ui.theme.RxTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Minimal, first-principles AI Clinical Consult workspace aligned with RxSheet's
 * Architectural Stone / Surgical Forest aesthetic.
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun AiChatWorkspace(
    uiState: AiChatUiState,
    onAction: (AiChatAction) -> Unit,
    onBack: () -> Unit,
    onOpenFormulary: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val ext = RxTheme.extended
    val glass = RxTheme.glass
    val listState = rememberLazyListState()
    val clipboardManager = LocalClipboardManager.current
    val toastController = LocalToastController.current

    LaunchedEffect(uiState.messages.size, uiState.streamingText.length, uiState.isLoadingFirstToken) {
        val totalItems = uiState.messages.size +
            (if (uiState.isGenerating) 1 else 0) +
            (if (uiState.errorMessage != null) 1 else 0)
        if (totalItems > 0) {
            listState.animateScrollToItem(totalItems - 1)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .rxCanvasBackground()
            .testTag("ai_chat_workspace_root"),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .imePadding()
        ) {
            // Minimal Architectural Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = RxSpacing.sm, vertical = RxSpacing.sm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("ai_chat_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_navigate_back),
                            tint = colorScheme.onBackground
                        )
                    }
                    Column(modifier = Modifier.padding(start = RxSpacing.xs)) {
                        Text(
                            text = stringResource(R.string.ai_chat_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (uiState.activeSessionId != null) {
                            Text(
                                text = uiState.activeSessionTitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.inkSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { onAction(AiChatAction.OpenPromptSheet) },
                        modifier = Modifier.testTag("ai_chat_prompt_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = stringResource(R.string.ai_chat_cd_edit_prompt),
                            tint = if (uiState.isUsingCustomPrompt) colorScheme.primary else ext.inkSecondary
                        )
                    }
                    IconButton(
                        onClick = { onAction(AiChatAction.OpenSessionsSheet) },
                        modifier = Modifier.testTag("ai_chat_history_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.List,
                            contentDescription = stringResource(R.string.ai_chat_cd_sessions),
                            tint = ext.inkSecondary
                        )
                    }
                    IconButton(
                        onClick = { onAction(AiChatAction.StartNewSession) },
                        modifier = Modifier.testTag("ai_chat_new_case_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.ai_chat_cd_new_consult),
                            tint = colorScheme.primary
                        )
                    }
                }
            }

            HorizontalDivider(color = ext.subtleOutline)

            // Compact Anonymized Context & Connectivity Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = RxSpacing.lg, vertical = RxSpacing.sm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(RxSpacing.sm)
            ) {
                if (uiState.hasPatientContext) {
                    val active = uiState.attachPatientContext
                    Surface(
                        onClick = { onAction(AiChatAction.ToggleAttachPatientContext) },
                        shape = RxCorners.Pill,
                        color = if (active) colorScheme.primaryContainer else glass.cardSurface,
                        border = BorderStroke(
                            1.dp,
                            if (active) colorScheme.primary.copy(alpha = 0.4f) else glass.cardBorder
                        ),
                        modifier = Modifier
                            .heightIn(min = 34.dp)
                            .testTag("ai_chat_context_toggle")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = RxSpacing.md, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (active) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = colorScheme.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            Text(
                                text = if (active) {
                                    "Context · ${uiState.patientContextBadge}"
                                } else {
                                    "Context Off"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = if (active) colorScheme.onPrimaryContainer else ext.inkSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                } else {
                    Surface(
                        onClick = { onAction(AiChatAction.OpenPatientContextEditor) },
                        shape = RxCorners.Pill,
                        color = glass.cardSurface,
                        border = BorderStroke(1.dp, glass.cardBorder),
                        modifier = Modifier
                            .heightIn(min = 34.dp)
                            .testTag("ai_chat_add_context_chip")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = RxSpacing.md, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                tint = ext.inkSecondary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = stringResource(R.string.ai_chat_add_patient_context),
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.inkSecondary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                // Subtle Online/Offline dot indicator
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(RxCorners.Pill)
                            .background(if (uiState.isOnline) ext.successContent else ext.warningContent)
                    )
                    Text(
                        text = if (uiState.isOnline) {
                            stringResource(R.string.ai_chat_status_online)
                        } else {
                            stringResource(R.string.status_offline)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.inkMuted
                    )
                }
            }

            if (!uiState.isOnline) {
                Surface(
                    color = ext.warningContainer,
                    border = BorderStroke(1.dp, ext.warningBorder),
                    shape = RxCorners.Card,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = RxSpacing.lg, vertical = RxSpacing.xs)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = RxSpacing.md, vertical = RxSpacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(RxSpacing.sm)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Warning,
                            contentDescription = null,
                            tint = ext.warningContent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = stringResource(R.string.ai_chat_offline_banner),
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.warningContent
                        )
                    }
                }
            }

            // Message Feed or Minimal Zero-State
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                if (uiState.messages.isEmpty() && !uiState.isGenerating && uiState.errorMessage == null) {
                    AiChatEmptyState(
                        hasPatientContext = uiState.hasPatientContext,
                        onSelectStarter = { starter ->
                            val autoSend = starter.id == "rx_review" && uiState.hasPatientContext
                            onAction(AiChatAction.ApplyStarter(starter.templatePrefix, sendImmediately = autoSend))
                        }
                    )
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("ai_chat_message_list"),
                        contentPadding = PaddingValues(
                            horizontal = RxSpacing.lg,
                            vertical = RxSpacing.md
                        ),
                        verticalArrangement = Arrangement.spacedBy(RxSpacing.md)
                    ) {
                        items(
                            items = uiState.messages,
                            key = { msg -> if (msg.id > 0L) msg.id else "${msg.role.wireValue}_${msg.createdAtMs}" }
                        ) { message ->
                            if (message.role == AiChatRole.USER) {
                                UserMessageBlock(text = message.content)
                            } else {
                                AssistantMessageBlock(
                                    text = message.content,
                                    modelLabel = message.modelUsed,
                                    onCopy = {
                                        clipboardManager.setText(AnnotatedString(message.content))
                                        toastController.show(
                                            title = "Copied response",
                                            tone = ToastTone.INFO
                                        )
                                    },
                                    onLookupDrug = onOpenFormulary
                                )
                            }
                        }

                        if (uiState.isGenerating) {
                            item(key = "streaming_turn") {
                                StreamingAssistantBlock(
                                    isWaitingForFirstToken = uiState.isLoadingFirstToken,
                                    streamingText = uiState.streamingText,
                                    modelLabel = uiState.activeModelLabel,
                                    onStop = { onAction(AiChatAction.StopGenerating) }
                                )
                            }
                        }

                        if (uiState.errorMessage != null) {
                            item(key = "error_banner") {
                                AiChatErrorCard(
                                    message = uiState.errorMessage,
                                    onRetry = { onAction(AiChatAction.RetryLastMessage) },
                                    onDismiss = { onAction(AiChatAction.DismissError) }
                                )
                            }
                        }
                    }
                }
            }

            // Minimal Composer Bar
            HorizontalDivider(color = ext.subtleOutline)
            Surface(
                color = glass.cardSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = RxSpacing.md, vertical = RxSpacing.sm),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(RxSpacing.sm)
                ) {
                    OutlinedTextField(
                        value = uiState.inputText,
                        onValueChange = { onAction(AiChatAction.UpdateInput(it)) },
                        placeholder = {
                            Text(
                                text = stringResource(R.string.ai_chat_input_placeholder),
                                style = MaterialTheme.typography.bodyMedium,
                                color = ext.inkMuted
                            )
                        },
                        maxLines = 5,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = colorScheme.onSurface
                        ),
                        shape = RxCorners.Input,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Sentences,
                            imeAction = ImeAction.Send
                        ),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                if (!uiState.isGenerating && uiState.inputText.isNotBlank()) {
                                    onAction(AiChatAction.SendMessage)
                                }
                            }
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = colorScheme.primary,
                            unfocusedBorderColor = glass.cardBorder,
                            focusedContainerColor = colorScheme.background,
                            unfocusedContainerColor = colorScheme.background
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ai_chat_input_field")
                    )

                    val canSend = !uiState.isGenerating && uiState.inputText.isNotBlank() && uiState.isOnline
                    Surface(
                        onClick = {
                            if (uiState.isGenerating) {
                                onAction(AiChatAction.StopGenerating)
                            } else if (canSend) {
                                onAction(AiChatAction.SendMessage)
                            }
                        },
                        enabled = uiState.isGenerating || canSend,
                        shape = RxCorners.Input,
                        color = when {
                            uiState.isGenerating -> ext.emergencyContainer
                            canSend -> colorScheme.primary
                            else -> ext.disabledContainer
                        },
                        border = if (uiState.isGenerating) BorderStroke(1.dp, ext.emergencyBorder) else null,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag(if (uiState.isGenerating) "ai_chat_stop_button" else "ai_chat_send_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (uiState.isGenerating) Icons.Rounded.Close else Icons.AutoMirrored.Rounded.Send,
                                contentDescription = if (uiState.isGenerating) {
                                    stringResource(R.string.ai_chat_cd_stop)
                                } else {
                                    stringResource(R.string.ai_chat_cd_send)
                                },
                                tint = when {
                                    uiState.isGenerating -> ext.emergencyContent
                                    canSend -> colorScheme.onPrimary
                                    else -> ext.disabledContent
                                },
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (uiState.showSessionsSheet) {
        AiSessionsBottomSheet(
            sessions = uiState.sessions,
            activeSessionId = uiState.activeSessionId,
            onSelectSession = { onAction(AiChatAction.SelectSession(it)) },
            onDeleteSession = { onAction(AiChatAction.DeleteSession(it)) },
            onNewSession = { onAction(AiChatAction.StartNewSession) },
            onDismiss = { onAction(AiChatAction.DismissSessionsSheet) }
        )
    }

    if (uiState.showPromptSheet) {
        PromptEditorBottomSheet(
            initialPrompt = uiState.effectivePromptForEditor,
            isCustom = uiState.isUsingCustomPrompt,
            onSave = { onAction(AiChatAction.SaveCustomPrompt(it)) },
            onResetDefault = { onAction(AiChatAction.ResetDefaultPrompt) },
            onDismiss = { onAction(AiChatAction.DismissPromptSheet) }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AiChatEmptyState(
    hasPatientContext: Boolean,
    onSelectStarter: (ClinicalAiPromptRegistry.QuickStarter) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val ext = RxTheme.extended
    val glass = RxTheme.glass

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = RxSpacing.xl, vertical = RxSpacing.xxl),
        verticalArrangement = Arrangement.spacedBy(RxSpacing.lg)
    ) {
        Text(
            text = stringResource(R.string.ai_chat_empty_title),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = colorScheme.onBackground
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(RxSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(RxSpacing.sm)
        ) {
            ClinicalAiPromptRegistry.QUICK_STARTERS.forEach { starter ->
                val enabled = starter.id != "rx_review" || hasPatientContext
                Surface(
                    onClick = { onSelectStarter(starter) },
                    enabled = enabled,
                    shape = RxCorners.Card,
                    color = if (enabled) glass.cardSurface else ext.disabledContainer,
                    border = BorderStroke(1.dp, glass.cardBorder),
                    modifier = Modifier
                        .heightIn(min = 44.dp)
                        .testTag("ai_starter_${starter.id}")
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = RxSpacing.md, vertical = RxSpacing.sm),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(
                            text = starter.label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Medium,
                            color = if (enabled) colorScheme.onSurface else ext.disabledContent
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun UserMessageBlock(text: String) {
    val colorScheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End
    ) {
        Surface(
            shape = RxCorners.Card,
            color = colorScheme.primaryContainer,
            border = BorderStroke(1.dp, colorScheme.primary.copy(alpha = 0.25f)),
            modifier = Modifier.widthIn(max = 560.dp)
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(horizontal = RxSpacing.md, vertical = RxSpacing.sm + 2.dp)
            )
        }
    }
}

@Composable
private fun AssistantMessageBlock(
    text: String,
    modelLabel: String?,
    onCopy: () -> Unit,
    onLookupDrug: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val ext = RxTheme.extended
    val glass = RxTheme.glass

    Surface(
        shape = RxCorners.Card,
        color = glass.cardSurface,
        border = BorderStroke(1.dp, glass.cardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(RxSpacing.md),
            verticalArrangement = Arrangement.spacedBy(RxSpacing.sm)
        ) {
            FormattedClinicalText(text = text)

            HorizontalDivider(color = ext.subtleOutline)

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = modelLabel ?: "Gemini",
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.inkMuted
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(RxSpacing.xs),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onLookupDrug,
                        contentPadding = PaddingValues(horizontal = RxSpacing.sm, vertical = 2.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.ai_chat_action_drugs),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    TextButton(
                        onClick = onCopy,
                        contentPadding = PaddingValues(horizontal = RxSpacing.sm, vertical = 2.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.action_copy),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StreamingAssistantBlock(
    isWaitingForFirstToken: Boolean,
    streamingText: String,
    modelLabel: String,
    onStop: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val ext = RxTheme.extended
    val glass = RxTheme.glass

    Surface(
        shape = RxCorners.Card,
        color = glass.cardSurface,
        border = BorderStroke(1.dp, colorScheme.primary.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ai_chat_streaming_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(RxSpacing.md),
            verticalArrangement = Arrangement.spacedBy(RxSpacing.sm)
        ) {
            if (isWaitingForFirstToken || streamingText.isEmpty()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(RxSpacing.sm)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = colorScheme.primary
                    )
                    Text(
                        text = stringResource(R.string.ai_chat_thinking_fmt, modelLabel),
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.inkSecondary
                    )
                }
            } else {
                FormattedClinicalText(text = streamingText)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(
                    onClick = onStop,
                    contentPadding = PaddingValues(horizontal = RxSpacing.sm, vertical = 2.dp)
                ) {
                    Text(
                        text = stringResource(R.string.ai_chat_action_stop),
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.emergencyContent
                    )
                }
            }
        }
    }
}

@Composable
private fun AiChatErrorCard(
    message: String,
    onRetry: () -> Unit,
    onDismiss: () -> Unit
) {
    val ext = RxTheme.extended
    Surface(
        shape = RxCorners.Card,
        color = ext.emergencyContainer,
        border = BorderStroke(1.dp, ext.emergencyBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ai_chat_error_card")
    ) {
        Column(
            modifier = Modifier.padding(RxSpacing.md),
            verticalArrangement = Arrangement.spacedBy(RxSpacing.sm)
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(RxSpacing.sm)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Warning,
                    contentDescription = null,
                    tint = ext.emergencyContent,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.emergencyContent,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onDismiss) {
                    Text(
                        text = stringResource(R.string.action_close),
                        style = MaterialTheme.typography.labelMedium,
                        color = ext.emergencyContent
                    )
                }
                TextButton(
                    onClick = onRetry,
                    modifier = Modifier.testTag("ai_chat_retry_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        tint = ext.emergencyContent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.action_retry),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = ext.emergencyContent
                    )
                }
            }
        }
    }
}

/**
 * Lightweight clinical markdown renderer for headings, bullets, and bold spans without heavy libs.
 */
@Composable
private fun FormattedClinicalText(
    text: String,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val lines = remember(text) { text.lines() }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        lines.forEach { rawLine ->
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) {
                Spacer(modifier = Modifier.height(2.dp))
            } else {
                val isHeading = trimmed.startsWith("#")
                val cleaned = when {
                    trimmed.startsWith("### ") -> trimmed.removePrefix("### ")
                    trimmed.startsWith("## ") -> trimmed.removePrefix("## ")
                    trimmed.startsWith("# ") -> trimmed.removePrefix("# ")
                    trimmed.startsWith("- ") -> "• ${trimmed.removePrefix("- ")}"
                    trimmed.startsWith("* ") -> "• ${trimmed.removePrefix("* ")}"
                    else -> trimmed
                }
                val styled = remember(cleaned, isHeading, colorScheme.onSurface, colorScheme.primary) {
                    buildClinicalAnnotatedString(
                        line = cleaned,
                        isHeading = isHeading,
                        primaryTint = colorScheme.primary
                    )
                }
                Text(
                    text = styled,
                    style = if (isHeading) {
                        MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    } else {
                        MaterialTheme.typography.bodyMedium
                    },
                    color = if (isHeading) colorScheme.primary else colorScheme.onSurface
                )
            }
        }
    }
}

private fun buildClinicalAnnotatedString(
    line: String,
    isHeading: Boolean,
    primaryTint: androidx.compose.ui.graphics.Color
): AnnotatedString = buildAnnotatedString {
    var idx = 0
    while (idx < line.length) {
        val startBold = line.indexOf("**", idx)
        if (startBold == -1) {
            append(line.substring(idx))
            break
        }
        if (startBold > idx) {
            append(line.substring(idx, startBold))
        }
        val endBold = line.indexOf("**", startBold + 2)
        if (endBold == -1) {
            append(line.substring(startBold))
            break
        }
        val boldSegment = line.substring(startBold + 2, endBold)
        withStyle(
            SpanStyle(
                fontWeight = FontWeight.SemiBold,
                color = if (isHeading) primaryTint else androidx.compose.ui.graphics.Color.Unspecified
            )
        ) {
            append(boldSegment)
        }
        idx = endBold + 2
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AiSessionsBottomSheet(
    sessions: List<AiChatSession>,
    activeSessionId: String?,
    onSelectSession: (String) -> Unit,
    onDeleteSession: (String) -> Unit,
    onNewSession: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val colorScheme = MaterialTheme.colorScheme
    val ext = RxTheme.extended
    val dateFormat = remember { SimpleDateFormat("dd MMM · HH:mm", Locale.getDefault()) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = RxSpacing.xl)
                .padding(bottom = RxSpacing.xl),
            verticalArrangement = Arrangement.spacedBy(RxSpacing.md)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.ai_chat_sessions_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = colorScheme.onSurface
                )
                TextButton(
                    onClick = onNewSession,
                    modifier = Modifier.testTag("ai_sessions_new_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(text = stringResource(R.string.ai_chat_action_new_case))
                }
            }

            if (sessions.isEmpty()) {
                Text(
                    text = stringResource(R.string.ai_chat_sessions_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.inkSecondary,
                    modifier = Modifier.padding(vertical = RxSpacing.lg)
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(RxSpacing.xs)
                ) {
                    items(sessions, key = { it.id }) { session ->
                        val isSelected = session.id == activeSessionId
                        Surface(
                            shape = RxCorners.Card,
                            color = if (isSelected) colorScheme.primaryContainer else colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectSession(session.id) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = RxSpacing.md, vertical = RxSpacing.sm),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = session.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isSelected) colorScheme.onPrimaryContainer else colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${dateFormat.format(Date(session.updatedAtMs))} · ${session.messageCount} msgs",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ext.inkSecondary
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteSession(session.id) }
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Delete,
                                        contentDescription = stringResource(R.string.action_confirm_delete),
                                        tint = ext.inkMuted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PromptEditorBottomSheet(
    initialPrompt: String,
    isCustom: Boolean,
    onSave: (String) -> Unit,
    onResetDefault: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val colorScheme = MaterialTheme.colorScheme
    val ext = RxTheme.extended
    var draftPrompt by remember(initialPrompt) { mutableStateOf(initialPrompt) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = RxSpacing.xl)
                .padding(bottom = RxSpacing.xl),
            verticalArrangement = Arrangement.spacedBy(RxSpacing.md)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(R.string.ai_chat_prompt_sheet_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.ai_chat_prompt_sheet_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.inkSecondary
                )
            }

            OutlinedTextField(
                value = draftPrompt,
                onValueChange = { draftPrompt = it },
                minLines = 8,
                maxLines = 14,
                textStyle = MaterialTheme.typography.bodySmall.copy(color = colorScheme.onSurface),
                shape = RxCorners.Input,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ai_chat_prompt_editor_field")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(RxSpacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isCustom || draftPrompt.trim() != ClinicalAiPromptRegistry.DEFAULT_SYSTEM_PROMPT.trim()) {
                    OutlinedButton(
                        onClick = {
                            draftPrompt = ClinicalAiPromptRegistry.DEFAULT_SYSTEM_PROMPT
                            onResetDefault()
                        },
                        modifier = Modifier.testTag("ai_chat_prompt_reset_button")
                    ) {
                        Text(text = stringResource(R.string.ai_chat_prompt_reset))
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
                TextButton(onClick = onDismiss) {
                    Text(text = stringResource(R.string.action_cancel))
                }
                Button(
                    onClick = { onSave(draftPrompt) },
                    modifier = Modifier.testTag("ai_chat_prompt_save_button")
                ) {
                    Text(text = stringResource(R.string.action_save_changes))
                }
            }
        }
    }
}
