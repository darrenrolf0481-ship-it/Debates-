package com.example.avatar

import com.example.model.AgentConfig
import com.example.model.MessageRole
import com.example.model.Provider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AvatarScriptTest {

    @Test
    fun stripsControlTagsFromSpokenText() {
        val raw = """
            [[avatar emotion=confident gesture=point gaze=opponent energy=0.8 listen=skeptical]]
            I disagree with the premise. [[react:shake]] The harbor stays public.
        """.trimIndent()

        val script = AvatarCues.parse(raw)

        assertEquals("I disagree with the premise. The harbor stays public.", script.speech)
        assertFalse(script.speech.contains("[["))
        assertEquals(AvatarEmotion.CONFIDENT, script.direction?.emotion)
        assertEquals(AvatarGesture.POINT, script.direction?.gesture)
        assertEquals(AvatarGaze.OPPONENT, script.direction?.gaze)
        assertEquals(0.8f, script.direction?.energy ?: -1f, 0.001f)
        assertEquals(AvatarEmotion.SKEPTICAL, script.direction?.listen)
        assertEquals(1, script.reactions.size)
        assertEquals(AvatarGesture.SHAKE, script.reactions.first().gesture)
        assertEquals(AvatarEmotion.DISAGREEING, script.reactions.first().emotion)
    }

    @Test
    fun acceptsQuotedFieldsAndPipeShorthand() {
        val quoted = AvatarCues.parse(
            "[[avatar emotion=\"smug\" gesture='shrug' gaze=\"down\" energy=\"80\" listen=\"amused\"]] Quite so."
        )
        assertEquals(AvatarEmotion.SMUG, quoted.direction?.emotion)
        assertEquals(AvatarGesture.SHRUG, quoted.direction?.gesture)
        assertEquals(AvatarGaze.DOWN, quoted.direction?.gaze)
        assertEquals(0.8f, quoted.direction?.energy ?: -1f, 0.001f)
        assertEquals(AvatarEmotion.AMUSED, quoted.direction?.listen)
        assertEquals("Quite so.", quoted.speech)

        val piped = AvatarCues.parse("[[avatar:emphatic|point|audience|1|concerned]] Hold that line.")
        assertEquals(AvatarEmotion.EMPHATIC, piped.direction?.emotion)
        assertEquals(AvatarGesture.POINT, piped.direction?.gesture)
        assertEquals(AvatarGaze.AUDIENCE, piped.direction?.gaze)
        assertEquals(1f, piped.direction?.energy ?: -1f, 0.001f)
        assertEquals(AvatarEmotion.CONCERNED, piped.direction?.listen)
    }

    @Test
    fun hidesAnUnclosedTagUntilItFinishes() {
        val script = AvatarCues.parse("Hello there [[react:no")
        assertEquals("Hello there", script.speech)
        assertTrue(script.reactions.isEmpty())
        assertNull(script.direction)
    }

    @Test
    fun leavesOrdinaryProseUntouched() {
        val prose = "I react strongly, and the word avatar is not a cue."
        assertEquals(prose, AvatarCues.visibleSpeech(prose))
    }

    @Test
    fun mapsReactionCues() {
        val script = AvatarCues.parse("[[react:scoff]] [[reaction: laugh]] [[react=lean-in]]")
        assertEquals(listOf("Scoffs", "Laughs", "Leans in"), script.reactions.map { it.label })
        assertEquals("", script.speech)
    }

    @Test
    fun absorbPlaysEachNewReactionOnce() {
        val start = AvatarStageState.ready(MessageRole.AGENT_ONE).beginTurn()
        val first = start.absorb(
            AvatarCues.parse("[[avatar emotion=confident gesture=none gaze=opponent energy=0.6 listen=skeptical]] Point. [[react:point]]"),
            AvatarPhase.SPEAKING
        )
        assertEquals(1, first.burstSerial)
        assertEquals(AvatarGesture.POINT, first.burst)
        assertEquals(AvatarEmotion.SKEPTICAL, first.listenPose.emotion)
        assertEquals(AvatarGesture.CROSS, first.listenPose.gesture)

        val same = first.absorb(
            AvatarCues.parse("[[avatar emotion=confident gesture=none gaze=opponent energy=0.6 listen=skeptical]] Point. [[react:point]]"),
            AvatarPhase.SPEAKING
        )
        assertEquals(1, same.burstSerial)

        val next = same.absorb(
            AvatarCues.parse("[[avatar emotion=confident gesture=none gaze=opponent energy=0.6 listen=skeptical]] Point. [[react:point]] [[react:laugh]]"),
            AvatarPhase.SPEAKING
        )
        assertEquals(2, next.burstSerial)
        assertEquals(AvatarGesture.LAUGH, next.pose.gesture)
        assertEquals(AvatarEmotion.AMUSED, next.pose.emotion)
    }

    @Test
    fun absorbRestartsWhenTheModelBufferShrinks() {
        val primed = AvatarStageState.ready(MessageRole.AGENT_TWO).beginTurn().absorb(
            AvatarCues.parse("[[react:nod]] [[react:shake]]"),
            AvatarPhase.SPEAKING
        )
        assertEquals(2, primed.appliedReactionCount)

        val restarted = primed.absorb(
            AvatarCues.parse("[[avatar emotion=concerned gesture=lean gaze=opponent energy=0.4 listen=amused]] A fresh pass."),
            AvatarPhase.SPEAKING
        )
        assertEquals(0, restarted.appliedReactionCount)
        assertEquals(AvatarEmotion.CONCERNED, restarted.pose.emotion)
        assertEquals(AvatarGesture.LEAN, restarted.pose.gesture)
        assertEquals(AvatarEmotion.AMUSED, restarted.listenPose.emotion)
    }

    @Test
    fun speechWithoutCuesBecomesAFocusedPose() {
        val state = AvatarStageState.ready(MessageRole.AGENT_ONE).beginTurn()
        val script = AvatarCues.parse(
            "The harbor should stay public for the next decade of repairs and access."
        )
        val next = state.absorb(script, AvatarPhase.SPEAKING)
        assertEquals(AvatarEmotion.FOCUSED, next.pose.emotion)
        assertEquals(AvatarGaze.OPPONENT, next.pose.gaze)
        assertTrue(next.directedThisTurn)
    }

    @Test
    fun speechCanStillImplyAReactionWhenTagsAreMissing() {
        val state = AvatarStageState.ready(MessageRole.AGENT_ONE).beginTurn()
        val next = state.absorb(
            AvatarCues.parse("I disagree with the premise, and the conclusion is incorrect as well."),
            AvatarPhase.SPEAKING
        )
        assertEquals(AvatarEmotion.DISAGREEING, next.pose.emotion)
        assertEquals(AvatarGesture.SHAKE, next.pose.gesture)
    }

    @Test
    fun controlContractIsAppendedOnce() {
        val agent = AgentConfig(
            name = "AETERNA",
            provider = Provider.GOOGLE,
            model = "gemini-4-hydrogen",
            systemPrompt = "You are AETERNA.",
            voiceId = "en-US-ChristopherNeural"
        )
        val once = agent.withAvatarControl()
        assertTrue(once.systemPrompt.contains("[[avatar"))
        assertTrue(once.systemPrompt.startsWith("You are AETERNA."))
        val twice = once.withAvatarControl()
        assertEquals(once.systemPrompt, twice.systemPrompt)
    }

    @Test
    fun listeningPoseMatchesTheEmotionTheAgentChose() {
        val pose = listenPoseFor(AvatarEmotion.SURPRISED)
        assertEquals(AvatarGesture.RAISE, pose.gesture)
        assertEquals(AvatarGaze.OPPONENT, pose.gaze)
    }
}
