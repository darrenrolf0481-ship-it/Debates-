package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.avatar.AvatarEmotion
import com.example.avatar.AvatarGaze
import com.example.avatar.AvatarGesture
import com.example.avatar.AvatarPhase
import com.example.avatar.AvatarPose
import com.example.avatar.AvatarStageState
import com.example.ui.theme.LocalArenaColors
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

private val AeternaSkin = Color(0xFFD7E6FA)
private val NovaSkin = Color(0xFFD7F6EA)
private val AeternaHair = Color(0xFF163056)
private val NovaHair = Color(0xFF0E3B32)
private val MouthInk = Color(0xFF1B1422)

@Composable
fun DebateAvatarStage(
    aeternaName: String,
    novaName: String,
    aeterna: AvatarStageState,
    nova: AvatarStageState,
    modifier: Modifier = Modifier
) {
    val colors = LocalArenaColors.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = colors.cardSurface,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("debate_avatar_stage")
    ) {
        val stageLabel = stringResource(R.string.avatar_stage_label)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(176.dp)
                .semantics { contentDescription = stageLabel }
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            colors.agentOneSurface,
                            colors.cardSurface,
                            colors.agentTwoSurface
                        )
                    )
                )
                .border(1.dp, colors.borderSubtle, RoundedCornerShape(16.dp))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DebaterPortrait(
                    name = aeternaName,
                    stage = aeterna,
                    accent = colors.agentOneAccent,
                    skin = AeternaSkin,
                    hair = AeternaHair,
                    angular = true,
                    facesRight = true,
                    testTag = "avatar_agent_one",
                    modifier = Modifier.weight(1f)
                )
                StageDivider(
                    aeternaPhase = aeterna.phase,
                    novaPhase = nova.phase,
                    oneAccent = colors.agentOneAccent,
                    twoAccent = colors.agentTwoAccent
                )
                DebaterPortrait(
                    name = novaName,
                    stage = nova,
                    accent = colors.agentTwoAccent,
                    skin = NovaSkin,
                    hair = NovaHair,
                    angular = false,
                    facesRight = false,
                    testTag = "avatar_agent_two",
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun StageDivider(
    aeternaPhase: AvatarPhase,
    novaPhase: AvatarPhase,
    oneAccent: Color,
    twoAccent: Color
) {
    val colors = LocalArenaColors.current
    val active = when {
        aeternaPhase == AvatarPhase.SPEAKING || aeternaPhase == AvatarPhase.THINKING -> oneAccent
        novaPhase == AvatarPhase.SPEAKING || novaPhase == AvatarPhase.THINKING -> twoAccent
        else -> colors.inkMuted
    }
    Box(
        modifier = Modifier
            .padding(horizontal = 4.dp)
            .size(28.dp)
            .clip(CircleShape)
            .background(colors.cardElevated)
            .border(1.dp, active.copy(alpha = 0.7f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = stringResource(R.string.vs_badge),
            style = MaterialTheme.typography.labelSmall,
            color = active
        )
    }
}

@Composable
private fun DebaterPortrait(
    name: String,
    stage: AvatarStageState,
    accent: Color,
    skin: Color,
    hair: Color,
    angular: Boolean,
    facesRight: Boolean,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val colors = LocalArenaColors.current
    val shown = shownPerformance(stage)
    val talking = stage.phase == AvatarPhase.SPEAKING || stage.voicing
    var burstProgress by remember { mutableFloatStateOf(1f) }
    LaunchedEffect(stage.burstSerial) {
        if (stage.burstSerial == 0) {
            burstProgress = 1f
        } else {
            burstProgress = 0f
            animate(0f, 1f, animationSpec = tween(durationMillis = 680)) { value, _ ->
                burstProgress = value
            }
        }
    }

    val motion = rememberInfiniteTransition(label = "avatar_$testTag")
    val breath by motion.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breath"
    )
    val chatter by motion.animateFloat(
        initialValue = 0.22f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 150),
            repeatMode = RepeatMode.Reverse
        ),
        label = "chatter"
    )
    val blinkClock by motion.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3900, easing = LinearEasing)
        ),
        label = "blink"
    )
    val blink = if (blinkClock > 0.93f) {
        sin(((blinkClock - 0.93f) / 0.07f) * PI).toFloat()
    } else {
        0f
    }
    val mouthOpen = when {
        talking && shown.gesture == AvatarGesture.LAUGH -> 0.62f + 0.38f * chatter
        talking -> 0.18f + 0.82f * chatter
        shown.gesture == AvatarGesture.LAUGH || shown.emotion == AvatarEmotion.AMUSED -> 0.22f
        shown.emotion == AvatarEmotion.SURPRISED -> 0.7f
        else -> 0.05f
    }
    val description = stringResource(R.string.avatar_debaters_description, name, shown.caption)
    val statusColor = when (stage.phase) {
        AvatarPhase.SPEAKING -> accent
        AvatarPhase.THINKING -> accent.copy(alpha = 0.8f)
        AvatarPhase.LISTENING -> colors.inkSecondary
        AvatarPhase.IDLE -> colors.inkMuted
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.semantics { contentDescription = description }.testTag(testTag)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(112.dp)
        ) {
            drawDebater(
                accent = accent,
                skin = skin,
                hair = hair,
                angular = angular,
                facesRight = facesRight,
                emotion = shown.emotion,
                gesture = shown.gesture,
                gaze = shown.gaze,
                energy = shown.energy,
                phase = stage.phase,
                burst = shown.burst,
                burstProgress = burstProgress,
                mouthOpen = mouthOpen,
                blink = blink,
                breath = breath
            )
        }
        Text(
            text = name.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            color = accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
        Text(
            text = shown.caption,
            style = MaterialTheme.typography.labelSmall,
            color = statusColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

private data class ShownPerformance(
    val emotion: AvatarEmotion,
    val gesture: AvatarGesture,
    val gaze: AvatarGaze,
    val energy: Float,
    val burst: AvatarGesture,
    val caption: String
)

private fun shownPerformance(stage: AvatarStageState): ShownPerformance {
    val base: AvatarPose = if (stage.phase == AvatarPhase.LISTENING) stage.listenPose else stage.pose
    val thinking = stage.phase == AvatarPhase.THINKING && !stage.directedThisTurn
    val burstEmotion = stage.burstEmotion
    val emotion = when {
        thinking -> AvatarEmotion.THINKING
        stage.phase != AvatarPhase.LISTENING && burstEmotion != null -> burstEmotion
        else -> base.emotion
    }
    val gesture = when {
        thinking -> AvatarGesture.NONE
        stage.phase != AvatarPhase.LISTENING && stage.burst != AvatarGesture.NONE -> stage.burst
        else -> base.gesture
    }
    val gaze = if (thinking) AvatarGaze.DOWN else base.gaze
    val gestureLabel = when {
        stage.reactionLabel.isNotBlank() && stage.phase != AvatarPhase.LISTENING -> stage.reactionLabel
        gesture != AvatarGesture.NONE -> gesture.label()
        else -> ""
    }
    val caption = if (gestureLabel.isEmpty()) {
        "${stage.phase.label()} · ${emotion.label()}"
    } else {
        "${stage.phase.label()} · ${emotion.label()} · $gestureLabel"
    }
    return ShownPerformance(
        emotion = emotion,
        gesture = gesture,
        gaze = gaze,
        energy = base.energy.coerceIn(0f, 1f),
        burst = if (thinking || stage.phase == AvatarPhase.LISTENING) AvatarGesture.NONE else stage.burst,
        caption = caption
    )
}

private fun DrawScope.drawDebater(
    accent: Color,
    skin: Color,
    hair: Color,
    angular: Boolean,
    facesRight: Boolean,
    emotion: AvatarEmotion,
    gesture: AvatarGesture,
    gaze: AvatarGaze,
    energy: Float,
    phase: AvatarPhase,
    burst: AvatarGesture,
    burstProgress: Float,
    mouthOpen: Float,
    blink: Float,
    breath: Float
) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val headR = min(w, h) * 0.23f
    val cy = h * 0.38f
    val out = if (facesRight) 1f else -1f
    val playing = burst == gesture && burst != AvatarGesture.NONE && burstProgress < 0.98f
    val amount = if (playing) burstProgress.coerceIn(0f, 1f) else 1f
    val nod = when {
        gesture == AvatarGesture.NOD && playing -> sin(burstProgress * PI).toFloat() * headR * 0.34f
        gesture == AvatarGesture.NOD -> sin(breath * PI).toFloat() * headR * 0.08f
        gesture == AvatarGesture.LAUGH -> -headR * 0.08f
        else -> 0f
    }
    val shake = if (gesture == AvatarGesture.SHAKE && playing) {
        sin(burstProgress * PI * 4.0).toFloat() * 11f * energy.coerceAtLeast(0.4f)
    } else {
        0f
    }
    val lean = if (gesture == AvatarGesture.LEAN) out * headR * 0.28f * amount * energy.coerceAtLeast(0.35f) else 0f
    val shrug = if (gesture == AvatarGesture.SHRUG) -headR * 0.12f * amount else 0f
    val breathLift = (breath - 0.5f) * headR * 0.06f
    val active = phase == AvatarPhase.SPEAKING || phase == AvatarPhase.THINKING

    drawOval(
        color = Color.Black.copy(alpha = 0.28f),
        topLeft = Offset(cx - headR * 1.15f, h * 0.86f),
        size = Size(headR * 2.3f, headR * 0.36f)
    )
    if (active) {
        drawCircle(
            color = accent.copy(alpha = 0.16f + 0.1f * energy),
            radius = headR * 1.7f,
            center = Offset(cx + lean, cy + nod)
        )
    }

    translate(left = lean, top = breathLift + shrug) {
        drawBody(
            cx = cx,
            cy = cy,
            headR = headR,
            accent = accent,
            angular = angular,
            out = out,
            gesture = gesture,
            amount = amount
        )
        rotate(degrees = shake + if (gesture == AvatarGesture.LAUGH) -8f else 0f, pivot = Offset(cx, cy + nod)) {
            translate(top = nod) {
                drawHead(
                    cx = cx,
                    cy = cy,
                    headR = headR,
                    skin = skin,
                    hair = hair,
                    accent = accent,
                    angular = angular,
                    emotion = emotion,
                    gaze = gaze,
                    out = out,
                    blink = blink,
                    mouthOpen = mouthOpen,
                    energy = energy
                )
            }
        }
    }
}

private fun DrawScope.drawBody(
    cx: Float,
    cy: Float,
    headR: Float,
    accent: Color,
    angular: Boolean,
    out: Float,
    gesture: AvatarGesture,
    amount: Float
) {
    val bodyTop = cy + headR * 0.78f
    val bodyW = headR * 2.35f
    val bodyH = headR * 1.35f
    val shoulderY = bodyTop + headR * 0.18f
    drawRoundRect(
        color = accent.copy(alpha = 0.92f),
        topLeft = Offset(cx - bodyW / 2f, bodyTop),
        size = Size(bodyW, bodyH),
        cornerRadius = CornerRadius(if (angular) headR * 0.18f else headR * 0.7f, if (angular) headR * 0.12f else headR * 0.55f)
    )
    drawRoundRect(
        color = Color.White.copy(alpha = 0.14f),
        topLeft = Offset(cx - headR * 0.16f, bodyTop + headR * 0.22f),
        size = Size(headR * 0.32f, headR * 0.42f),
        cornerRadius = CornerRadius(if (angular) 2f else headR * 0.16f)
    )

    val leftShoulder = Offset(cx - bodyW * 0.38f, shoulderY)
    val rightShoulder = Offset(cx + bodyW * 0.38f, shoulderY)
    val pointShoulder = if (out > 0f) rightShoulder else leftShoulder
    val otherShoulder = if (out > 0f) leftShoulder else rightShoulder
    val armsDown = gesture == AvatarGesture.NONE ||
        gesture == AvatarGesture.NOD ||
        gesture == AvatarGesture.SHAKE ||
        gesture == AvatarGesture.LEAN

    if (armsDown) {
        drawLimb(leftShoulder, Offset(leftShoulder.x - headR * 0.15f, leftShoulder.y + headR * 0.85f), accent)
        drawLimb(rightShoulder, Offset(rightShoulder.x + headR * 0.15f, rightShoulder.y + headR * 0.85f), accent)
    } else if (gesture == AvatarGesture.POINT || gesture == AvatarGesture.RAISE) {
        drawLimb(otherShoulder, Offset(otherShoulder.x - out * headR * 0.15f, otherShoulder.y + headR * 0.85f), accent)
    }

    when (gesture) {
        AvatarGesture.POINT -> {
            val end = Offset(pointShoulder.x + out * headR * 1.45f * amount, pointShoulder.y - headR * 0.05f)
            drawLimb(pointShoulder, end, accent)
        }
        AvatarGesture.RAISE -> {
            val end = Offset(pointShoulder.x + out * headR * 0.2f, pointShoulder.y - headR * 1.25f * amount)
            drawLimb(pointShoulder, end, accent)
        }
        AvatarGesture.CROSS -> {
            drawLimb(leftShoulder, Offset(cx + headR * 0.55f, shoulderY + headR * 0.55f), accent)
            drawLimb(rightShoulder, Offset(cx - headR * 0.55f, shoulderY + headR * 0.72f), accent)
        }
        AvatarGesture.SHRUG -> {
            drawLimb(leftShoulder, Offset(leftShoulder.x - headR * 0.7f, leftShoulder.y - headR * 0.15f * amount), accent)
            drawLimb(rightShoulder, Offset(rightShoulder.x + headR * 0.7f, rightShoulder.y - headR * 0.15f * amount), accent)
        }
        AvatarGesture.LAUGH -> {
            drawLimb(leftShoulder, Offset(leftShoulder.x - headR * 0.25f, leftShoulder.y - headR * 0.45f), accent)
            drawLimb(rightShoulder, Offset(rightShoulder.x + headR * 0.25f, rightShoulder.y - headR * 0.45f), accent)
        }
        else -> Unit
    }
}

private fun DrawScope.drawLimb(start: Offset, end: Offset, accent: Color) {
    drawLine(
        color = accent.copy(alpha = 0.95f),
        start = start,
        end = end,
        strokeWidth = 7f,
        cap = StrokeCap.Round
    )
    drawCircle(color = accent, radius = 5.5f, center = end)
}

private fun DrawScope.drawHead(
    cx: Float,
    cy: Float,
    headR: Float,
    skin: Color,
    hair: Color,
    accent: Color,
    angular: Boolean,
    emotion: AvatarEmotion,
    gaze: AvatarGaze,
    out: Float,
    blink: Float,
    mouthOpen: Float,
    energy: Float
) {
    if (angular) {
        val path = Path().apply {
            moveTo(cx, cy - headR)
            lineTo(cx + headR * 0.86f, cy - headR * 0.45f)
            lineTo(cx + headR * 0.78f, cy + headR * 0.42f)
            lineTo(cx + headR * 0.28f, cy + headR)
            lineTo(cx - headR * 0.28f, cy + headR)
            lineTo(cx - headR * 0.78f, cy + headR * 0.42f)
            lineTo(cx - headR * 0.86f, cy - headR * 0.45f)
            close()
        }
        drawPath(path, skin)
        drawPath(path, accent.copy(alpha = 0.85f), style = Stroke(width = 2.5f))
    } else {
        drawCircle(color = skin, radius = headR, center = Offset(cx, cy))
        drawCircle(color = accent.copy(alpha = 0.85f), radius = headR, center = Offset(cx, cy), style = Stroke(width = 2.5f))
    }

    val hairPath = Path().apply {
        if (angular) {
            moveTo(cx - headR * 0.78f, cy - headR * 0.15f)
            lineTo(cx - headR * 0.7f, cy - headR * 0.85f)
            lineTo(cx, cy - headR * 1.08f)
            lineTo(cx + headR * 0.7f, cy - headR * 0.85f)
            lineTo(cx + headR * 0.78f, cy - headR * 0.15f)
            lineTo(cx + headR * 0.2f, cy - headR * 0.42f)
            lineTo(cx - headR * 0.2f, cy - headR * 0.42f)
            close()
        } else {
            moveTo(cx - headR * 0.92f, cy - headR * 0.05f)
            quadraticBezierTo(cx - headR * 0.2f, cy - headR * 1.25f, cx + headR * 0.15f, cy - headR * 0.95f)
            quadraticBezierTo(cx + headR * 0.85f, cy - headR * 1.15f, cx + headR * 0.95f, cy)
            quadraticBezierTo(cx + headR * 0.2f, cy - headR * 0.35f, cx - headR * 0.92f, cy - headR * 0.05f)
            close()
        }
    }
    drawPath(hairPath, hair)

    val pupilX = when (gaze) {
        AvatarGaze.OPPONENT -> out * headR * 0.12f
        AvatarGaze.DOWN -> out * headR * 0.04f
        AvatarGaze.AUDIENCE -> 0f
    }
    val pupilY = if (gaze == AvatarGaze.DOWN) headR * 0.1f else 0f
    val eyeY = cy - headR * 0.02f
    val eyeDx = headR * 0.34f
    val eyeWide = when (emotion) {
        AvatarEmotion.SURPRISED -> 1.22f
        AvatarEmotion.ANGRY, AvatarEmotion.SMUG, AvatarEmotion.SKEPTICAL -> 0.72f
        else -> 1f
    }
    val eyeH = headR * 0.18f * eyeWide * (1f - 0.92f * blink)
    drawEye(Offset(cx - eyeDx, eyeY), headR * 0.16f, eyeH, pupilX, pupilY, skin)
    drawEye(Offset(cx + eyeDx, eyeY), headR * 0.16f, eyeH, pupilX, pupilY, skin)
    drawBrows(cx, cy, headR, emotion, out, energy)

    val mouthY = cy + headR * 0.42f
    val mouthShift = if (emotion == AvatarEmotion.SMUG) out * headR * 0.08f else 0f
    drawMouth(Offset(cx + mouthShift, mouthY), headR, emotion, mouthOpen)
}

private fun DrawScope.drawEye(
    center: Offset,
    rx: Float,
    ry: Float,
    pupilX: Float,
    pupilY: Float,
    skin: Color
) {
    drawOval(
        color = Color.White,
        topLeft = Offset(center.x - rx, center.y - ry),
        size = Size(rx * 2f, ry * 2f)
    )
    if (ry > 1.5f) {
        drawCircle(color = MouthInk, radius = rx * 0.46f, center = Offset(center.x + pupilX, center.y + pupilY))
        drawCircle(color = Color.White, radius = rx * 0.14f, center = Offset(center.x + pupilX - rx * 0.12f, center.y + pupilY - rx * 0.12f))
    } else {
        drawLine(skin.copy(alpha = 0.1f), Offset(center.x - rx, center.y), Offset(center.x + rx, center.y), strokeWidth = 2f, cap = StrokeCap.Round)
    }
}

private fun DrawScope.drawBrows(
    cx: Float,
    cy: Float,
    headR: Float,
    emotion: AvatarEmotion,
    out: Float,
    energy: Float
) {
    val y = cy - headR * 0.28f
    val lift = when (emotion) {
        AvatarEmotion.SURPRISED, AvatarEmotion.CONCERNED -> -headR * 0.08f
        AvatarEmotion.ANGRY, AvatarEmotion.DISAGREEING, AvatarEmotion.EMPHATIC -> headR * 0.05f * energy.coerceAtLeast(0.5f)
        else -> 0f
    }
    val outerLift = if (emotion == AvatarEmotion.SKEPTICAL || emotion == AvatarEmotion.SMUG) -headR * 0.1f else 0f
    val innerDrop = if (emotion == AvatarEmotion.ANGRY || emotion == AvatarEmotion.DISAGREEING) headR * 0.08f else 0f
    val leftOuterY = y + lift + if (out > 0f) outerLift else innerDrop
    val rightOuterY = y + lift + if (out > 0f) innerDrop else outerLift
    val innerY = y + lift + innerDrop
    drawLine(
        color = MouthInk,
        start = Offset(cx - headR * 0.56f, leftOuterY),
        end = Offset(cx - headR * 0.16f, innerY),
        strokeWidth = 3.4f,
        cap = StrokeCap.Round
    )
    drawLine(
        color = MouthInk,
        start = Offset(cx + headR * 0.16f, innerY),
        end = Offset(cx + headR * 0.56f, rightOuterY),
        strokeWidth = 3.4f,
        cap = StrokeCap.Round
    )
}

private fun DrawScope.drawMouth(
    center: Offset,
    headR: Float,
    emotion: AvatarEmotion,
    mouthOpen: Float
) {
    val smile = when (emotion) {
        AvatarEmotion.AMUSED, AvatarEmotion.AGREEING, AvatarEmotion.CONFIDENT, AvatarEmotion.SMUG -> true
        AvatarEmotion.ANGRY, AvatarEmotion.DISAGREEING, AvatarEmotion.CONCERNED -> false
        else -> mouthOpen < 0.2f
    }
    if (mouthOpen > 0.28f) {
        val mw = headR * 0.42f
        val mh = headR * (0.12f + mouthOpen * 0.34f)
        drawOval(color = MouthInk, topLeft = Offset(center.x - mw, center.y - mh * 0.5f), size = Size(mw * 2f, mh))
        if (mouthOpen > 0.55f) {
            drawRoundRect(
                color = Color.White.copy(alpha = 0.9f),
                topLeft = Offset(center.x - mw * 0.55f, center.y - mh * 0.35f),
                size = Size(mw * 1.1f, mh * 0.22f),
                cornerRadius = CornerRadius(2f, 2f)
            )
        }
        return
    }
    val arcTop = Offset(center.x - headR * 0.28f, center.y - headR * 0.12f)
    val arcSize = Size(headR * 0.56f, headR * 0.36f)
    if (emotion == AvatarEmotion.SKEPTICAL || emotion == AvatarEmotion.THINKING || emotion == AvatarEmotion.FOCUSED || emotion == AvatarEmotion.IDLE) {
        drawLine(
            color = MouthInk,
            start = Offset(center.x - headR * 0.18f, center.y),
            end = Offset(center.x + headR * 0.18f, center.y),
            strokeWidth = 3f,
            cap = StrokeCap.Round
        )
    } else if (smile) {
        drawArc(
            color = MouthInk,
            startAngle = 20f,
            sweepAngle = 140f,
            useCenter = false,
            topLeft = arcTop,
            size = arcSize,
            style = Stroke(width = 3f, cap = StrokeCap.Round)
        )
    } else {
        drawArc(
            color = MouthInk,
            startAngle = 200f,
            sweepAngle = 140f,
            useCenter = false,
            topLeft = Offset(arcTop.x, center.y - headR * 0.02f),
            size = arcSize,
            style = Stroke(width = 3f, cap = StrokeCap.Round)
        )
    }
}
