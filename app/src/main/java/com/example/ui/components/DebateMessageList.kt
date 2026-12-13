package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.avatar.AvatarCues
import com.example.model.AgentConfig
import com.example.model.DebateDefaults
import com.example.model.DebateMessage
import com.example.model.DebateStatus
import com.example.model.MessageRole
import com.example.ui.theme.LocalArenaColors

@Composable
fun DebateMessageList(
    messages: List<DebateMessage>,
    aeterna: AgentConfig,
    nova: AgentConfig,
    status: DebateStatus,
    rounds: Int,
    canContinue: Boolean,
    errorMessage: String?,
    speakingMessageId: String?,
    onSpeakMessage: (DebateMessage) -> Unit,
    onContinueDebate: () -> Unit,
    onDismissError: () -> Unit,
    onSelectQuickTopic: (String) -> Unit,
    onOpenEngineSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalArenaColors.current
    val listState = rememberLazyListState()

    val lastContentLength = messages.lastOrNull()?.content?.length ?: 0
    LaunchedEffect(messages.size, status, lastContentLength, errorMessage) {
        val totalItems = listState.layoutInfo.totalItemsCount
        if (totalItems > 0) {
            listState.animateScrollToItem(totalItems - 1)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        colors.arenaCanvas,
                        colors.sidebarBackground.copy(alpha = 0.92f)
                    )
                )
            )
    ) {
        if (messages.isEmpty() && status == DebateStatus.IDLE && errorMessage == null) {
            EmptyArenaState(
                aeterna = aeterna,
                nova = nova,
                onSelectQuickTopic = onSelectQuickTopic,
                onOpenEngineSettings = onOpenEngineSettings,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp, vertical = 24.dp)
            )
        } else {
            val isWaitingForFirstToken = status != DebateStatus.IDLE &&
                messages.lastOrNull()?.isStreaming != true

            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("debate_message_list")
            ) {
                items(
                    items = messages,
                    key = { it.id }
                ) { message ->
                    DebateMessageCard(
                        message = message,
                        isSpeaking = speakingMessageId == message.id,
                        onSpeakToggle = { onSpeakMessage(message) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 760.dp)
                    )
                }

                if (isWaitingForFirstToken) {
                    item(key = "computing_indicator") {
                        val activeAgentName = if (status == DebateStatus.RUNNING_AGENT_ONE) {
                            aeterna.name
                        } else {
                            nova.name
                        }
                        val accentColor = if (status == DebateStatus.RUNNING_AGENT_ONE) {
                            colors.agentOneAccent
                        } else {
                            colors.agentTwoAccent
                        }
                        ComputingIndicatorCard(
                            agentName = activeAgentName,
                            accentColor = accentColor,
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 760.dp)
                        )
                    }
                }

                if (errorMessage != null) {
                    item(key = "system_error_banner") {
                        SystemErrorBanner(
                            errorMessage = errorMessage,
                            onDismiss = onDismissError,
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 760.dp)
                        )
                    }
                }

                if (canContinue) {
                    item(key = "continue_debate_action") {
                        ContinueDebateButton(
                            rounds = rounds,
                            onClick = onContinueDebate
                        )
                    }
                }

                item(key = "bottom_spacer") {
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }
    }
}

