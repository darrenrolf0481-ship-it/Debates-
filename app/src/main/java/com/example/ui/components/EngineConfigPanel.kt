package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.AgentConfig
import com.example.model.AppSettings
import com.example.model.DebateDefaults
import com.example.model.Provider
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalArenaColors
import com.example.ui.theme.SpaceGroteskFontFamily

@Composable
fun EngineConfigPanel(
    settings: AppSettings,
    aeterna: AgentConfig,
    nova: AgentConfig,
    userEmail: String?,
    showCloseButton: Boolean,
    onClose: () -> Unit,
    onSettingsChange: (AppSettings) -> Unit,
    onAeternaChange: (AgentConfig) -> Unit,
    onNovaChange: (AgentConfig) -> Unit,
    onPreviewVoice: (AgentConfig) -> Unit,
    onResetDefaults: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalArenaColors.current
    val scrollState = rememberScrollState()
    var showOpenRouterKey by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxHeight()
            .background(colors.sidebarBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Panel Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.indigoContainer)
                        .border(1.dp, colors.indigoBorder, RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Memory,
                        contentDescription = null,
                        tint = colors.indigoAccent,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    text = stringResource(R.string.engine_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.inkPrimary
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onResetDefaults,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("reset_defaults_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.RestartAlt,
                        contentDescription = stringResource(R.string.reset_defaults),
                        tint = colors.inkMuted
                    )
                }
                if (showCloseButton) {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("close_engine_drawer_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.close_engine_settings),
                            tint = colors.inkSecondary
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = colors.borderSubtle, thickness = 1.dp)

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(scrollState)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Environment Slots Section
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(R.string.section_environment_slots).uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.inkMuted
                )

                // Firebase AI Logic Active Badge
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.indigoContainer.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, colors.indigoBorder.copy(alpha = 0.6f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = colors.indigoAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = stringResource(R.string.firebase_ai_ready_title),
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.inkPrimary
                            )
                            Text(
                                text = stringResource(R.string.firebase_ai_ready_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.inkSecondary
                            )
                        }
                    }
                }

                // OpenRouter Key
                ConfigTextField(
                    label = stringResource(R.string.openrouter_api_key_label),
                    value = settings.openRouterApiKey,
                    onValueChange = { onSettingsChange(settings.copy(openRouterApiKey = it)) },
                    placeholder = stringResource(R.string.openrouter_api_key_placeholder),
                    visualTransformation = if (showOpenRouterKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(
                            onClick = { showOpenRouterKey = !showOpenRouterKey },
                            modifier = Modifier.testTag("toggle_openrouter_key_visibility")
                        ) {
                            Icon(
                                imageVector = if (showOpenRouterKey) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = stringResource(R.string.toggle_key_visibility),
                                tint = colors.inkMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    },
                    testTag = "openrouter_key_input"
                )

                // Ollama Base URL
                ConfigTextField(
                    label = stringResource(R.string.ollama_base_url_label),
                    value = settings.ollamaBaseUrl,
                    onValueChange = { onSettingsChange(settings.copy(ollamaBaseUrl = it)) },
                    placeholder = stringResource(R.string.ollama_base_url_placeholder),
                    testTag = "ollama_url_input"
                )

                // Rounds Stepper
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.rounds_label),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = colors.cardSurface,
                        border = BorderStroke(1.dp, colors.border)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            IconButton(
                                onClick = {
                                    onSettingsChange(settings.copy(rounds = (settings.rounds - 1).coerceAtLeast(1)))
                                },
                                enabled = settings.rounds > 1,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("decrease_rounds_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Remove,
                                    contentDescription = stringResource(R.string.decrease_rounds),
                                    tint = if (settings.rounds > 1) colors.inkPrimary else colors.inkMuted
                                )
                            }

                            Text(
                                text = "${settings.rounds}",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = JetBrainsMonoFontFamily
                                ),
                                color = colors.inkPrimary,
                                modifier = Modifier.testTag("rounds_value_text")
                            )

                            IconButton(
                                onClick = {
                                    onSettingsChange(settings.copy(rounds = (settings.rounds + 1).coerceAtMost(10)))
                                },
                                enabled = settings.rounds < 10,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("increase_rounds_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = stringResource(R.string.increase_rounds),
                                    tint = if (settings.rounds < 10) colors.inkPrimary else colors.inkMuted
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = colors.borderSubtle, thickness = 1.dp)

            // Agent 1 Config
            AgentConfigSection(
                slotNumber = "1.",
                agent = aeterna,
                accentColor = colors.agentOneAccent,
                surfaceTint = colors.agentOneSurface,
                borderTint = colors.agentOneBorder,
                tagPrefix = "agent_one",
                onAgentChange = onAeternaChange,
                onPreviewVoice = { onPreviewVoice(aeterna) }
            )

            HorizontalDivider(color = colors.borderSubtle, thickness = 1.dp)

            // Agent 2 Config
            AgentConfigSection(
                slotNumber = "2.",
                agent = nova,
                accentColor = colors.agentTwoAccent,
                surfaceTint = colors.agentTwoSurface,
                borderTint = colors.agentTwoBorder,
                tagPrefix = "agent_two",
                onAgentChange = onNovaChange,
                onPreviewVoice = { onPreviewVoice(nova) }
            )

            HorizontalDivider(color = colors.borderSubtle, thickness = 1.dp)

            // Account & Sign Out
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.account_section).uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.inkMuted
                )
                if (!userEmail.isNullOrBlank()) {
                    Text(
                        text = userEmail,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedButton(
                    onClick = onSignOut,
                    border = BorderStroke(1.dp, colors.border),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = colors.inkSecondary
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("sign_out_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Logout,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.sign_out_label),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AgentConfigSection(
    slotNumber: String,
    agent: AgentConfig,
    accentColor: Color,
    surfaceTint: Color,
    borderTint: Color,
    tagPrefix: String,
    onAgentChange: (AgentConfig) -> Unit,
    onPreviewVoice: () -> Unit
) {
    val colors = LocalArenaColors.current
    var providerExpanded by remember { mutableStateOf(false) }
    var voiceExpanded by remember { mutableStateOf(false) }
    val selectedVoice = remember(agent.voiceId) { DebateDefaults.findVoice(agent.voiceId) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Slot Number + Editable Agent Name
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(surfaceTint)
                    .border(1.dp, borderTint, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = slotNumber.removeSuffix("."),
                    style = MaterialTheme.typography.labelSmall,
                    color = accentColor
                )
            }
            OutlinedTextField(
                value = agent.name,
                onValueChange = { onAgentChange(agent.copy(name = it)) },
                singleLine = true,
                textStyle = TextStyle(
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    letterSpacing = 1.sp,
                    color = accentColor
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accentColor,
                    unfocusedBorderColor = borderTint.copy(alpha = 0.6f),
                    focusedContainerColor = surfaceTint.copy(alpha = 0.5f),
                    unfocusedContainerColor = surfaceTint.copy(alpha = 0.3f),
                    cursorColor = accentColor
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("${tagPrefix}_name_input")
            )
        }

        // Provider Selector Dropdown
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = stringResource(R.string.agent_provider_label),
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkSecondary
            )
            Box {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = colors.cardSurface,
                    border = BorderStroke(1.dp, colors.border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { providerExpanded = true }
                        .testTag("${tagPrefix}_provider_dropdown")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = agent.provider.label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.inkPrimary
                        )
                        Icon(
                            imageVector = Icons.Filled.KeyboardArrowDown,
                            contentDescription = null,
                            tint = colors.inkMuted
                        )
                    }
                }

                DropdownMenu(
                    expanded = providerExpanded,
                    onDismissRequest = { providerExpanded = false },
                    containerColor = colors.cardElevated
                ) {
                    Provider.entries.forEach { provider ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = provider.label,
                                    color = if (provider == agent.provider) accentColor else colors.inkPrimary,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            },
                            onClick = {
                                providerExpanded = false
                                val nextModel = if (provider != agent.provider) {
                                    provider.defaultModel
                                } else {
                                    agent.model
                                }
                                onAgentChange(agent.copy(provider = provider, model = nextModel))
                            },
                            modifier = Modifier.testTag("${tagPrefix}_provider_${provider.id}")
                        )
                    }
                }
            }
        }

        // Model Selection (Quick Chips for Gemini + Editable Field)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = stringResource(R.string.agent_model_label),
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkSecondary
            )
            if (agent.provider == Provider.GOOGLE) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DebateDefaults.GEMINI_MODELS.forEach { modelId ->
                        val isSelected = agent.model.equals(modelId, ignoreCase = true)
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (isSelected) surfaceTint else colors.cardSurface,
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) accentColor else colors.border
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onAgentChange(agent.copy(model = modelId)) }
                                .testTag("${tagPrefix}_model_chip_$modelId")
                        ) {
                            Text(
                                text = modelId,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSelected) accentColor else colors.inkSecondary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            } else {
                ConfigTextField(
                    label = null,
                    value = agent.model,
                    onValueChange = { onAgentChange(agent.copy(model = it)) },
                    placeholder = stringResource(R.string.agent_model_placeholder),
                    monospace = true,
                    focusBorderColor = accentColor,
                    testTag = "${tagPrefix}_model_input"
                )
            }
        }

        // Voice Dropdown + Preview Button
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = stringResource(R.string.agent_voice_label),
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkSecondary
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = colors.cardSurface,
                        border = BorderStroke(1.dp, colors.border),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { voiceExpanded = true }
                            .testTag("${tagPrefix}_voice_dropdown")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = selectedVoice.label,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.inkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Filled.KeyboardArrowDown,
                                contentDescription = null,
                                tint = colors.inkMuted
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = voiceExpanded,
                        onDismissRequest = { voiceExpanded = false },
                        containerColor = colors.cardElevated
                    ) {
                        DebateDefaults.VOICE_OPTIONS.forEach { voice ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = voice.label,
                                        color = if (voice.id == agent.voiceId) accentColor else colors.inkPrimary,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                },
                                onClick = {
                                    voiceExpanded = false
                                    onAgentChange(agent.copy(voiceId = voice.id))
                                }
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = surfaceTint,
                    border = BorderStroke(1.dp, borderTint)
                ) {
                    IconButton(
                        onClick = onPreviewVoice,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("${tagPrefix}_preview_voice_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = stringResource(R.string.agent_preview_voice),
                            tint = accentColor,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        // System Prompt Editor
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = stringResource(R.string.agent_system_prompt_label),
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkSecondary
            )
            OutlinedTextField(
                value = agent.systemPrompt,
                onValueChange = { onAgentChange(agent.copy(systemPrompt = it)) },
                minLines = 4,
                maxLines = 7,
                textStyle = TextStyle(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = colors.inkPrimary
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accentColor,
                    unfocusedBorderColor = colors.border,
                    focusedContainerColor = colors.cardSurface,
                    unfocusedContainerColor = colors.cardSurface,
                    cursorColor = accentColor
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("${tagPrefix}_system_prompt_input")
            )
        }
    }
}

@Composable
private fun ConfigTextField(
    label: String?,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    testTag: String,
    monospace: Boolean = false,
    focusBorderColor: Color? = null,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailingIcon: @Composable (() -> Unit)? = null
) {
    val colors = LocalArenaColors.current
    val resolvedFocus = focusBorderColor ?: colors.indigoAccent
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (label != null) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkSecondary
            )
        }
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            placeholder = {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkMuted
                )
            },
            textStyle = if (monospace) {
                TextStyle(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 13.sp,
                    color = colors.inkPrimary
                )
            } else {
                MaterialTheme.typography.bodyMedium.copy(color = colors.inkPrimary)
            },
            visualTransformation = visualTransformation,
            trailingIcon = trailingIcon,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = resolvedFocus,
                unfocusedBorderColor = colors.border,
                focusedContainerColor = colors.cardSurface,
                unfocusedContainerColor = colors.cardSurface,
                cursorColor = resolvedFocus
            ),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag)
        )
    }
}
