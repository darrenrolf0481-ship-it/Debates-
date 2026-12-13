package com.example.avatar

import com.example.model.AgentConfig

data class AvatarScript(
    val speech: String,
    val direction: AvatarDirection?,
    val reactions: List<AvatarReaction>,
    val inferred: AvatarPose?
) {
    val hasCue: Boolean
        get() = direction != null || reactions.isNotEmpty()
}

object AvatarCues {
    const val CONTROL_CONTRACT: String =
        "You control only your own on-stage avatar. The audience never sees or hears these tags, so do not mention them. " +
            "Start every reply with exactly one line: " +
            "[[avatar emotion=<emotion> gesture=<gesture> gaze=<audience|opponent|down> energy=<0-1> listen=<emotion>]] " +
            "emotions: focused, confident, skeptical, amused, surprised, emphatic, angry, smug, concerned, agreeing, disagreeing, thinking " +
            "gestures: none, nod, shake, point, shrug, lean, cross, raise, laugh " +
            "While you speak, insert [[react:<cue>]] at the instant your body should react. " +
            "cues: nod, shake, point, shrug, lean, cross, raise, laugh, scoff, surprise, think, emphasis, agree, disagree, smirk " +
            "listen is the emotion YOUR avatar holds while the opponent speaks next. " +
            "After the control line, write only the spoken argument."

    private val AVATAR_TAG = Regex("\\[\\[\\s*avatar\\b([^\\[\\]]*)\\]\\]", RegexOption.IGNORE_CASE)
    private val REACT_TAG = Regex(
        "\\[\\[\\s*react(?:ion)?\\s*[:=]?\\s*([a-zA-Z][a-zA-Z-]*)\\s*\\]\\]",
        RegexOption.IGNORE_CASE
    )
    private val FIELD = Regex("([a-zA-Z]+)\\s*=\\s*(\"[^\"]*\"|'[^']*'|[^\\s\\]]+)")

    private val LEXICON: List<Pair<AvatarEmotion, List<String>>> = listOf(
        AvatarEmotion.ANGRY to listOf("outrageous", "absurd", "unacceptable", "nonsense", "ridiculous"),
        AvatarEmotion.AMUSED to listOf("amusing", "laughable", "ironic", "comical"),
        AvatarEmotion.SURPRISED to listOf("astonishing", "shocking", "unexpected"),
        AvatarEmotion.SKEPTICAL to listOf("doubtful", "unconvincing", "implausible", "skeptical", "sceptical"),
        AvatarEmotion.DISAGREEING to listOf("disagree", "incorrect", "mistaken", "that's false", "that is false"),
        AvatarEmotion.AGREEING to listOf("i agree", "you're right", "you are right", "exactly right", "well said"),
        AvatarEmotion.CONCERNED to listOf("dangerous", "troubling", "worrying", "at risk"),
        AvatarEmotion.EMPHATIC to listOf("make no mistake", "the fact is", "fundamentally"),
        AvatarEmotion.SMUG to listOf("as i predicted", "told you so"),
        AvatarEmotion.CONFIDENT to listOf("the evidence", "it follows", "therefore")
    )

    fun parse(raw: String): AvatarScript {
        val stable = dropUnclosedTail(raw)
        val direction = AVATAR_TAG.findAll(stable).mapNotNull { parseDirection(it.groupValues[1]) }.lastOrNull()
        val reactions = REACT_TAG.findAll(stable).mapNotNull { reactionFromCue(it.groupValues[1]) }.toList()
        val speech = stripTags(stable)
        return AvatarScript(
            speech = speech,
            direction = direction,
            reactions = reactions,
            inferred = infer(speech)
        )
    }

    fun visibleSpeech(raw: String): String = parse(raw).speech

    fun parseEnergy(raw: String): Float? {
        val n = raw.trim().removeSuffix("%").toFloatOrNull() ?: return null
        val scaled = if (n > 1f) n / 100f else n
        return scaled.coerceIn(0f, 1f)
    }

    private fun dropUnclosedTail(raw: String): String {
        val open = raw.lastIndexOf("[[")
        if (open < 0) return raw
        val close = raw.lastIndexOf("]]")
        return if (open > close) raw.substring(0, open) else raw
    }

    private fun stripTags(stable: String): String {
        return stable
            .replace(AVATAR_TAG, "")
            .replace(REACT_TAG, "")
            .replace(Regex("[ \\t]{2,}"), " ")
            .replace(Regex(" *\\n[ \\t]*"), "\n")
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()
    }

    private fun parseDirection(body: String): AvatarDirection? {
        val trimmed = body.trim()
        if (trimmed.isEmpty()) return null
        val fields = if (trimmed.startsWith(":")) {
            val parts = trimmed.removePrefix(":").split('|').map { it.trim() }
            buildMap {
                parts.getOrNull(0)?.takeIf { it.isNotEmpty() }?.let { put("emotion", it) }
                parts.getOrNull(1)?.takeIf { it.isNotEmpty() }?.let { put("gesture", it) }
                parts.getOrNull(2)?.takeIf { it.isNotEmpty() }?.let { put("gaze", it) }
                parts.getOrNull(3)?.takeIf { it.isNotEmpty() }?.let { put("energy", it) }
                parts.getOrNull(4)?.takeIf { it.isNotEmpty() }?.let { put("listen", it) }
            }
        } else {
            FIELD.findAll(trimmed).associate { match ->
                val key = match.groupValues[1].lowercase()
                val value = match.groupValues[2].trim().trim('"', '\'')
                key to value
            }
        }
        if (fields.isEmpty()) return null
        val direction = AvatarDirection(
            emotion = fields["emotion"]?.let { AvatarEmotion.fromToken(it) },
            gesture = fields["gesture"]?.let { AvatarGesture.fromToken(it) },
            gaze = fields["gaze"]?.let { AvatarGaze.fromToken(it) },
            energy = fields["energy"]?.let { parseEnergy(it) },
            listen = (fields["listen"] ?: fields["listening"])?.let { AvatarEmotion.fromToken(it) }
        )
        val recognized = direction.emotion != null ||
            direction.gesture != null ||
            direction.gaze != null ||
            direction.energy != null ||
            direction.listen != null
        return direction.takeIf { recognized }
    }

