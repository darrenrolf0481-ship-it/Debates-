package com.example.data

import android.content.Context
import androidx.annotation.Keep
import com.example.R
import com.example.model.DebateMessage
import com.example.model.MessageRole
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

enum class VoteChoice(val value: String) {
    AGENT_ONE("agent_one"),
    AGENT_TWO("agent_two");

    companion object {
        fun fromValue(raw: String?): VoteChoice? =
            entries.firstOrNull { it.value == raw }
    }
}

@Keep
@IgnoreExtraProperties
data class LiveDebate(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val topic: String = "",
    val agentOneName: String = "AETERNA",
    val agentTwoName: String = "NOVA",
    val agentOneVotes: Long = 0L,
    val agentTwoVotes: Long = 0L,
    val visibility: String = "public",
    val status: String = "open",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val totalVotes: Long
        get() = (agentOneVotes + agentTwoVotes).coerceAtLeast(0L)

    val votingOpen: Boolean
        get() = status == "open"
}

@Keep
@IgnoreExtraProperties
data class DebateVoteRecord(
    @DocumentId val id: String = "",
    val debateId: String = "",
    val userId: String = "",
    val choice: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DebateMessageRecord(
    @DocumentId val id: String = "",
    val debateId: String = "",
    val ownerId: String = "",
    val visibility: String = "public",
    val agentName: String = "",
    val role: String = "MODERATOR",
    val content: String = "",
    val turnIndex: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun toUiMessage(): DebateMessage {
        val parsedRole = MessageRole.entries.firstOrNull { it.name == role } ?: MessageRole.MODERATOR
        return DebateMessage(
            id = id,
            agentName = agentName,
            role = parsedRole,
            content = content,
            isStreaming = false
        )
    }
}

class DebateFirestoreRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing live debates.")
    }

    fun observePublicDebates(): Flow<List<LiveDebate>> = flow {
        val uid = requireUserId()
        val path = "debates"
        emitAll(
            db.collection("debates")
                .whereEqualTo("visibility", "public")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        LiveDebate::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeDebate(debateId: String): Flow<LiveDebate?> = flow {
        val uid = requireUserId()
        require(debateId.isNotBlank()) { "Debate ID cannot be blank" }
        val path = "debates/$debateId"
        emitAll(
            db.collection("debates")
                .document(debateId)
                .snapshots()
                .map { doc ->
                    if (!doc.exists()) null
                    else doc.toObject(
                        LiveDebate::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeUserVote(debateId: String): Flow<VoteChoice?> = flow {
        val uid = requireUserId()
        require(debateId.isNotBlank()) { "Debate ID cannot be blank" }
        val path = "debates/$debateId/votes/$uid"
        emitAll(
            db.collection("debates")
                .document(debateId)
                .collection("votes")
                .document(uid)
                .snapshots()
                .map { doc ->
                    if (!doc.exists()) null
                    else {
                        val vote = doc.toObject(
                            DebateVoteRecord::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                        VoteChoice.fromValue(vote?.choice)
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeDebateMessages(debateId: String): Flow<List<DebateMessage>> = flow {
        val uid = requireUserId()
        require(debateId.isNotBlank()) { "Debate ID cannot be blank" }
        val path = "debates/$debateId/messages"
        emitAll(
            db.collection("debates")
                .document(debateId)
                .collection("messages")
                .whereEqualTo("visibility", "public")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        DebateMessageRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                        .sortedBy { it.turnIndex }
                        .map { it.toUiMessage() }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createDebate(
        topic: String,
        agentOneName: String,
        agentTwoName: String
    ): Result<String> {
        var docPath = "debates"
        return try {
            val uid = requireUserId()
            val cleanTopic = topic.trim().take(500)
            val cleanAgentOne = agentOneName.trim().ifEmpty { "AETERNA" }.take(40)
            val cleanAgentTwo = agentTwoName.trim().ifEmpty { "NOVA" }.take(40)
            require(cleanTopic.isNotEmpty()) { "Debate topic must not be empty" }

            val docRef = db.collection("debates").document()
            docPath = docRef.path

            val payload = mapOf(
                "ownerId" to uid,
                "topic" to cleanTopic,
                "agentOneName" to cleanAgentOne,
                "agentTwoName" to cleanAgentTwo,
                "agentOneVotes" to 0L,
                "agentTwoVotes" to 0L,
                "visibility" to "public",
                "status" to "open",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun appendMessage(
        debateId: String,
        agentName: String,
        role: MessageRole,
        content: String,
        turnIndex: Int
    ): Result<String> {
        var docPath = "debates/$debateId/messages"
        return try {
            val uid = requireUserId()
            val cleanAgent = agentName.trim().ifEmpty { "Moderator" }.take(40)
            val cleanContent = content.trim().take(20000)
            require(debateId.isNotBlank()) { "Debate ID must not be blank" }
            require(cleanContent.isNotEmpty()) { "Message content must not be empty" }

            val docRef = db.collection("debates")
                .document(debateId)
                .collection("messages")
                .document()
            docPath = docRef.path

            val payload = mapOf(
                "debateId" to debateId,
                "ownerId" to uid,
                "visibility" to "public",
                "agentName" to cleanAgent,
                "role" to role.name,
                "content" to cleanContent,
                "turnIndex" to turnIndex.coerceIn(0, 1000).toLong(),
                "createdAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun castOrToggleVote(
        debateId: String,
        choice: VoteChoice
    ): Result<VoteChoice?> {
        val docPath = "debates/$debateId/votes/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            require(debateId.isNotBlank()) { "Debate ID must not be blank" }

            val debateRef = db.collection("debates").document(debateId)
            val voteRef = debateRef.collection("votes").document(uid)

            val resultingChoice: VoteChoice? = db.runTransaction { tx ->
                val debateSnap = tx.get(debateRef)
                if (!debateSnap.exists()) {
                    throw IllegalStateException("This debate no longer exists.")
                }
                val status = debateSnap.getString("status") ?: "open"
                if (status != "open") {
                    throw IllegalStateException("Voting is closed for this debate.")
                }

                val currentOne = (debateSnap.get("agentOneVotes") as? Number)?.toLong() ?: 0L
                val currentTwo = (debateSnap.get("agentTwoVotes") as? Number)?.toLong() ?: 0L

                val voteSnap = tx.get(voteRef)
                val existingChoice = if (voteSnap.exists()) {
                    VoteChoice.fromValue(voteSnap.getString("choice"))
                } else {
                    null
                }

                when {
                    existingChoice == null -> {
                        val nextOne = if (choice == VoteChoice.AGENT_ONE) currentOne + 1L else currentOne
                        val nextTwo = if (choice == VoteChoice.AGENT_TWO) currentTwo + 1L else currentTwo
                        tx.set(
                            voteRef,
                            mapOf(
                                "debateId" to debateId,
                                "userId" to uid,
                                "choice" to choice.value,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        tx.update(
                            debateRef,
                            mapOf(
                                "agentOneVotes" to nextOne,
                                "agentTwoVotes" to nextTwo,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        choice
                    }

                    existingChoice == choice -> {
                        // Tapping the same agent withdraws the user's vote atomically
                        val nextOne = if (choice == VoteChoice.AGENT_ONE) (currentOne - 1L).coerceAtLeast(0L) else currentOne
                        val nextTwo = if (choice == VoteChoice.AGENT_TWO) (currentTwo - 1L).coerceAtLeast(0L) else currentTwo
                        tx.delete(voteRef)
                        tx.update(
                            debateRef,
                            mapOf(
                                "agentOneVotes" to nextOne,
                                "agentTwoVotes" to nextTwo,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        null
                    }

                    else -> {
                        // Switching sides atomically adjusts both tallies
                        val nextOne = if (choice == VoteChoice.AGENT_ONE) currentOne + 1L else (currentOne - 1L).coerceAtLeast(0L)
                        val nextTwo = if (choice == VoteChoice.AGENT_TWO) currentTwo + 1L else (currentTwo - 1L).coerceAtLeast(0L)
                        tx.update(
                            voteRef,
                            mapOf(
                                "choice" to choice.value,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        tx.update(
                            debateRef,
                            mapOf(
                                "agentOneVotes" to nextOne,
                                "agentTwoVotes" to nextTwo,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        choice
                    }
                }
            }.await()

            Result.success(resultingChoice)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun closeVoting(debateId: String): Result<Unit> {
        val docPath = "debates/$debateId"
        return try {
            requireUserId()
            require(debateId.isNotBlank()) { "Debate ID must not be blank" }
            db.collection("debates")
                .document(debateId)
                .update(
                    mapOf(
                        "status" to "closed",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }
}
