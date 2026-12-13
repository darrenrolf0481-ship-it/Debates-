package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.HowToVote
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Poll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.LiveDebate
import com.example.data.VoteChoice
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalArenaColors
import kotlin.math.roundToInt

@Composable
fun LiveVotingBar(
    debate: LiveDebate,
    userVote: VoteChoice?,
    currentUserId: String,
    isVoting: Boolean,
    onVote: (VoteChoice) -> Unit,
    onClosePoll: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalArenaColors.current
    val total = debate.totalVotes
    val targetOneFraction = if (total == 0L) 0.5f else debate.agentOneVotes.toFloat() / total.toFloat()
    val animatedOneFraction by animateFloatAsState(
        targetValue = targetOneFraction.coerceIn(0.05f, 0.95f),
        animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing),
        label = "tally_bar_fraction"
    )
    val onePercent = if (total == 0L) 0 else ((debate.agentOneVotes * 100.0) / total).roundToInt()
    val twoPercent = if (total == 0L) 0 else (100 - onePercent)

    val voteCountLabel = if (total == 1L) {
        stringResource(R.string.vote_count_singular)
    } else {
        stringResource(R.string.vote_count_plural, total.toInt())
    }

    val isOwner = debate.ownerId == currentUserId

    Surface(
        color = colors.sidebarBackground,
        modifier = modifier
            .fillMaxWidth()
            .testTag("live_voting_bar")
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 760.dp)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Header row: LIVE POLL badge + total votes + optional Close Poll
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (debate.votingOpen) {
                            LivePulseBadge(
                                label = stringResource(R.string.live_poll_badge),
                                color = colors.agentTwoAccent
                            )
                        } else {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = null,
                                    tint = colors.inkMuted,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = stringResource(R.string.poll_closed_badge),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.inkMuted
                                )
                            }
                        }

                        Text(
                            text = "•",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkMuted
                        )

                        Text(
                            text = voteCountLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.inkSecondary,
                            modifier = Modifier.testTag("total_votes_text")
                        )
                    }

                    if (isOwner && debate.votingOpen) {
                        TextButton(
                            onClick = onClosePoll,
                            enabled = !isVoting,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("close_poll_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = null,
                                tint = colors.inkMuted,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.close_poll_action),
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.inkSecondary
                            )
                        }
                    }
                }

                // Live Score Numbers Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = debate.agentOneName.uppercase(),
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.agentOneAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${debate.agentOneVotes} ($onePercent%)",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = colors.inkPrimary,
                            modifier = Modifier.testTag("agent_one_tally_text")
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "($twoPercent%) ${debate.agentTwoVotes}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = colors.inkPrimary,
                            modifier = Modifier.testTag("agent_two_tally_text")
                        )
                        Text(
                            text = debate.agentTwoName.uppercase(),
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.agentTwoAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Split Live Score Progress Bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(50))
                        .background(colors.cardElevated)
                ) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .weight(if (total == 0L) 0.5f else animatedOneFraction)
                                .fillMaxHeight()
                                .background(
                                    if (total == 0L) colors.agentOneAccent.copy(alpha = 0.35f)
                                    else colors.agentOneAccent
                                )
                        )
                        Box(
                            modifier = Modifier
                                .width(2.dp)
                                .fillMaxHeight()
                                .background(colors.sidebarBackground)
                        )
                        Box(
                            modifier = Modifier
                                .weight(if (total == 0L) 0.5f else (1f - animatedOneFraction))
                                .fillMaxHeight()
                                .background(
                                    if (total == 0L) colors.agentTwoAccent.copy(alpha = 0.35f)
                                    else colors.agentTwoAccent
                                )
                        )
                    }
                }

                // Interactive Vote Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    VoteActionButton(
                        agentName = debate.agentOneName,
                        selected = userVote == VoteChoice.AGENT_ONE,
                        enabled = debate.votingOpen && !isVoting,
                        loading = isVoting && userVote == VoteChoice.AGENT_ONE,
                        accentColor = colors.agentOneAccent,
                        surfaceColor = colors.agentOneSurface,
                        borderColor = colors.agentOneBorder,
                        onClick = { onVote(VoteChoice.AGENT_ONE) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("vote_agent_one_button")
                    )

                    VoteActionButton(
                        agentName = debate.agentTwoName,
                        selected = userVote == VoteChoice.AGENT_TWO,
                        enabled = debate.votingOpen && !isVoting,
                        loading = isVoting && userVote == VoteChoice.AGENT_TWO,
                        accentColor = colors.agentTwoAccent,
                        surfaceColor = colors.agentTwoSurface,
                        borderColor = colors.agentTwoBorder,
                        onClick = { onVote(VoteChoice.AGENT_TWO) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("vote_agent_two_button")
                    )
                }

                Text(
                    text = stringResource(
                        if (debate.votingOpen) R.string.vote_hint_open else R.string.vote_hint_closed
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkMuted
                )
            }
            HorizontalDivider(color = colors.borderSubtle, thickness = 1.dp)
        }
    }
}