    private fun reactionFromCue(token: String): AvatarReaction? = when (normalize(token)) {
        "nod", "yes", "agree" -> AvatarReaction(AvatarGesture.NOD, AvatarEmotion.AGREEING, "Nods")
        "shake", "no", "disagree" -> AvatarReaction(AvatarGesture.SHAKE, AvatarEmotion.DISAGREEING, "Shakes head")
        "scoff" -> AvatarReaction(AvatarGesture.SHAKE, AvatarEmotion.SKEPTICAL, "Scoffs")
        "point", "emphasis", "emphatic" -> AvatarReaction(AvatarGesture.POINT, AvatarEmotion.EMPHATIC, "Points")
        "shrug" -> AvatarReaction(AvatarGesture.SHRUG, AvatarEmotion.SKEPTICAL, "Shrugs")
        "lean", "lean-in", "leanin" -> AvatarReaction(AvatarGesture.LEAN, AvatarEmotion.CONFIDENT, "Leans in")
        "cross", "arms" -> AvatarReaction(AvatarGesture.CROSS, AvatarEmotion.SKEPTICAL, "Arms crossed")
        "raise", "hand" -> AvatarReaction(AvatarGesture.RAISE, AvatarEmotion.EMPHATIC, "Hand raised")
        "laugh", "smile" -> AvatarReaction(AvatarGesture.LAUGH, AvatarEmotion.AMUSED, "Laughs")
        "surprise", "shocked" -> AvatarReaction(AvatarGesture.RAISE, AvatarEmotion.SURPRISED, "Startled")
        "think", "thinking" -> AvatarReaction(AvatarGesture.NONE, AvatarEmotion.THINKING, "Thinks")
        "smirk", "smug" -> AvatarReaction(AvatarGesture.NONE, AvatarEmotion.SMUG, "Smirks")
        else -> null
    }

    private fun infer(speech: String): AvatarPose? {
        if (speech.isBlank()) return null
        val lower = speech.lowercase()
        var best: AvatarEmotion? = null
        var bestScore = 0
        for ((emotion, phrases) in LEXICON) {
            val score = phrases.count { phrase -> phrase in lower }
            if (score > bestScore) {
                bestScore = score
                best = emotion
            }
        }
        if (best == null || bestScore == 0) return null
        val gesture = when (best) {
            AvatarEmotion.DISAGREEING, AvatarEmotion.SKEPTICAL, AvatarEmotion.ANGRY -> AvatarGesture.SHAKE
            AvatarEmotion.AGREEING -> AvatarGesture.NOD
            AvatarEmotion.EMPHATIC -> AvatarGesture.POINT
            AvatarEmotion.AMUSED -> AvatarGesture.LAUGH
            AvatarEmotion.SURPRISED -> AvatarGesture.RAISE
            else -> AvatarGesture.NONE
        }
        val energy = (0.5f + speech.count { it == '!' } * 0.12f).coerceAtMost(1f)
        return AvatarPose(emotion = best, gesture = gesture, gaze = AvatarGaze.OPPONENT, energy = energy)
    }
}

fun AgentConfig.withAvatarControl(): AgentConfig {
    if (systemPrompt.contains("[[avatar")) return this
    val base = systemPrompt.trim()
    val joined = if (base.isEmpty()) {
        AvatarCues.CONTROL_CONTRACT
    } else {
        "$base\n\n${AvatarCues.CONTROL_CONTRACT}"
    }
    return copy(systemPrompt = joined)
}

fun AvatarStageState.absorb(script: AvatarScript, phase: AvatarPhase): AvatarStageState {
    val restarted = script.reactions.size < appliedReactionCount
    var pose = pose
    var listenPose = listenPose
    var directed = if (restarted) false else directedThisTurn
    var burst = if (restarted) AvatarGesture.NONE else burst
    var burstEmotion: AvatarEmotion? = if (restarted) null else burstEmotion
    var serial = burstSerial
    var count = if (restarted) 0 else appliedReactionCount
    var label = if (restarted) "" else reactionLabel

    script.direction?.let { dir ->
        pose = pose.copy(
            emotion = dir.emotion ?: pose.emotion,
            gesture = dir.gesture ?: AvatarGesture.NONE,
            gaze = dir.gaze ?: AvatarGaze.OPPONENT,
            energy = dir.energy ?: pose.energy
        )
        dir.listen?.let { listenPose = listenPoseFor(it) }
        directed = true
    }

    if (!directed && script.speech.length >= 40) {
        pose = script.inferred ?: AvatarPose(
            emotion = AvatarEmotion.FOCUSED,
            gesture = AvatarGesture.NONE,
            gaze = AvatarGaze.OPPONENT,
            energy = 0.5f
        )
        directed = true
    }

    if (script.reactions.size > count) {
        val latest = script.reactions.last()
        burst = latest.gesture
        burstEmotion = latest.emotion
        serial += 1
        count = script.reactions.size
        label = latest.label
        pose = pose.copy(emotion = latest.emotion, gesture = latest.gesture)
        directed = true
    }

    return copy(
        phase = phase,
        pose = pose,
        listenPose = listenPose,
        burst = burst,
        burstEmotion = burstEmotion,
        burstSerial = serial,
        appliedReactionCount = count,
        directedThisTurn = directed,
        reactionLabel = label
    )
}
