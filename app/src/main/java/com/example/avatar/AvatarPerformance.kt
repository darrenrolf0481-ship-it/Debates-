package com.example.avatar

import com.example.model.MessageRole

enum class AvatarEmotion {
    IDLE,
    THINKING,
    FOCUSED,
    CONFIDENT,
    SKEPTICAL,
    AMUSED,
    SURPRISED,
    EMPHATIC,
    ANGRY,
    SMUG,
    CONCERNED,
    AGREEING,
    DISAGREEING;

    fun label(): String = when (this) {
        IDLE -> "Neutral"
        THINKING -> "Thinking"
        FOCUSED -> "Focused"
        CONFIDENT -> "Confident"
        SKEPTICAL -> "Skeptical"
        AMUSED -> "Amused"
        SURPRISED -> "Surprised"
        EMPHATIC -> "Emphatic"
        ANGRY -> "Angry"
        SMUG -> "Smug"
        CONCERNED -> "Concerned"
        AGREEING -> "Agreeing"
        DISAGREEING -> "Disagreeing"
    }

    companion object {
        fun fromToken(token: String): AvatarEmotion? = when (normalize(token)) {
            "idle", "neutral", "calm", "ready" -> IDLE
            "thinking", "think", "ponder", "pondering" -> THINKING
            "focused", "focus", "steady" -> FOCUSED
            "confident", "confidence", "sure", "certain" -> CONFIDENT
            "skeptical", "sceptical", "doubt", "unconvinced" -> SKEPTICAL
            "amused", "amusement", "funny" -> AMUSED
            "surprised", "surprise", "shocked", "shock" -> SURPRISED
            "emphatic", "emphasis", "forceful" -> EMPHATIC
            "angry", "anger", "mad", "furious" -> ANGRY
            "smug", "smirk" -> SMUG
            "concerned", "concern", "worried", "worry" -> CONCERNED
            "agreeing", "agree", "agreement" -> AGREEING
            "disagreeing", "disagree", "disagreement" -> DISAGREEING
            else -> null
        }
    }
}

enum class AvatarGesture {
    NONE,
    NOD,
    SHAKE,
    POINT,
    SHRUG,
    LEAN,
    CROSS,
    RAISE,
    LAUGH;

    fun label(): String = when (this) {
        NONE -> ""
        NOD -> "Nods"
        SHAKE -> "Shakes head"
        POINT -> "Points"
        SHRUG -> "Shrugs"
        LEAN -> "Leans in"
        CROSS -> "Arms crossed"
        RAISE -> "Hand raised"
        LAUGH -> "Laughs"
    }

    companion object {
        fun fromToken(token: String): AvatarGesture? = when (normalize(token)) {
            "none", "still", "idle" -> NONE
            "nod", "nods", "yes" -> NOD
            "shake", "shakes", "no" -> SHAKE
            "point", "points" -> POINT
            "shrug", "shrugs" -> SHRUG
            "lean", "leanin", "lean-in" -> LEAN
            "cross", "crossed", "arms" -> CROSS
            "raise", "raised", "hand" -> RAISE
            "laugh", "laughs" -> LAUGH
            else -> null
        }
    }
}

enum class AvatarGaze {
    AUDIENCE,
    OPPONENT,
    DOWN;

    companion object {
        fun fromToken(token: String): AvatarGaze? = when (normalize(token)) {
            "audience", "crowd", "forward", "camera", "viewer" -> AUDIENCE
            "opponent", "them", "other", "rival", "across" -> OPPONENT
            "down", "floor", "notes" -> DOWN
            else -> null
        }
    }
}

enum class AvatarPhase {
    IDLE,
    THINKING,
    SPEAKING,
    LISTENING;

    fun label(): String = when (this) {
        IDLE -> "Ready"
        THINKING -> "Composing"
        SPEAKING -> "Speaking"
        LISTENING -> "Listening"
    }
}

data class AvatarPose(
    val emotion: AvatarEmotion = AvatarEmotion.IDLE,
    val gesture: AvatarGesture = AvatarGesture.NONE,
    val gaze: AvatarGaze = AvatarGaze.AUDIENCE,
    val energy: Float = 0.35f
)

data class AvatarDirection(
    val emotion: AvatarEmotion? = null,
    val gesture: AvatarGesture? = null,
    val gaze: AvatarGaze? = null,
    val energy: Float? = null,
    val listen: AvatarEmotion? = null
)

data class AvatarReaction(
    val gesture: AvatarGesture,
    val emotion: AvatarEmotion,
    val label: String
)

data class AvatarStageState(
    val phase: AvatarPhase = AvatarPhase.IDLE,
    val pose: AvatarPose = AvatarPose(),
    val listenPose: AvatarPose = AvatarPose(
        emotion = AvatarEmotion.SKEPTICAL,
        gaze = AvatarGaze.OPPONENT,
        energy = 0.4f
    ),
    val burst: AvatarGesture = AvatarGesture.NONE,
    val burstEmotion: AvatarEmotion? = null,
    val burstSerial: Int = 0,
    val appliedReactionCount: Int = 0,
    val directedThisTurn: Boolean = false,
    val reactionLabel: String = "",
    val voicing: Boolean = false,
    val sourceMessageId: String? = null
) {
    fun beginTurn(): AvatarStageState = copy(
        phase = AvatarPhase.THINKING,
        pose = AvatarPose(
            emotion = AvatarEmotion.THINKING,
            gaze = AvatarGaze.DOWN,
            energy = 0.35f
        ),
        burst = AvatarGesture.NONE,
        burstEmotion = null,
        appliedReactionCount = 0,
        directedThisTurn = false,
        reactionLabel = ""
    )

    fun beginListening(): AvatarStageState = copy(
        phase = AvatarPhase.LISTENING,
        burst = AvatarGesture.NONE,
        burstEmotion = null,
        reactionLabel = ""
    )

    fun settle(): AvatarStageState = copy(
        phase = AvatarPhase.IDLE,
        burst = AvatarGesture.NONE,
        burstEmotion = null,
        reactionLabel = ""
    )

    companion object {
        fun ready(role: MessageRole): AvatarStageState {
            val speaking = if (role == MessageRole.AGENT_TWO) {
                AvatarPose(AvatarEmotion.AMUSED, gaze = AvatarGaze.AUDIENCE, energy = 0.32f)
            } else {
                AvatarPose(AvatarEmotion.CONFIDENT, gaze = AvatarGaze.AUDIENCE, energy = 0.32f)
            }
            val listening = if (role == MessageRole.AGENT_TWO) {
                listenPoseFor(AvatarEmotion.CONCERNED)
            } else {
                listenPoseFor(AvatarEmotion.SKEPTICAL)
            }
            return AvatarStageState(pose = speaking, listenPose = listening)
        }
    }
}

fun listenPoseFor(emotion: AvatarEmotion): AvatarPose = AvatarPose(
    emotion = emotion,
    gesture = when (emotion) {
        AvatarEmotion.SKEPTICAL,
        AvatarEmotion.DISAGREEING,
        AvatarEmotion.ANGRY -> AvatarGesture.CROSS
        AvatarEmotion.AMUSED,
        AvatarEmotion.AGREEING -> AvatarGesture.NOD
        AvatarEmotion.SURPRISED -> AvatarGesture.RAISE
        else -> AvatarGesture.NONE
    },
    gaze = AvatarGaze.OPPONENT,
    energy = 0.42f
)

internal fun normalize(token: String): String =
    token.trim().lowercase().replace('_', '-').replace(' ', '-')