@Composable
private fun VoteActionButton(
    agentName: String,
    selected: Boolean,
    enabled: Boolean,
    loading: Boolean,
    accentColor: Color,
    surfaceColor: Color,
    borderColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalArenaColors.current
    val bgColor = if (selected) accentColor else surfaceColor
    val contentColor = if (selected) colors.sidebarBackground else accentColor
    val strokeColor = if (selected) accentColor else borderColor

    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(10.dp),
        color = if (enabled || selected) bgColor else bgColor.copy(alpha = 0.5f),
        border = BorderStroke(1.dp, strokeColor),
        modifier = modifier
            .height(48.dp)
            .minimumInteractiveComponentSize()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (loading) {
                CircularProgressIndicator(
                    color = contentColor,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(16.dp)
                )
            } else {
                Icon(
                    imageVector = if (selected) Icons.Filled.CheckCircle else Icons.Filled.HowToVote,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(17.dp)
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = stringResource(
                    if (selected) R.string.voted_for_agent else R.string.vote_for_agent,
                    agentName
                ),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun LivePulseBadge(label: String, color: Color) {
    val transition = rememberInfiniteTransition(label = "live_poll_pulse")
    val alpha by transition.animateFloat(
        initialValue = 0.3f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(750), RepeatMode.Reverse),
        label = "live_dot_alpha"
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .alpha(alpha)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = color
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveDebatesSheet(
    debates: List<LiveDebate>,
    activeDebateId: String?,
    onSelectDebate: (String) -> Unit,
    onStartNewDebate: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalArenaColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.cardSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Poll,
                        contentDescription = null,
                        tint = colors.indigoAccent,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = stringResource(R.string.live_polls_sheet_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.inkPrimary
                    )
                }

                OutlinedButton(
                    onClick = {
                        onStartNewDebate()
                        onDismiss()
                    },
                    border = BorderStroke(1.dp, colors.indigoBorder),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = colors.indigoContainer.copy(alpha = 0.4f),
                        contentColor = colors.indigoAccent
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("sheet_new_debate_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.new_debate_label),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            HorizontalDivider(color = colors.borderSubtle, thickness = 1.dp)

            if (debates.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.live_polls_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.inkSecondary
                    )
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("live_debates_list")
                ) {
                    items(debates, key = { it.id }) { debate ->
                        val isSelected = debate.id == activeDebateId
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) colors.cardElevated else colors.sidebarBackground,
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) colors.indigoAccent else colors.borderSubtle
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    onSelectDebate(debate.id)
                                    onDismiss()
                                }
                                .testTag("live_debate_item_${debate.id}")
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = debate.topic,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = colors.inkPrimary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (debate.votingOpen) "LIVE" else "CLOSED",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (debate.votingOpen) colors.agentTwoAccent else colors.inkMuted
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    ScorePill(
                                        name = debate.agentOneName,
                                        votes = debate.agentOneVotes,
                                        accent = colors.agentOneAccent,
                                        surface = colors.agentOneSurface,
                                        border = colors.agentOneBorder
                                    )
                                    ScorePill(
                                        name = debate.agentTwoName,
                                        votes = debate.agentTwoVotes,
                                        accent = colors.agentTwoAccent,
                                        surface = colors.agentTwoSurface,
                                        border = colors.agentTwoBorder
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

@Composable
private fun ScorePill(
    name: String,
    votes: Long,
    accent: Color,
    surface: Color,
    border: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(surface)
            .border(1.dp, border, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(
            text = name.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = votes.toString(),
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold
            ),
            color = accent
        )
    }
}
