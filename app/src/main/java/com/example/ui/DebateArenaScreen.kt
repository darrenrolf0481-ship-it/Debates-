package com.example.ui

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Poll
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.VoteChoice
import com.example.ui.components.DebateAvatarStage
import com.example.ui.components.DebateMessageList
import com.example.ui.components.EngineConfigPanel
import com.example.ui.components.LiveDebatesSheet
import com.example.ui.components.LiveVotingBar
import com.example.ui.theme.LocalArenaColors
import com.example.viewmodel.DebateUiState
import com.example.viewmodel.DebateViewModel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DebateArenaScreen(
    viewModel: DebateViewModel,
    userEmail: String?,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showLivePollsSheet by remember { mutableStateOf(false) }

    val savedToastText = stringResource(R.string.export_saved_toast)
    val failedToastText = stringResource(R.string.export_failed_toast)

    val saveMarkdownLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/markdown")
    ) { uri ->
        if (uri != null) {
            val transcript = viewModel.buildMarkdownTranscript()
            val result = runCatching {
                context.contentResolver.openOutputStream(uri)?.use { stream ->
                    stream.write(transcript.toByteArray(Charsets.UTF_8))
                }
            }
            Toast.makeText(
                context,
                if (result.isSuccess) savedToastText else failedToastText,
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    val onSaveMarkdown: () -> Unit = {
        val dateStamp = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        saveMarkdownLauncher.launch("debate-transcript-$dateStamp.md")
    }

    val onShareTranscript: () -> Unit = {
        val transcript = viewModel.buildMarkdownTranscript()
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Synthetic Debate Transcript")
            putExtra(Intent.EXTRA_TEXT, transcript)
        }
        context.startActivity(Intent.createChooser(sendIntent, null))
    }

    if (showLivePollsSheet) {
        LiveDebatesSheet(
            debates = uiState.publicDebates,
            activeDebateId = uiState.activeDebate?.id,
            onSelectDebate = viewModel::selectLiveDebate,
            onStartNewDebate = viewModel::clearDebate,
            onDismiss = { showLivePollsSheet = false }
        )
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isExpandedLayout = maxWidth >= 840.dp
        var isSidebarExpanded by rememberSaveable { mutableStateOf(true) }
        val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

        if (isExpandedLayout) {
            Row(modifier = Modifier.fillMaxSize()) {
                AnimatedVisibility(visible = isSidebarExpanded) {
                    Row(modifier = Modifier.fillMaxHeight()) {
                        EngineConfigPanel(
                            settings = uiState.settings,
                            aeterna = uiState.aeterna,
                            nova = uiState.nova,
                            userEmail = userEmail,
                            showCloseButton = false,
                            onClose = { isSidebarExpanded = false },
                            onSettingsChange = viewModel::updateSettings,
                            onAeternaChange = viewModel::updateAeterna,
                            onNovaChange = viewModel::updateNova,
                            onPreviewVoice = viewModel::previewVoice,
                            onResetDefaults = viewModel::resetConfigurationDefaults,
                            onSignOut = onSignOut,
                            modifier = Modifier.width(340.dp)
                        )
                        VerticalDivider(color = LocalArenaColors.current.borderSubtle, thickness = 1.dp)
                    }
                }

                ArenaMainPane(
                    uiState = uiState,
                    onToggleSettings = { isSidebarExpanded = !isSidebarExpanded },
                    onOpenLivePolls = { showLivePollsSheet = true },
                    onToggleVoice = viewModel::toggleVoiceEnabled,
                    onSaveMarkdown = onSaveMarkdown,
                    onShareTranscript = onShareTranscript,
                    onClearDebate = viewModel::clearDebate,
                    onVote = viewModel::castVote,
                    onClosePoll = viewModel::closeActivePoll,
                    onSpeakMessage = viewModel::toggleSpeakMessage,
                    onContinueDebate = viewModel::continueDebate,
                    onDismissError = viewModel::dismissError,
                    onSelectQuickTopic = { topic -> viewModel.startDebate(topic) },
                    onTopicChange = viewModel::updateInputTopic,
                    onStartOrStop = {
                        if (uiState.isRunning) viewModel.stopDebate() else viewModel.startDebate()
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        } else {
            BackHandler(enabled = drawerState.isOpen) {
                scope.launch { drawerState.close() }
            }

            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    ModalDrawerSheet(
                        drawerContainerColor = LocalArenaColors.current.sidebarBackground,
                        modifier = Modifier.widthIn(max = 340.dp)
                    ) {
                        EngineConfigPanel(
                            settings = uiState.settings,
                            aeterna = uiState.aeterna,
                            nova = uiState.nova,
                            userEmail = userEmail,
                            showCloseButton = true,
                            onClose = { scope.launch { drawerState.close() } },
                            onSettingsChange = viewModel::updateSettings,
                            onAeternaChange = viewModel::updateAeterna,
                            onNovaChange = viewModel::updateNova,
                            onPreviewVoice = viewModel::previewVoice,
                            onResetDefaults = viewModel::resetConfigurationDefaults,
                            onSignOut = {
                                scope.launch { drawerState.close() }
                                onSignOut()
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            ) {
                ArenaMainPane(
                    uiState = uiState,
                    onToggleSettings = {
                        scope.launch {
                            if (drawerState.isOpen) drawerState.close() else drawerState.open()
                        }
                    },
                    onOpenLivePolls = { showLivePollsSheet = true },
                    onToggleVoice = viewModel::toggleVoiceEnabled,
                    onSaveMarkdown = onSaveMarkdown,
                    onShareTranscript = onShareTranscript,
                    onClearDebate = viewModel::clearDebate,
                    onVote = viewModel::castVote,
                    onClosePoll = viewModel::closeActivePoll,
                    onSpeakMessage = viewModel::toggleSpeakMessage,
                    onContinueDebate = viewModel::continueDebate,
                    onDismissError = viewModel::dismissError,
                    onSelectQuickTopic = { topic -> viewModel.startDebate(topic) },
                    onTopicChange = viewModel::updateInputTopic,
                    onStartOrStop = {
                        if (uiState.isRunning) viewModel.stopDebate() else viewModel.startDebate()
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

@Composable
private fun ArenaMainPane(
    uiState: DebateUiState,
    onToggleSettings: () -> Unit,
    onOpenLivePolls: () -> Unit,
    onToggleVoice: () -> Unit,
    onSaveMarkdown: () -> Unit,
    onShareTranscript: () -> Unit,
    onClearDebate: () -> Unit,
    onVote: (VoteChoice) -> Unit,
    onClosePoll: () -> Unit,
    onSpeakMessage: (com.example.model.DebateMessage) -> Unit,
    onContinueDebate: () -> Unit,
    onDismissError: () -> Unit,
    onSelectQuickTopic: (String) -> Unit,
    onTopicChange: (String) -> Unit,
    onStartOrStop: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalArenaColors.current
    var showExportMenu by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.arenaCanvas)
    ) {
        // Top Header Bar
        Surface(
            color = colors.arenaCanvas,
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        IconButton(
                            onClick = onToggleSettings,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("toggle_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Tune,
                                contentDescription = stringResource(R.string.toggle_engine_settings),
                                tint = colors.inkSecondary
                            )
                        }

                        Box(
                            modifier = Modifier
                                .height(18.dp)
                                .width(1.dp)
                                .background(colors.border)
                        )

                        Spacer(modifier = Modifier.width(10.dp))

                        Text(
                            text = stringResource(R.string.arena_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        // Live Polls Room Switcher Button
                        val pollsCount = uiState.publicDebates.size
                        Surface(
                            onClick = onOpenLivePolls,
                            shape = RoundedCornerShape(10.dp),
                            color = if (uiState.activeDebate != null) colors.agentTwoSurface else colors.cardSurface,
                            border = BorderStroke(
                                1.dp,
                                if (uiState.activeDebate != null) colors.agentTwoBorder else colors.borderSubtle
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("live_polls_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Poll,
                                    contentDescription = stringResource(R.string.live_polls_sheet_title),
                                    tint = colors.agentTwoAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (pollsCount > 0) "${stringResource(R.string.live_polls_label)} ($pollsCount)"
                                    else stringResource(R.string.live_polls_label),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.inkPrimary
                                )
                            }
                        }

                        // Voice Auto-Speak Toggle
                        val voiceOn = uiState.settings.voiceEnabled
                        IconButton(
                            onClick = onToggleVoice,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("voice_toggle_button")
                        ) {
                            Icon(
                                imageVector = if (voiceOn) {
                                    Icons.AutoMirrored.Filled.VolumeUp
                                } else {
                                    Icons.AutoMirrored.Filled.VolumeOff
                                },
                                contentDescription = stringResource(
                                    if (voiceOn) R.string.voice_on_description else R.string.voice_off_description
                                ),
                                tint = if (voiceOn) colors.indigoAccent else colors.inkMuted
                            )
                        }

                        // Export Menu (Save .md or Share)
                        Box {
                            IconButton(
                                onClick = { showExportMenu = true },
                                enabled = uiState.canExportOrClear,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("export_transcript_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Download,
                                    contentDescription = stringResource(R.string.export_label),
                                    tint = if (uiState.canExportOrClear) colors.inkSecondary else colors.inkMuted.copy(alpha = 0.4f)
                                )
                            }

                            DropdownMenu(
                                expanded = showExportMenu,
                                onDismissRequest = { showExportMenu = false },
                                containerColor = colors.cardElevated
                            ) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = stringResource(R.string.export_save_markdown),
                                            color = colors.inkPrimary
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Filled.Download,
                                            contentDescription = null,
                                            tint = colors.indigoAccent
                                        )
                                    },
                                    onClick = {
                                        showExportMenu = false
                                        onSaveMarkdown()
                                    },
                                    modifier = Modifier.testTag("export_save_md_item")
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = stringResource(R.string.export_share_transcript),
                                            color = colors.inkPrimary
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Filled.Share,
                                            contentDescription = null,
                                            tint = colors.indigoAccent
                                        )
                                    },
                                    onClick = {
                                        showExportMenu = false
                                        onShareTranscript()
                                    },
                                    modifier = Modifier.testTag("export_share_item")
                                )
                            }
                        }

                        // Clear Transcript Button
                        IconButton(
                            onClick = onClearDebate,
                            enabled = uiState.canExportOrClear,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("clear_debate_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = stringResource(R.string.clear_debate_description),
                                tint = if (uiState.canExportOrClear) colors.crimsonAccent.copy(alpha = 0.85f) else colors.inkMuted.copy(alpha = 0.4f)
                            )
                        }
                    }
                }
                HorizontalDivider(color = colors.borderSubtle, thickness = 1.dp)
            }
        }

        // Real-Time Voting Scoreboard Bar (shown whenever a live debate room is active)
        AnimatedVisibility(visible = uiState.activeDebate != null) {
            uiState.activeDebate?.let { liveDebate ->
                LiveVotingBar(
                    debate = liveDebate,
                    userVote = uiState.userVote,
                    currentUserId = uiState.currentUserId,
                    isVoting = uiState.isVoting,
                    onVote = onVote,
                    onClosePoll = onClosePoll
                )
            }
        }

        DebateAvatarStage(
            aeternaName = uiState.aeterna.name,
            novaName = uiState.nova.name,
            aeterna = uiState.aeternaAvatar,
            nova = uiState.novaAvatar
        )

        // Main Debate Feed
        DebateMessageList(
            messages = uiState.messages,
            aeterna = uiState.aeterna,
            nova = uiState.nova,
            status = uiState.status,
            rounds = uiState.settings.rounds,
            canContinue = uiState.canContinue,
            errorMessage = uiState.errorMessage,
            speakingMessageId = uiState.speakingMessageId,
            onSpeakMessage = onSpeakMessage,
            onContinueDebate = onContinueDebate,
            onDismissError = onDismissError,
            onSelectQuickTopic = onSelectQuickTopic,
            onOpenEngineSettings = onToggleSettings,
            modifier = Modifier.weight(1f)
        )

        // Bottom Topic Input Composer
        TopicComposerBar(
            topic = uiState.inputTopic,
            isRunning = uiState.isRunning,
            aeternaName = uiState.aeterna.name,
            novaName = uiState.nova.name,
            rounds = uiState.settings.rounds,
            onTopicChange = onTopicChange,
            onStartOrStop = onStartOrStop
        )
    }
}

@Composable
private fun TopicComposerBar(
    topic: String,
    isRunning: Boolean,
    aeternaName: String,
    novaName: String,
    rounds: Int,
    onTopicChange: (String) -> Unit,
    onStartOrStop: () -> Unit
) {
    val colors = LocalArenaColors.current
    val canTrigger = isRunning || topic.isNotBlank()

    Surface(
        color = colors.arenaCanvas,
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding()
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            HorizontalDivider(color = colors.borderSubtle, thickness = 1.dp)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 760.dp)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.sidebarBackground)
                        .border(1.dp, colors.border, RoundedCornerShape(14.dp))
                        .padding(start = 6.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        value = topic,
                        onValueChange = onTopicChange,
                        placeholder = {
                            Text(
                                text = stringResource(R.string.topic_input_placeholder),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.inkMuted
                            )
                        },
                        maxLines = 4,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.inkPrimary),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent,
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            cursorColor = colors.indigoAccent
                        ),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                if (!isRunning && topic.isNotBlank()) {
                                    onStartOrStop()
                                }
                            }
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("topic_input_field")
                    )

                    val actionBg = when {
                        isRunning -> colors.crimsonAction
                        canTrigger -> colors.inkPrimary
                        else -> colors.cardElevated
                    }
                    val actionTint = when {
                        isRunning -> colors.inkPrimary
                        canTrigger -> colors.sidebarBackground
                        else -> colors.inkMuted
                    }

                    Surface(
                        onClick = onStartOrStop,
                        enabled = canTrigger,
                        shape = RoundedCornerShape(10.dp),
                        color = actionBg,
                        modifier = Modifier
                            .padding(bottom = 4.dp)
                            .size(48.dp)
                            .testTag("start_stop_debate_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isRunning) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                contentDescription = stringResource(
                                    if (isRunning) R.string.stop_debate_description else R.string.start_debate_description
                                ),
                                tint = actionTint,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }

                val summaryText = if (rounds == 1) {
                    stringResource(R.string.footer_summary_singular, aeternaName, novaName)
                } else {
                    stringResource(R.string.footer_summary_plural, aeternaName, novaName, rounds)
                }

                Text(
                    text = summaryText,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