@Composable
private fun EmptyArenaState(
    aeterna: AgentConfig,
    nova: AgentConfig,
    onSelectQuickTopic: (String) -> Unit,
    onOpenEngineSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalArenaColors.current

    LazyColumn(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp),
        contentPadding = PaddingValues(vertical = 16.dp)
    ) {
        item {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.widthIn(max = 520.dp)
            ) {
                // Stylized Matchup Card
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = colors.cardSurface,
                    border = BorderStroke(1.dp, colors.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        AgentMatchupBadge(
                            name = aeterna.name,
                            subtitle = aeterna.model,
                            accent = colors.agentOneAccent,
                            surface = colors.agentOneSurface,
                            border = colors.agentOneBorder,
                            modifier = Modifier.weight(1f)
                        )

                        Box(
                            modifier = Modifier
                                .padding(horizontal = 10.dp)
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(colors.cardElevated)
                                .border(1.dp, colors.border, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(R.string.vs_badge),
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.inkSecondary
                            )
                        }

                        AgentMatchupBadge(
                            name = nova.name,
                            subtitle = nova.model,
                            accent = colors.agentTwoAccent,
                            surface = colors.agentTwoSurface,
                            border = colors.agentTwoBorder,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Icon(
                    imageVector = Icons.Filled.Forum,
                    contentDescription = null,
                    tint = colors.indigoAccent.copy(alpha = 0.7f),
                    modifier = Modifier.size(32.dp)
                )

                Text(
                    text = stringResource(R.string.empty_arena_headline),
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.inkPrimary,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = stringResource(R.string.empty_arena_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.inkSecondary,
                    textAlign = TextAlign.Center
                )

                OutlinedButton(
                    onClick = onOpenEngineSettings,
                    border = BorderStroke(1.dp, colors.border),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = colors.inkPrimary
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("empty_state_configure_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Tune,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.empty_arena_open_engine),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }

        item {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
            ) {
                Text(
                    text = stringResource(R.string.quick_topics_label).uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.inkMuted,
                    modifier = Modifier.padding(start = 4.dp)
                )

                DebateDefaults.QUICK_TOPICS.forEachIndexed { index, topic ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = colors.cardSurface,
                        border = BorderStroke(1.dp, colors.borderSubtle),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectQuickTopic(topic) }
                            .testTag("quick_topic_$index")
                    ) {
                        Text(
                            text = topic,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.inkPrimary,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AgentMatchupBadge(
    name: String,
    subtitle: String,
    accent: Color,
    surface: Color,
    border: Color,
    modifier: Modifier = Modifier
) {
    val colors = LocalArenaColors.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(surface)
            .border(1.dp, border, RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 10.dp)
    ) {
        Text(
            text = name.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            color = accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = colors.inkSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun DebateMessageCard(
    message: DebateMessage,
    isSpeaking: Boolean,
    onSpeakToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalArenaColors.current

    val accentColor = when (message.role) {
        MessageRole.AGENT_ONE -> colors.agentOneAccent
        MessageRole.AGENT_TWO -> colors.agentTwoAccent
        MessageRole.MODERATOR -> colors.moderatorAccent
    }
    val cardBg = when (message.role) {
        MessageRole.AGENT_ONE -> colors.agentOneSurface
        MessageRole.AGENT_TWO -> colors.agentTwoSurface
        MessageRole.MODERATOR -> colors.moderatorSurface
    }
    val cardBorder = when (message.role) {
        MessageRole.AGENT_ONE -> colors.agentOneBorder
        MessageRole.AGENT_TWO -> colors.agentTwoBorder
        MessageRole.MODERATOR -> colors.moderatorBorder
    }
    val bodyColor = when (message.role) {
        MessageRole.AGENT_ONE -> colors.agentOneText
        MessageRole.AGENT_TWO -> colors.agentTwoText
        MessageRole.MODERATOR -> colors.inkPrimary
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(accentColor)
                )
                Text(
                    text = message.agentName.uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = accentColor
                )
                if (message.isStreaming) {
                    StreamingDotPulse(color = accentColor)
                }
            }

            if (message.role != MessageRole.MODERATOR && message.content.isNotBlank() && !message.isStreaming) {
                IconButton(
                    onClick = onSpeakToggle,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("speak_message_${message.id}")
                ) {
                    Icon(
                        imageVector = if (isSpeaking) Icons.Filled.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = stringResource(
                            if (isSpeaking) R.string.stop_speaking_description else R.string.speak_message_description
                        ),
                        tint = if (isSpeaking) colors.indigoAccent else colors.inkMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = cardBg,
            border = BorderStroke(1.dp, if (isSpeaking) colors.indigoAccent else cardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            SelectionContainer {
                Text(
                    text = AvatarCues.visibleSpeech(message.content),
                    style = MaterialTheme.typography.bodyLarge,
                    color = bodyColor,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)
                )
            }
        }
    }
}

@Composable
private fun StreamingDotPulse(color: Color) {
    val transition = rememberInfiniteTransition(label = "streaming_pulse")
    val alpha by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )
    Box(
        modifier = Modifier
            .size(6.dp)
            .alpha(alpha)
            .clip(CircleShape)
            .background(color)
    )
}

@Composable
private fun ComputingIndicatorCard(
    agentName: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val colors = LocalArenaColors.current
    val transition = rememberInfiniteTransition(label = "computing_dots")
    val dot1 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(550), RepeatMode.Reverse),
        label = "dot1"
    )
    val dot2 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(550, delayMillis = 150), RepeatMode.Reverse),
        label = "dot2"
    )
    val dot3 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(550, delayMillis = 300), RepeatMode.Reverse),
        label = "dot3"
    )

    Column(
        modifier = modifier.testTag("computing_indicator"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = stringResource(R.string.computing_suffix, agentName.uppercase()),
            style = MaterialTheme.typography.labelMedium,
            color = accentColor,
            modifier = Modifier.padding(start = 4.dp)
        )
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = colors.cardSurface.copy(alpha = 0.7f),
            border = BorderStroke(1.dp, colors.borderSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(dot1, dot2, dot3).forEach { dotAlpha ->
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .alpha(dotAlpha)
                            .clip(CircleShape)
                            .background(accentColor)
                    )
                }
            }
        }
    }
}

@Composable
private fun SystemErrorBanner(
    errorMessage: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalArenaColors.current
    AnimatedVisibility(visible = true, enter = fadeIn(), exit = fadeOut()) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = colors.crimsonSurface,
            border = BorderStroke(1.dp, colors.crimsonBorder),
            modifier = modifier.testTag("system_error_banner")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.ErrorOutline,
                    contentDescription = null,
                    tint = colors.crimsonAccent,
                    modifier = Modifier.size(20.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.system_error_prefix),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = colors.crimsonAccent
                    )
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.crimsonAccent.copy(alpha = 0.9f)
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("dismiss_error_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.dismiss_error),
                        tint = colors.crimsonAccent,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ContinueDebateButton(
    rounds: Int,
    onClick: () -> Unit
) {
    val colors = LocalArenaColors.current
    val label = if (rounds == 1) {
        stringResource(R.string.continue_debate_singular)
    } else {
        stringResource(R.string.continue_debate_plural, rounds)
    }

    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, colors.border),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = colors.cardElevated,
            contentColor = colors.inkPrimary
        ),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("continue_debate_button")
    ) {
        Icon(
            imageVector = Icons.Filled.SkipNext,
            contentDescription = null,
            tint = colors.indigoAccent,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge
        )
    }
}
