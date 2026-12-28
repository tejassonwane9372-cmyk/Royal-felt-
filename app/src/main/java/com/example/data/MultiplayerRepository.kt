package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class MultiplayerRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUid(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Please sign in with Google first.")

    fun observeActiveRooms(): Flow<List<GameRoom>> =
        db.collection("game_rooms")
            .snapshots()
            .map { snap ->
                snap.toObjects(GameRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.updatedAt?.seconds ?: Long.MAX_VALUE }
            }
            .catch { error ->
                val root = extractFirestoreRootError(error) ?: throw error
                if (auth.currentUser != null) handleFirestoreError(root, OperationType.LIST, "game_rooms")
                throw error
            }

    fun observeRoomEvents(roomId: String): Flow<List<RoomEvent>> =
        db.collection("game_rooms").document(roomId).collection("events")
            .snapshots()
            .map { snap ->
                snap.toObjects(RoomEvent::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE }
                    .take(25)
            }
            .catch { error ->
                val root = extractFirestoreRootError(error) ?: throw error
                if (auth.currentUser != null) handleFirestoreError(root, OperationType.LIST, "game_rooms/$roomId/events")
                throw error
            }

    suspend fun createRoom(
        profile: UserProfile,
        gameType: GameType,
        title: String,
        stakeCents: Long,
        maxPlayers: Long,
        isPrivate: Boolean = false
    ): Result<String> {
        var path = "game_rooms"
        return try {
            val uid = requireUid()
            val cleanTitle = title.trim().ifBlank { "${gameType.displayName} Lounge" }.take(60)
            require(stakeCents in 100L..500000L) { "Stake must be between ₹1 and ₹5,000." }
            require(maxPlayers in 2L..6L) { "Seats must be 2 to 6." }

            val inviteCode = if (isPrivate) generateRoomInviteCode() else null
            val roomRef = db.collection("game_rooms").document()
            path = roomRef.path
            val batch = db.batch()
            val roomPayload = mutableMapOf<String, Any?>(
                "hostId" to uid,
                "hostName" to profile.displayName.take(60),
                "gameType" to gameType.name,
                "title" to cleanTitle,
                "stakeCents" to stakeCents,
                "maxPlayers" to maxPlayers,
                "playerIds" to listOf(uid),
                "playerNames" to listOf(profile.displayName.take(60)),
                "potCents" to stakeCents,
                "roundNumber" to 1L,
                "status" to "WAITING",
                "isPrivate" to isPrivate,
                "inviteCode" to inviteCode,
                "lastActionText" to if (isPrivate && inviteCode != null) {
                    "Private room ready • Code $inviteCode"
                } else {
                    "${profile.displayName.take(30)} opened the table"
                },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            batch.set(roomRef, roomPayload)
            batch.set(
                roomRef.collection("events").document(),
                mapOf(
                    "roomId" to roomRef.id,
                    "senderId" to uid,
                    "senderName" to profile.displayName.take(60),
                    "actionType" to "JOIN",
                    "message" to "Opened ${gameType.displayName} table (${stakeCents.formatCurrency()} buy-in)",
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            Result.success(roomRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun joinRoom(room: GameRoom, profile: UserProfile): Result<Unit> {
        val path = "game_rooms/${room.id}"
        return try {
            val uid = requireUid()
            if (room.playerIds.contains(uid)) return Result.success(Unit)
            require(room.status != "FINISHED") { "This table has already ended." }
            require(room.playerIds.size < room.maxPlayers.toInt()) { "This table is full." }

            val updatedIds = (room.playerIds + uid).take(6)
            val updatedNames = (room.playerNames + profile.displayName.take(60)).take(6)
            val newPot = (room.potCents + room.stakeCents).coerceAtMost(5000000L)
            val batch = db.batch()
            val roomRef = db.collection("game_rooms").document(room.id)
            batch.update(
                roomRef,
                mapOf(
                    "playerIds" to updatedIds,
                    "playerNames" to updatedNames,
                    "potCents" to newPot,
                    "status" to if (updatedIds.size >= 2) "PLAYING" else room.status,
                    "lastActionText" to "${profile.displayName.take(30)} joined the table",
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.set(
                roomRef.collection("events").document(),
                mapOf(
                    "roomId" to room.id,
                    "senderId" to uid,
                    "senderName" to profile.displayName.take(60),
                    "actionType" to "JOIN",
                    "message" to "Joined the table • Pot is now ${newPot.formatCurrency()}",
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun joinRoomByInviteCode(rawCode: String, profile: UserProfile): Result<GameRoom> {
        val path = "game_rooms"
        return try {
            requireUid()
            val code = rawCode.trim().uppercase().filter { it.isLetterOrDigit() }
            require(code.length in 4..8) { "Enter a valid 6-character invite code." }
            val snap = db.collection("game_rooms")
                .whereEqualTo("inviteCode", code)
                .get()
                .await()
            val room = snap.toObjects(GameRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .firstOrNull { it.status != "FINISHED" }
                ?: return Result.failure(IllegalArgumentException("No active private room found for code $code."))
            joinRoom(room, profile).getOrThrow()
            Result.success(room)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun postRoomAction(
        room: GameRoom,
        profile: UserProfile,
        actionType: String,
        message: String,
        potDeltaCents: Long = 0L
    ): Result<Unit> {
        val path = "game_rooms/${room.id}"
        return try {
            val uid = requireUid()
            val roomRef = db.collection("game_rooms").document(room.id)
            val newPot = (room.potCents + potDeltaCents).coerceIn(0L, 5000000L)
            val batch = db.batch()
            if (room.status != "FINISHED" && room.playerIds.contains(uid)) {
                batch.update(
                    roomRef,
                    mapOf(
                        "potCents" to newPot,
                        "roundNumber" to (room.roundNumber + 1L),
                        "status" to "PLAYING",
                        "lastActionText" to message.take(160),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }
            batch.set(
                roomRef.collection("events").document(),
                mapOf(
                    "roomId" to room.id,
                    "senderId" to uid,
                    "senderName" to profile.displayName.take(60),
                    "actionType" to actionType,
                    "message" to message.take(200),
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun finishRoom(
        room: GameRoom,
        profile: UserProfile,
        won: Boolean,
        summary: String
    ): Result<Unit> {
        val path = "game_rooms/${room.id}"
        return try {
            val uid = requireUid()
            if (!room.playerIds.contains(uid) || room.status == "FINISHED") return Result.success(Unit)
            val roomRef = db.collection("game_rooms").document(room.id)
            val batch = db.batch()
            batch.update(
                roomRef,
                mapOf(
                    "status" to "FINISHED",
                    "winnerId" to if (won) uid else room.hostId,
                    "winnerName" to if (won) profile.displayName.take(60) else room.hostName.take(60),
                    "potCents" to room.potCents,
                    "lastActionText" to summary.take(160),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.set(
                roomRef.collection("events").document(),
                mapOf(
                    "roomId" to room.id,
                    "senderId" to uid,
                    "senderName" to profile.displayName.take(60),
                    "actionType" to "WIN",
                    "message" to summary.take(200),
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }
}
