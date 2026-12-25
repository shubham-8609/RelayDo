package com.example.data.firebase

import android.content.Context
import android.util.Log
import com.example.R
import com.example.RelayDoApplication
import com.example.domain.coroutines.DefaultRelayDispatchers
import com.example.domain.coroutines.RelayDispatchers
import com.example.domain.model.ActivityEvent
import com.example.domain.model.ActivityEventType
import com.example.domain.model.GroupInvite
import com.example.domain.model.GroupType
import com.example.domain.model.RelayFormatters
import com.example.domain.model.SharedTask
import com.example.domain.model.TaskCadence
import com.example.domain.model.TaskCategory
import com.example.domain.model.TaskGroup
import com.example.domain.model.TaskImportance
import com.example.domain.model.TaskStatus
import com.example.domain.model.TaskTimelineEvent
import com.example.domain.model.TaskTimelineEventType
import com.example.domain.model.UserProfile
import com.example.domain.policy.TaskAccessPolicy
import com.example.domain.repository.TaskBoardRepository
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.security.SecureRandom
import java.util.Calendar
import java.util.Date

class RelayDoRepository(
    private val db: FirebaseFirestore,
    private val dispatchers: RelayDispatchers = DefaultRelayDispatchers
) : TaskBoardRepository {

    constructor(context: Context) : this(
        (context.applicationContext as? RelayDoApplication)?.appContainer?.firestore
            ?: FirebaseFirestore.getInstance(
                context.applicationContext.getString(R.string.firestore_database_id)
            )
    )

    private val auth = Firebase.auth
    private val secureRandom = SecureRandom()
    private val inviteAlphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in before accessing Firestore.")

    private fun currentUserDisplayName(): String {
        val user = auth.currentUser
        val name = user?.displayName?.trim()
        if (!name.isNullOrBlank()) return name.take(80)
        val emailPrefix = user?.email?.substringBefore("@")?.trim()
        if (!emailPrefix.isNullOrBlank()) return emailPrefix.take(80)
        return "RelayDo Member"
    }

    private fun generateInviteCode(): String =
        buildString(6) {
            repeat(6) {
                append(inviteAlphabet[secureRandom.nextInt(inviteAlphabet.length)])
            }
        }

    private suspend fun generateUniqueInviteCode(): String {
        repeat(5) {
            val candidate = generateInviteCode()
            val exists = runCatching {
                db.collection("invites").document(candidate).get().await().exists()
            }.getOrDefault(false)
            if (!exists) return candidate
        }
        return generateInviteCode()
    }

    private fun buildTimelineEventPayload(
        taskId: String,
        groupId: String,
        eventType: TaskTimelineEventType,
        actorUid: String,
        actorName: String,
        summary: String,
        participantUids: List<String>,
        note: String? = null,
        previousDueAt: Timestamp? = null,
        newDueAt: Timestamp? = null,
        targetUid: String? = null,
        targetName: String? = null
    ): Map<String, Any> {
        val map = mutableMapOf<String, Any>(
            "taskId" to taskId,
            "groupId" to groupId,
            "eventType" to eventType.name,
            "actorUid" to actorUid,
            "actorName" to actorName.take(80),
            "summary" to summary.take(240),
            "participantUids" to participantUids.filter { it.isNotBlank() }.distinct(),
            "createdAt" to FieldValue.serverTimestamp()
        )
        if (!note.isNullOrBlank()) map["note"] = note.trim().take(240)
        if (previousDueAt != null) map["previousDueAt"] = previousDueAt
        if (newDueAt != null) map["newDueAt"] = newDueAt
        if (!targetUid.isNullOrBlank()) map["targetUid"] = targetUid
        if (!targetName.isNullOrBlank()) map["targetName"] = targetName.take(80)
        return map
    }

    private fun computeResponseMinutes(task: SharedTask, nowMillis: Long): Long {
        val anchor = task.reassignedAt?.toDate()?.time
            ?: task.createdAt?.toDate()?.time
            ?: nowMillis
        return ((nowMillis - anchor) / 60_000L).coerceIn(0L, 525_600L)
    }

    private fun computeCompletionDeltaMinutes(task: SharedTask, nowMillis: Long): Long {
        val due = task.dueMillis()
        if (due <= 0L) return 0L
        return ((due - nowMillis) / 60_000L).coerceIn(-525_600L, 525_600L)
    }

    private fun computeNextStreak(profile: UserProfile?, nowMillis: Long): Pair<Long, Long> {
        val previousCurrent = profile?.currentStreak ?: 0L
        val previousBest = profile?.bestStreak ?: 0L
        val lastDoneMillis = profile?.lastCompletedAt?.toDate()?.time
            ?: return 1L to maxOf(1L, previousBest)

        val lastCal = Calendar.getInstance().apply { timeInMillis = lastDoneMillis }
        val nowCal = Calendar.getInstance().apply { timeInMillis = nowMillis }

        val sameDay = lastCal.get(Calendar.YEAR) == nowCal.get(Calendar.YEAR) &&
            lastCal.get(Calendar.DAY_OF_YEAR) == nowCal.get(Calendar.DAY_OF_YEAR)
        if (sameDay) {
            val safe = previousCurrent.coerceAtLeast(1L)
            return safe to maxOf(previousBest, safe)
        }

        val yesterdayCal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_YEAR, -1)
        }
        val wasYesterday = lastCal.get(Calendar.YEAR) == yesterdayCal.get(Calendar.YEAR) &&
            lastCal.get(Calendar.DAY_OF_YEAR) == yesterdayCal.get(Calendar.DAY_OF_YEAR)
        val next = if (wasYesterday) previousCurrent + 1L else 1L
        return next to maxOf(previousBest, next)
    }

    private suspend fun readCurrentUserProfileOrNull(uid: String): UserProfile? {
        return runCatching {
            val snap = db.collection("users").document(uid).get().await()
            if (snap.exists()) {
                snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else {
                null
            }
        }.onFailure { err ->
            Log.w(TAG, "Profile lookup skipped during batch preparation: ${err.message}")
        }.getOrNull()
    }

    private suspend fun readActiveGroupMemberUids(groupId: String): List<String> {
        if (groupId.isBlank()) return emptyList()
        return runCatching {
            val snap = db.collection("groups").document(groupId).get().await()
            if (!snap.exists()) return emptyList()
            (snap.get("memberUids") as? List<*>)
                ?.filterIsInstance<String>()
                .orEmpty()
        }.onFailure { err ->
            Log.w(TAG, "Group membership lookup skipped: ${err.message}")
        }.getOrDefault(emptyList())
    }

    private suspend fun softDeleteUserTasksInGroup(
        groupId: String,
        uid: String,
        actorName: String,
        onlyOwnedByActor: Boolean
    ) {
        val refs = LinkedHashMap<String, Pair<DocumentReference, SharedTask>>()
        val assignedToActor = runCatching {
            db.collection("tasks").whereEqualTo("assigneeId", uid).get().await()
        }.getOrNull()
        assignedToActor?.documents?.forEach { doc ->
            val task = doc.toObject(SharedTask::class.java)
            if (task != null && !task.deleted && task.groupId == groupId && (!onlyOwnedByActor || task.assignerId == uid)) {
                refs[doc.id] = doc.reference to task.copy(id = doc.id)
            }
        }
        val assignedByActor = runCatching {
            db.collection("tasks").whereEqualTo("assignerId", uid).get().await()
        }.getOrNull()
        assignedByActor?.documents?.forEach { doc ->
            val task = doc.toObject(SharedTask::class.java)
            if (task != null && !task.deleted && task.groupId == groupId) {
                refs[doc.id] = doc.reference to task.copy(id = doc.id)
            }
        }

        if (refs.isEmpty()) return
        refs.values.toList().chunked(200).forEach { chunk ->
            runCatching {
                db.runBatch { batch ->
                    chunk.forEach { (ref, task) ->
                        batch.update(
                            ref,
                            mapOf(
                                "deleted" to true,
                                "deletedAt" to FieldValue.serverTimestamp(),
                                "deletedByUid" to uid,
                                "deletedByName" to actorName,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        val timelineRef = ref.collection("events").document()
                        batch.set(
                            timelineRef,
                            buildTimelineEventPayload(
                                taskId = task.id,
                                groupId = groupId,
                                eventType = TaskTimelineEventType.SOFT_DELETED,
                                actorUid = uid,
                                actorName = actorName,
                                summary = "$actorName archived \"${task.title}\" while leaving/removing the team",
                                participantUids = listOf(task.assignerId, task.assigneeId)
                            )
                        )
                    }
                }.await()
            }.onFailure { err ->
                Log.w(TAG, "Partial team task archival skipped: ${err.message}")
            }
        }
    }

    // --- User Profile & FCM Sync ---

    override fun observeCurrentUserProfile(): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        val path = "users/$uid"
        emitAll(
            db.collection("users")
                .document(uid)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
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

    override suspend fun syncCurrentUserProfile(): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in"))
        val uid = user.uid
        val path = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            val displayName = currentUserDisplayName()
            val email = (user.email ?: "").take(160)
            val photoUrl = user.photoUrl?.toString()?.take(500)

            if (!snap.exists()) {
                val createPayload = mutableMapOf<String, Any>(
                    "uid" to uid,
                    "displayName" to displayName,
                    "email" to email,
                    "lastActiveAt" to FieldValue.serverTimestamp(),
                    "totalTasksSent" to 0L,
                    "totalTasksCompleted" to 0L,
                    "onTimeCompletedCount" to 0L,
                    "totalTasksRefused" to 0L,
                    "currentStreak" to 0L,
                    "bestStreak" to 0L,
                    "totalResponseTimeMinutes" to 0L,
                    "responseCount" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!photoUrl.isNullOrBlank()) {
                    createPayload["photoUrl"] = photoUrl
                }
                docRef.set(createPayload).await()
            } else {
                val updatePayload = mutableMapOf<String, Any>(
                    "displayName" to displayName,
                    "email" to email,
                    "lastActiveAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!photoUrl.isNullOrBlank()) {
                    updatePayload["photoUrl"] = photoUrl
                }
                docRef.update(updatePayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateFcmToken(token: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        val clean = token.trim().take(512)
        if (clean.isBlank()) return Result.success(Unit)
        return runCatching {
            db.collection("users").document(uid).update(
                mapOf(
                    "fcmToken" to clean,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Unit
        }.onFailure { err ->
            // Non-fatal if live Firestore rules haven't been redeployed with `fcmToken` yet.
            Log.w(TAG, "FCM token sync deferred until rules allow fcmToken: ${err.message}")
        }
    }

    override suspend fun updateNotificationPrefs(
        quietHoursEnabled: Boolean,
        quietHoursStartHour: Int,
        quietHoursEndHour: Int,
        utcOffsetMinutes: Int
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        return runCatching {
            db.collection("users").document(uid).update(
                mapOf(
                    "quietHoursEnabled" to quietHoursEnabled,
                    "quietHoursStartHour" to quietHoursStartHour.coerceIn(0, 23),
                    "quietHoursEndHour" to quietHoursEndHour.coerceIn(0, 23),
                    "utcOffsetMinutes" to utcOffsetMinutes,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Unit
        }.onFailure { err ->
            Log.w(TAG, "Notification prefs sync deferred: ${err.message}")
        }
    }

    override suspend fun deleteCurrentUserAccount(): Result<Unit> {
        return try {
            val user = auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in."))
            val uid = user.uid
            // Delete Firestore profile doc first while still authenticated
            runCatching {
                db.collection("users").document(uid).delete().await()
            }.onFailure { err ->
                handleFirestoreError(err, OperationType.DELETE, "users/$uid")
            }
            user.delete().await()
            Result.success(Unit)
        } catch (e: com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException) {
            Result.failure(
                IllegalStateException("For security, please sign out, sign back in with Google, and then delete your account.")
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun updateGroupDetails(
        group: TaskGroup,
        newName: String,
        newAccentIndex: Int
    ): Result<Unit> {
        val path = "groups/${group.id}"
        return try {
            val uid = requireUserId()
            require(group.ownerId == uid) { "Only the team creator can edit team details." }
            val cleanName = newName.trim().take(60)
            require(cleanName.isNotEmpty()) { "Team name cannot be empty." }
            db.collection("groups").document(group.id).update(
                mapOf(
                    "name" to cleanName,
                    "accentIndex" to newAccentIndex.coerceIn(0, 5),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Real-Time Streams ---

    override fun observeGroups(): Flow<List<TaskGroup>> = flow {
        val uid = requireUserId()
        val path = "groups"
        emitAll(
            db.collection(path)
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(TaskGroup::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending {
                            it.lastActivityAt?.toDate()?.time
                                ?: it.createdAt?.toDate()?.time
                                ?: 0L
                        }
                }
                .flowOn(dispatchers.default)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid != uid) {
                        emit(emptyList())
                        return@catch
                    }
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override fun observeAssignedToMe(): Flow<List<SharedTask>> = flow {
        val uid = requireUserId()
        val path = "tasks"
        emitAll(
            db.collection(path)
                .whereEqualTo("assigneeId", uid)
                .limit(250)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(SharedTask::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareBy<SharedTask> { it.deleted }
                                .thenBy {
                                    when (it.statusEnum()) {
                                        TaskStatus.PENDING -> 0
                                        TaskStatus.RESCHEDULE_PROPOSED -> 1
                                        TaskStatus.REFUSED -> 2
                                        TaskStatus.COMPLETED -> 3
                                    }
                                }
                                .thenBy { it.dueMillis() }
                        )
                }
                .flowOn(dispatchers.default)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid != uid) {
                        emit(emptyList())
                        return@catch
                    }
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override fun observeAssignedByMe(): Flow<List<SharedTask>> = flow {
        val uid = requireUserId()
        val path = "tasks"
        emitAll(
            db.collection(path)
                .whereEqualTo("assignerId", uid)
                .limit(250)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(SharedTask::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareBy<SharedTask> { it.deleted }
                                .thenBy {
                                    when (it.statusEnum()) {
                                        TaskStatus.RESCHEDULE_PROPOSED -> 0
                                        TaskStatus.PENDING -> 1
                                        TaskStatus.REFUSED -> 2
                                        TaskStatus.COMPLETED -> 3
                                    }
                                }
                                .thenByDescending { it.updatedAt?.toDate()?.time ?: 0L }
                        )
                }
                .flowOn(dispatchers.default)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid != uid) {
                        emit(emptyList())
                        return@catch
                    }
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override fun observeTaskTimeline(taskId: String): Flow<List<TaskTimelineEvent>> = flow {
        val uid = requireUserId()
        val path = "tasks/$taskId/events"
        emitAll(
            db.collection("tasks")
                .document(taskId)
                .collection("events")
                .whereArrayContains("participantUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(TaskTimelineEvent::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.toDate()?.time ?: 0L }
                }
                .flowOn(dispatchers.default)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid != uid) {
                        emit(emptyList())
                        return@catch
                    }
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override fun observeActivity(): Flow<List<ActivityEvent>> = flow {
        val uid = requireUserId()
        val path = "activity"
        emitAll(
            db.collection(path)
                .whereEqualTo("recipientUid", uid)
                .limit(150)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ActivityEvent::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .flowOn(dispatchers.default)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid != uid) {
                        emit(emptyList())
                        return@catch
                    }
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    // --- Group Operations ---

    override suspend fun createGroup(
        name: String,
        type: GroupType
    ): Result<TaskGroup> {
        var path = "groups"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(60)
            require(cleanName.isNotEmpty()) { "Group name cannot be empty." }

            val displayName = currentUserDisplayName()
            val groupRef = db.collection("groups").document()
            path = groupRef.path
            val inviteCode = generateUniqueInviteCode()
            val inviteRef = db.collection("invites").document(inviteCode)
            val createdSummary = "$displayName created $cleanName".take(160)

            val groupPayload = mapOf(
                "name" to cleanName,
                "type" to type.name,
                "maxMembers" to type.maxMembers,
                "ownerId" to uid,
                "memberUids" to listOf(uid),
                "memberNames" to mapOf(uid to displayName),
                "memberJoinedAt" to mapOf(uid to FieldValue.serverTimestamp()),
                "inviteCode" to inviteCode,
                "inviteRevoked" to false,
                "accentIndex" to 0,
                "totalTasksAssigned" to 0L,
                "totalTasksCompleted" to 0L,
                "totalTasksRefused" to 0L,
                "totalTasksDeleted" to 0L,
                "lastActivityAt" to FieldValue.serverTimestamp(),
                "lastActivitySummary" to createdSummary,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val invitePayload = mapOf(
                "inviteCode" to inviteCode,
                "groupId" to groupRef.id,
                "groupName" to cleanName,
                "groupType" to type.name,
                "maxMembers" to type.maxMembers,
                "ownerId" to uid,
                "createdAt" to FieldValue.serverTimestamp()
            )

            db.runBatch { batch ->
                batch.set(groupRef, groupPayload)
                batch.set(inviteRef, invitePayload)
            }.await()

            Result.success(
                TaskGroup(
                    id = groupRef.id,
                    name = cleanName,
                    type = type.name,
                    maxMembers = type.maxMembers.toLong(),
                    ownerId = uid,
                    memberUids = listOf(uid),
                    memberNames = mapOf(uid to displayName),
                    memberJoinedAt = mapOf(uid to Timestamp.now()),
                    inviteCode = inviteCode,
                    inviteRevoked = false,
                    lastActivitySummary = createdSummary
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun revokeInviteLink(group: TaskGroup): Result<Unit> {
        val path = "groups/${group.id}"
        return try {
            val uid = requireUserId()
            require(group.ownerId == uid) { "Only the group creator can revoke the invite code." }
            val groupRef = db.collection("groups").document(group.id)
            val inviteRef = group.inviteCode.takeIf { it.isNotBlank() }?.let { code ->
                db.collection("invites").document(code)
            }

            db.runBatch { batch ->
                batch.update(
                    groupRef,
                    mapOf(
                        "inviteRevoked" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                if (inviteRef != null) {
                    batch.delete(inviteRef)
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun regenerateInviteLink(group: TaskGroup): Result<String> {
        val path = "groups/${group.id}"
        return try {
            val uid = requireUserId()
            require(group.ownerId == uid) { "Only the group creator can generate a new invite code." }
            val newCode = generateUniqueInviteCode()
            val groupRef = db.collection("groups").document(group.id)
            val oldInviteRef = group.inviteCode.takeIf { it.isNotBlank() && !group.inviteRevoked }
                ?.let { db.collection("invites").document(it) }
            val newInviteRef = db.collection("invites").document(newCode)

            val invitePayload = mapOf(
                "inviteCode" to newCode,
                "groupId" to group.id,
                "groupName" to group.name.take(60),
                "groupType" to group.type,
                "maxMembers" to group.maxMembersInt(),
                "ownerId" to uid,
                "createdAt" to FieldValue.serverTimestamp()
            )

            db.runBatch { batch ->
                if (oldInviteRef != null && group.inviteCode != newCode) {
                    batch.delete(oldInviteRef)
                }
                batch.set(newInviteRef, invitePayload)
                batch.update(
                    groupRef,
                    mapOf(
                        "inviteCode" to newCode,
                        "inviteRevoked" to false,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(newCode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun lookupInvite(rawCodeOrLink: String): Result<GroupInvite> {
        val code = RelayFormatters.extractInviteCode(rawCodeOrLink)
        if (!code.matches(Regex("^[A-Z0-9]{6,12}$"))) {
            return Result.failure(IllegalArgumentException("Enter a valid 6-character team invite code or scan its QR badge."))
        }
        val path = "invites/$code"
        return try {
            requireUserId()
            val snapshot = db.collection("invites").document(code).get().await()
            if (!snapshot.exists()) {
                return Result.failure(IllegalArgumentException("Invite code '$code' was not found or has been revoked."))
            }
            val invite = snapshot.toObject(GroupInvite::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalStateException("Invite details could not be read."))
            Result.success(invite)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    override suspend fun joinGroupByInvite(invite: GroupInvite): Result<Unit> {
        val path = "groups/${invite.groupId}"
        return try {
            val uid = requireUserId()
            val displayName = currentUserDisplayName()
            val groupRef = db.collection("groups").document(invite.groupId)
            val summary = "$displayName joined ${invite.groupName}".take(160)

            db.runBatch { batch ->
                batch.update(
                    groupRef,
                    mapOf(
                        "memberUids" to FieldValue.arrayUnion(uid),
                        "memberNames.$uid" to displayName,
                        "memberJoinedAt.$uid" to FieldValue.serverTimestamp(),
                        "lastUsedInviteCode" to invite.inviteCode,
                        "lastActivityAt" to FieldValue.serverTimestamp(),
                        "lastActivitySummary" to summary,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                if (invite.ownerId.isNotBlank() && invite.ownerId != uid) {
                    val activityRef = db.collection("activity").document()
                    batch.set(
                        activityRef,
                        mapOf(
                            "recipientUid" to invite.ownerId,
                            "actorUid" to uid,
                            "actorName" to displayName,
                            "groupId" to invite.groupId,
                            "groupName" to invite.groupName.take(60),
                            "taskId" to invite.groupId,
                            "taskTitle" to invite.groupName.take(120),
                            "importance" to TaskImportance.MEDIUM.name,
                            "notifyImmediately" to true,
                            "eventType" to ActivityEventType.GROUP_JOINED.name,
                            "message" to "$displayName joined your ${invite.typeEnum().label} \"${invite.groupName}\"".take(240),
                            "read" to false,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            val friendly = if (e is FirebaseFirestoreException &&
                e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
            ) {
                IllegalStateException("Could not join ${invite.groupName}. This ${invite.typeEnum().label} may be full, revoked, or you are already a member.")
            } else {
                e
            }
            Result.failure(friendly)
        }
    }

    override suspend fun leaveGroup(group: TaskGroup, deleteMyTasksInGroup: Boolean): Result<Unit> {
        val path = "groups/${group.id}"
        return try {
            val uid = requireUserId()
            require(group.ownerId != uid) { "Team owners can delete the team instead of leaving it." }
            val displayName = currentUserDisplayName()
            val groupRef = db.collection("groups").document(group.id)
            val summary = "$displayName left ${group.name}".take(160)

            // Commit membership removal first so subsequent soft-delete rules see `!(uid in group.memberUids)`.
            db.runBatch { batch ->
                batch.update(
                    groupRef,
                    mapOf(
                        "memberUids" to FieldValue.arrayRemove(uid),
                        "lastActivityAt" to FieldValue.serverTimestamp(),
                        "lastActivitySummary" to summary,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                if (group.ownerId.isNotBlank() && group.ownerId != uid) {
                    val activityRef = db.collection("activity").document()
                    batch.set(
                        activityRef,
                        mapOf(
                            "recipientUid" to group.ownerId,
                            "actorUid" to uid,
                            "actorName" to displayName,
                            "groupId" to group.id,
                            "groupName" to group.name.take(60),
                            "taskId" to group.id,
                            "taskTitle" to group.name.take(120),
                            "importance" to TaskImportance.LOW.name,
                            "notifyImmediately" to true,
                            "eventType" to ActivityEventType.MEMBER_LEFT.name,
                            "message" to "$displayName left \"${group.name}\"".take(240),
                            "read" to false,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()

            if (deleteMyTasksInGroup) {
                softDeleteUserTasksInGroup(
                    groupId = group.id,
                    uid = uid,
                    actorName = displayName,
                    onlyOwnedByActor = false
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun removeMemberFromGroup(group: TaskGroup, memberUid: String): Result<Unit> {
        val path = "groups/${group.id}"
        return try {
            val uid = requireUserId()
            require(group.ownerId == uid) { "Only the team owner can remove members." }
            require(memberUid.isNotBlank() && memberUid != uid) { "Team owners cannot remove themselves. Delete the team instead." }
            require(memberUid in group.memberUids) { "That member is no longer in this team." }

            val ownerName = currentUserDisplayName()
            val targetName = group.memberDisplayName(memberUid)
            val groupRef = db.collection("groups").document(group.id)
            val summary = "$ownerName removed $targetName from ${group.name}".take(160)

            // Write the MEMBER_LEFT notification inside the same atomic batch as arrayRemove so
            // Firestore rules see the removed member in pre-batch get() and owner in getAfter().
            db.runBatch { batch ->
                batch.update(
                    groupRef,
                    mapOf(
                        "memberUids" to FieldValue.arrayRemove(memberUid),
                        "lastActivityAt" to FieldValue.serverTimestamp(),
                        "lastActivitySummary" to summary,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                val activityRef = db.collection("activity").document()
                batch.set(
                    activityRef,
                    mapOf(
                        "recipientUid" to memberUid,
                        "actorUid" to uid,
                        "actorName" to ownerName,
                        "groupId" to group.id,
                        "groupName" to group.name.take(60),
                        "taskId" to group.id,
                        "taskTitle" to group.name.take(120),
                        "importance" to TaskImportance.MEDIUM.name,
                        "notifyImmediately" to true,
                        "eventType" to ActivityEventType.MEMBER_LEFT.name,
                        "message" to "$ownerName removed you from \"${group.name}\"".take(240),
                        "read" to false,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            val friendly = if (e is FirebaseFirestoreException &&
                e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
            ) {
                IllegalStateException("Could not remove member. Deploy the updated Firestore rules to allow owner removals.")
            } else {
                e
            }
            Result.failure(friendly)
        }
    }

    override suspend fun deleteGroup(group: TaskGroup, deleteMyTasksInGroup: Boolean): Result<Unit> {
        val path = "groups/${group.id}"
        return try {
            val uid = requireUserId()
            require(group.ownerId == uid) { "Only the team creator can delete this team." }
            val displayName = currentUserDisplayName()
            val groupRef = db.collection("groups").document(group.id)
            val shouldDeleteInvite = !group.inviteRevoked && group.inviteCode.isNotBlank()
            val inviteExists = shouldDeleteInvite && runCatching {
                db.collection("invites").document(group.inviteCode).get().await().exists()
            }.getOrDefault(false)
            if (inviteExists) {
                val inviteRef = db.collection("invites").document(group.inviteCode)
                db.runBatch { batch ->
                    batch.delete(groupRef)
                    batch.delete(inviteRef)
                }.await()
            } else {
                groupRef.delete().await()
            }
            if (deleteMyTasksInGroup) {
                softDeleteUserTasksInGroup(
                    groupId = group.id,
                    uid = uid,
                    actorName = displayName,
                    onlyOwnedByActor = true
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Task Operations (Atomic Multi-Collection Batches) ---

    override suspend fun createTask(
        group: TaskGroup,
        assigneeId: String,
        title: String,
        description: String,
        importance: TaskImportance,
        category: TaskCategory,
        cadence: TaskCadence,
        dueAtMillis: Long,
        allowRefusal: Boolean,
        notifyImmediately: Boolean,
        persistentOverdueEnabled: Boolean,
        overdueIntervalMinutes: Int,
        overdueNudgeMessage: String
    ): Result<String> {
        var path = "tasks"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(120)
            require(cleanTitle.isNotEmpty()) { "Task title is required." }
            require(group.memberUids.size >= 2) { "Invite at least one other teammate to ${group.name} before assigning tasks." }
            require(assigneeId != uid) { "Select another teammate in ${group.name} to assign this task." }
            require(assigneeId in group.memberUids) { "Selected assignee must be a member of ${group.name}." }

            val assignerName = group.memberNames[uid]?.trim()?.takeIf { it.isNotEmpty() }
                ?.take(80)
                ?: currentUserDisplayName()
            val assigneeName = group.memberDisplayName(assigneeId).take(80)
            val safeInterval = overdueIntervalMinutes.coerceIn(1, 1440)
            val cleanDescription = description.trim().take(500)
            val cleanNudgeMsg = overdueNudgeMessage.trim().take(160)
            val dueTs = Timestamp(Date(dueAtMillis))

            val taskRef = db.collection("tasks").document()
            path = taskRef.path
            val timelineRef = taskRef.collection("events").document()
            val activityRef = db.collection("activity").document()
            val groupRef = db.collection("groups").document(group.id)
            val userProfile = readCurrentUserProfileOrNull(uid)

            val taskPayload = mapOf(
                "groupId" to group.id,
                "groupName" to group.name.take(60),
                "assignerId" to uid,
                "assignerName" to assignerName,
                "assigneeId" to assigneeId,
                "assigneeName" to assigneeName,
                "title" to cleanTitle,
                "description" to cleanDescription,
                "importance" to importance.name,
                "category" to category.name,
                "cadence" to cadence.name,
                "originalDueAt" to dueTs,
                "dueAt" to dueTs,
                "allowRefusal" to allowRefusal,
                "notifyImmediately" to notifyImmediately,
                "persistentOverdueEnabled" to persistentOverdueEnabled,
                "overdueIntervalMinutes" to safeInterval,
                "overdueNudgeMessage" to cleanNudgeMsg,
                "status" to TaskStatus.PENDING.name,
                "nudgeCount" to 0L,
                "rescheduleCount" to 0L,
                "reassignmentCount" to 0L,
                "deleted" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val dueLabel = RelayFormatters.formatDateTimeMillis(dueAtMillis)
            val timelinePayload = buildTimelineEventPayload(
                taskId = taskRef.id,
                groupId = group.id,
                eventType = TaskTimelineEventType.CREATED,
                actorUid = uid,
                actorName = assignerName,
                summary = "$assignerName assigned \"$cleanTitle\" to $assigneeName (due $dueLabel)",
                participantUids = listOf(uid, assigneeId),
                note = cleanDescription.ifBlank { null },
                newDueAt = dueTs,
                targetUid = assigneeId,
                targetName = assigneeName
            )

            val quietPrefix = if (notifyImmediately) "" else "[Quiet] "
            val activityPayload = mapOf(
                "recipientUid" to assigneeId,
                "actorUid" to uid,
                "actorName" to assignerName,
                "groupId" to group.id,
                "groupName" to group.name.take(60),
                "taskId" to taskRef.id,
                "taskTitle" to cleanTitle,
                "importance" to importance.name,
                "notifyImmediately" to notifyImmediately,
                "eventType" to ActivityEventType.TASK_ASSIGNED.name,
                "message" to "$quietPrefix$assignerName assigned \"$cleanTitle\" (${importance.label}) • Due $dueLabel".take(240),
                "read" to false,
                "createdAt" to FieldValue.serverTimestamp()
            )

            val groupPulse = "$assignerName assigned \"$cleanTitle\" to $assigneeName".take(160)

            db.runBatch { batch ->
                batch.set(taskRef, taskPayload)
                batch.set(timelineRef, timelinePayload)
                batch.set(activityRef, activityPayload)
                batch.update(
                    groupRef,
                    mapOf(
                        "totalTasksAssigned" to FieldValue.increment(1L),
                        "lastActivityAt" to FieldValue.serverTimestamp(),
                        "lastActivitySummary" to groupPulse,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                if (userProfile != null) {
                    batch.update(
                        db.collection("users").document(uid),
                        mapOf(
                            "totalTasksSent" to FieldValue.increment(1L),
                            "lastActiveAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()

            Result.success(taskRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun editTask(
        task: SharedTask,
        group: TaskGroup,
        assigneeId: String,
        title: String,
        description: String,
        importance: TaskImportance,
        category: TaskCategory,
        cadence: TaskCadence,
        dueAtMillis: Long,
        allowRefusal: Boolean,
        notifyImmediately: Boolean,
        persistentOverdueEnabled: Boolean,
        overdueIntervalMinutes: Int,
        overdueNudgeMessage: String
    ): Result<Unit> {
        val path = "tasks/${task.id}"
        return try {
            val uid = requireUserId()
            require(task.assignerId == uid) { "Only the task assigner can edit this task." }
            val currentStatus = task.statusEnum()
            require(currentStatus != TaskStatus.COMPLETED && currentStatus != TaskStatus.REFUSED) {
                if (currentStatus == TaskStatus.REFUSED) {
                    "Refused tasks cannot be edited — reassign to a teammate instead."
                } else {
                    "Completed tasks cannot be edited."
                }
            }
            val cleanTitle = title.trim().take(120)
            require(cleanTitle.isNotEmpty()) { "Task title is required." }
            require(group.memberUids.size >= 2) { "Invite another teammate to ${group.name} first." }
            require(assigneeId != uid && assigneeId in group.memberUids) { "Assignee must belong to ${group.name}." }

            val actorName = currentUserDisplayName()
            val assigneeName = group.memberDisplayName(assigneeId).take(80)
            val safeInterval = overdueIntervalMinutes.coerceIn(1, 1440)
            val cleanDescription = description.trim().take(500)
            val cleanNudgeMsg = overdueNudgeMessage.trim().take(160)
            val dueTs = Timestamp(Date(dueAtMillis))
            val dueLabel = RelayFormatters.formatDateTimeMillis(dueAtMillis)
            val assigneeChanged = assigneeId != task.assigneeId

            val taskRef = db.collection("tasks").document(task.id)
            val groupRef = db.collection("groups").document(group.id)
            val userProfile = readCurrentUserProfileOrNull(uid)

            val dueChanged = task.dueMillis() != dueAtMillis
            val taskUpdate = mutableMapOf<String, Any?>(
                "title" to cleanTitle,
                "description" to cleanDescription,
                "importance" to importance.name,
                "category" to category.name,
                "cadence" to cadence.name,
                "dueAt" to dueTs,
                "allowRefusal" to allowRefusal,
                "notifyImmediately" to notifyImmediately,
                "persistentOverdueEnabled" to persistentOverdueEnabled,
                "overdueIntervalMinutes" to safeInterval,
                "overdueNudgeMessage" to cleanNudgeMsg,
                "assigneeId" to assigneeId,
                "assigneeName" to assigneeName,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            // Preserve pending reschedule proposals on typo/description edits
            if (assigneeChanged || dueChanged) {
                taskUpdate["status"] = TaskStatus.PENDING.name
                taskUpdate["refusalReason"] = null
                taskUpdate["refusedAt"] = null
                taskUpdate["proposedDueAt"] = null
                taskUpdate["proposedReason"] = null
            }
            if (assigneeChanged) {
                taskUpdate["firstOpenedAt"] = null
                taskUpdate["reassignedAt"] = FieldValue.serverTimestamp()
                taskUpdate["reassignmentCount"] = FieldValue.increment(1L)
            }

            val groupPulse = if (assigneeChanged) {
                "$actorName reassigned \"$cleanTitle\" to $assigneeName".take(160)
            } else {
                "$actorName updated \"$cleanTitle\"".take(160)
            }

            val timelineRef = taskRef.collection("events").document()
            val activityRef = db.collection("activity").document()
            val timelineType = if (assigneeChanged) TaskTimelineEventType.REASSIGNED else TaskTimelineEventType.EDITED
            val activityType = if (assigneeChanged) ActivityEventType.TASK_REASSIGNED else ActivityEventType.TASK_EDITED
            val summary = if (assigneeChanged) {
                "$actorName edited & reassigned \"$cleanTitle\" to $assigneeName (due $dueLabel)"
            } else {
                "$actorName updated \"$cleanTitle\" (due $dueLabel)"
            }
            val timelinePayload = buildTimelineEventPayload(
                taskId = task.id,
                groupId = group.id,
                eventType = timelineType,
                actorUid = uid,
                actorName = actorName,
                summary = summary,
                participantUids = listOf(uid, task.assigneeId, assigneeId),
                note = cleanDescription.ifBlank { null },
                previousDueAt = task.dueAt,
                newDueAt = dueTs,
                targetUid = assigneeId,
                targetName = assigneeName
            )
            val activityPayload = mapOf(
                "recipientUid" to assigneeId,
                "actorUid" to uid,
                "actorName" to actorName,
                "groupId" to group.id,
                "groupName" to group.name.take(60),
                "taskId" to task.id,
                "taskTitle" to cleanTitle,
                "importance" to importance.name,
                "notifyImmediately" to notifyImmediately,
                "eventType" to activityType.name,
                "message" to "$actorName updated \"$cleanTitle\" • Due $dueLabel".take(240),
                "read" to false,
                "createdAt" to FieldValue.serverTimestamp()
            )

            db.runBatch { batch ->
                batch.update(taskRef, taskUpdate)
                batch.set(timelineRef, timelinePayload)
                batch.set(activityRef, activityPayload)
                if (assigneeChanged && task.assigneeId.isNotBlank() && task.assigneeId != uid && task.assigneeId in group.memberUids) {
                    val prevActivityRef = db.collection("activity").document()
                    batch.set(
                        prevActivityRef,
                        mapOf(
                            "recipientUid" to task.assigneeId,
                            "actorUid" to uid,
                            "actorName" to actorName,
                            "groupId" to group.id,
                            "groupName" to group.name.take(60),
                            "taskId" to task.id,
                            "taskTitle" to cleanTitle,
                            "importance" to importance.name,
                            "notifyImmediately" to notifyImmediately,
                            "eventType" to ActivityEventType.TASK_REASSIGNED.name,
                            "message" to "$actorName reassigned \"$cleanTitle\" to $assigneeName".take(240),
                            "read" to false,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.update(
                    groupRef,
                    mapOf(
                        "lastActivityAt" to FieldValue.serverTimestamp(),
                        "lastActivitySummary" to groupPulse,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                if (userProfile != null) {
                    batch.update(
                        db.collection("users").document(uid),
                        mapOf(
                            "lastActiveAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun markTaskOpened(task: SharedTask): Result<Unit> {
        val path = "tasks/${task.id}"
        return try {
            val uid = requireUserId()
            if (task.id.isBlank() ||
                task.deleted ||
                task.assigneeId != uid ||
                task.firstOpenedAt != null ||
                (task.statusEnum() != TaskStatus.PENDING && task.statusEnum() != TaskStatus.RESCHEDULE_PROPOSED)
            ) {
                return Result.success(Unit)
            }

            val actorName = currentUserDisplayName()
            val taskRef = db.collection("tasks").document(task.id)
            val timelineRef = taskRef.collection("events").document()
            val timelinePayload = buildTimelineEventPayload(
                taskId = task.id,
                groupId = task.groupId,
                eventType = TaskTimelineEventType.OPENED,
                actorUid = uid,
                actorName = actorName,
                summary = "$actorName opened task details",
                participantUids = listOf(task.assignerId, task.assigneeId)
            )

            db.runBatch { batch ->
                batch.update(
                    taskRef,
                    mapOf(
                        "firstOpenedAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(timelineRef, timelinePayload)
            }.await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun completeTask(task: SharedTask): Result<Unit> {
        val path = "tasks/${task.id}"
        return try {
            val uid = requireUserId()
            require(task.id.isNotBlank()) { "Invalid task ID" }
            val actorName = currentUserDisplayName()
            val nowMillis = System.currentTimeMillis()
            val nowTimeLabel = RelayFormatters.formatDateTimeMillis(nowMillis)
            val deltaMinutes = computeCompletionDeltaMinutes(task, nowMillis)
            val isFirstResponse = task.responseTimeMinutes == null
            val responseMinutes = task.responseTimeMinutes ?: computeResponseMinutes(task, nowMillis)
            val deltaLabel = RelayFormatters.formatDeltaMinutes(deltaMinutes)

            val taskRef = db.collection("tasks").document(task.id)
            val timelineRef = taskRef.collection("events").document()
            val groupMembers = readActiveGroupMemberUids(task.groupId)
            val isGroupActiveForActor = uid in groupMembers
            val canNotifyAssigner = isGroupActiveForActor && task.assignerId in groupMembers
            val userProfile = readCurrentUserProfileOrNull(uid)
            val (nextStreak, nextBest) = computeNextStreak(userProfile, nowMillis)

            val timelinePayload = buildTimelineEventPayload(
                taskId = task.id,
                groupId = task.groupId,
                eventType = TaskTimelineEventType.COMPLETED,
                actorUid = uid,
                actorName = actorName,
                summary = "$actorName completed \"${task.title}\" ($deltaLabel)",
                participantUids = listOf(task.assignerId, task.assigneeId)
            )

            val groupPulse = "$actorName completed \"${task.title}\"".take(160)

            db.runBatch { batch ->
                batch.update(
                    taskRef,
                    mapOf(
                        "status" to TaskStatus.COMPLETED.name,
                        "completedAt" to FieldValue.serverTimestamp(),
                        "completionDeltaMinutes" to deltaMinutes,
                        "responseTimeMinutes" to responseMinutes,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(timelineRef, timelinePayload)

                if (canNotifyAssigner) {
                    val activityRef = db.collection("activity").document()
                    batch.set(
                        activityRef,
                        mapOf(
                            "recipientUid" to task.assignerId,
                            "actorUid" to uid,
                            "actorName" to actorName,
                            "groupId" to task.groupId,
                            "groupName" to task.groupName.take(60),
                            "taskId" to task.id,
                            "taskTitle" to task.title.take(120),
                            "importance" to task.importanceEnum().name,
                            "notifyImmediately" to true,
                            "eventType" to ActivityEventType.TASK_COMPLETED.name,
                            "message" to "$actorName completed \"${task.title}\" at $nowTimeLabel ($deltaLabel)".take(240),
                            "read" to false,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                if (isGroupActiveForActor) {
                    batch.update(
                        db.collection("groups").document(task.groupId),
                        mapOf(
                            "totalTasksCompleted" to FieldValue.increment(1L),
                            "lastActivityAt" to FieldValue.serverTimestamp(),
                            "lastActivitySummary" to groupPulse,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                if (userProfile != null) {
                    val userUpdate = mutableMapOf<String, Any>(
                        "totalTasksCompleted" to FieldValue.increment(1L),
                        "currentStreak" to nextStreak,
                        "bestStreak" to nextBest,
                        "lastCompletedAt" to FieldValue.serverTimestamp(),
                        "lastActiveAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if (deltaMinutes >= 0L) {
                        userUpdate["onTimeCompletedCount"] = FieldValue.increment(1L)
                    }
                    if (isFirstResponse) {
                        userUpdate["totalResponseTimeMinutes"] = FieldValue.increment(responseMinutes)
                        userUpdate["responseCount"] = FieldValue.increment(1L)
                    }
                    batch.update(db.collection("users").document(uid), userUpdate)
                }
            }.await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun refuseTask(task: SharedTask, reason: String): Result<Unit> {
        val path = "tasks/${task.id}"
        return try {
            val uid = requireUserId()
            require(task.allowRefusal) { "The assigner locked refusal for this task." }
            val actorName = currentUserDisplayName()
            val cleanReason = reason.trim().take(240)
            val nowMillis = System.currentTimeMillis()
            val isFirstResponse = task.responseTimeMinutes == null
            val responseMinutes = task.responseTimeMinutes ?: computeResponseMinutes(task, nowMillis)

            val taskRef = db.collection("tasks").document(task.id)
            val timelineRef = taskRef.collection("events").document()
            val groupMembers = readActiveGroupMemberUids(task.groupId)
            val isGroupActiveForActor = uid in groupMembers
            val canNotifyAssigner = isGroupActiveForActor && task.assignerId in groupMembers
            val userProfile = readCurrentUserProfileOrNull(uid)

            val timelinePayload = buildTimelineEventPayload(
                taskId = task.id,
                groupId = task.groupId,
                eventType = TaskTimelineEventType.REFUSED,
                actorUid = uid,
                actorName = actorName,
                summary = "$actorName refused \"${task.title}\"",
                participantUids = listOf(task.assignerId, task.assigneeId),
                note = cleanReason.ifBlank { null }
            )

            val detail = if (cleanReason.isNotEmpty()) " Reason: $cleanReason" else ""
            val groupPulse = "$actorName refused \"${task.title}\"".take(160)

            db.runBatch { batch ->
                batch.update(
                    taskRef,
                    mapOf(
                        "status" to TaskStatus.REFUSED.name,
                        "refusedAt" to FieldValue.serverTimestamp(),
                        "refusalReason" to cleanReason,
                        "responseTimeMinutes" to responseMinutes,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(timelineRef, timelinePayload)

                if (canNotifyAssigner) {
                    val activityRef = db.collection("activity").document()
                    batch.set(
                        activityRef,
                        mapOf(
                            "recipientUid" to task.assignerId,
                            "actorUid" to uid,
                            "actorName" to actorName,
                            "groupId" to task.groupId,
                            "groupName" to task.groupName.take(60),
                            "taskId" to task.id,
                            "taskTitle" to task.title.take(120),
                            "importance" to task.importanceEnum().name,
                            "notifyImmediately" to true,
                            "eventType" to ActivityEventType.TASK_REFUSED.name,
                            "message" to "$actorName refused \"${task.title}\".$detail".take(240),
                            "read" to false,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                if (isGroupActiveForActor) {
                    batch.update(
                        db.collection("groups").document(task.groupId),
                        mapOf(
                            "totalTasksRefused" to FieldValue.increment(1L),
                            "lastActivityAt" to FieldValue.serverTimestamp(),
                            "lastActivitySummary" to groupPulse,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                if (userProfile != null) {
                    val userUpdate = mutableMapOf<String, Any>(
                        "totalTasksRefused" to FieldValue.increment(1L),
                        "lastActiveAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if (isFirstResponse) {
                        userUpdate["totalResponseTimeMinutes"] = FieldValue.increment(responseMinutes)
                        userUpdate["responseCount"] = FieldValue.increment(1L)
                    }
                    batch.update(db.collection("users").document(uid), userUpdate)
                }
            }.await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun proposeNewDueTime(
        task: SharedTask,
        proposedDueAtMillis: Long,
        reason: String
    ): Result<Unit> {
        val path = "tasks/${task.id}"
        return try {
            val uid = requireUserId()
            require(task.allowRefusal) { "Reschedule proposals are disabled on this task." }
            val actorName = currentUserDisplayName()
            val cleanReason = reason.trim().take(240)
            val proposedTs = Timestamp(Date(proposedDueAtMillis))
            val proposedLabel = RelayFormatters.formatDateTimeMillis(proposedDueAtMillis)
            val nowMillis = System.currentTimeMillis()
            val isFirstResponse = task.responseTimeMinutes == null
            val responseMinutes = task.responseTimeMinutes ?: computeResponseMinutes(task, nowMillis)

            val taskRef = db.collection("tasks").document(task.id)
            val freshTaskSnap = taskRef.get().await()
            val freshTask = freshTaskSnap.toObject(
                SharedTask::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: task
            val eventsSnap = taskRef.collection("events")
                .whereArrayContains("participantUids", uid)
                .get()
                .await()
            val timelineEvents = eventsSnap.toObjects(
                TaskTimelineEvent::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ).sortedBy { it.createdAt?.toDate()?.time ?: 0L }
            if (TaskAccessPolicy.hasReachedExtensionLimit(freshTask, timelineEvents)) {
                return Result.failure(
                    IllegalStateException(
                        "You can't request more time after asking twice when ${task.assignerName} kept the original deadline."
                    )
                )
            }
            val timelineRef = taskRef.collection("events").document()
            val groupMembers = readActiveGroupMemberUids(task.groupId)
            val isGroupActiveForActor = uid in groupMembers
            val canNotifyAssigner = isGroupActiveForActor && task.assignerId in groupMembers
            val userProfile = readCurrentUserProfileOrNull(uid)

            val timelinePayload = buildTimelineEventPayload(
                taskId = task.id,
                groupId = task.groupId,
                eventType = TaskTimelineEventType.RESCHEDULE_PROPOSED,
                actorUid = uid,
                actorName = actorName,
                summary = "$actorName suggested moving due time to $proposedLabel",
                participantUids = listOf(task.assignerId, task.assigneeId),
                note = cleanReason.ifBlank { null },
                previousDueAt = task.dueAt,
                newDueAt = proposedTs
            )

            val noteSuffix = if (cleanReason.isNotEmpty()) " — $cleanReason" else ""
            val groupPulse = "$actorName suggested a new time for \"${task.title}\"".take(160)

            db.runBatch { batch ->
                batch.update(
                    taskRef,
                    mapOf(
                        "status" to TaskStatus.RESCHEDULE_PROPOSED.name,
                        "proposedDueAt" to proposedTs,
                        "proposedReason" to cleanReason,
                        "lastRescheduleProposedAt" to FieldValue.serverTimestamp(),
                        "rescheduleCount" to FieldValue.increment(1L),
                        "responseTimeMinutes" to responseMinutes,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(timelineRef, timelinePayload)

                if (canNotifyAssigner) {
                    val activityRef = db.collection("activity").document()
                    batch.set(
                        activityRef,
                        mapOf(
                            "recipientUid" to task.assignerId,
                            "actorUid" to uid,
                            "actorName" to actorName,
                            "groupId" to task.groupId,
                            "groupName" to task.groupName.take(60),
                            "taskId" to task.id,
                            "taskTitle" to task.title.take(120),
                            "importance" to task.importanceEnum().name,
                            "notifyImmediately" to true,
                            "eventType" to ActivityEventType.RESCHEDULE_PROPOSED.name,
                            "message" to "$actorName suggested $proposedLabel for \"${task.title}\"$noteSuffix".take(240),
                            "read" to false,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                if (isGroupActiveForActor) {
                    batch.update(
                        db.collection("groups").document(task.groupId),
                        mapOf(
                            "lastActivityAt" to FieldValue.serverTimestamp(),
                            "lastActivitySummary" to groupPulse,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                if (userProfile != null) {
                    val userUpdate = mutableMapOf<String, Any>(
                        "lastActiveAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if (isFirstResponse) {
                        userUpdate["totalResponseTimeMinutes"] = FieldValue.increment(responseMinutes)
                        userUpdate["responseCount"] = FieldValue.increment(1L)
                    }
                    batch.update(db.collection("users").document(uid), userUpdate)
                }
            }.await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun respondToReschedule(task: SharedTask, approve: Boolean): Result<Unit> {
        val path = "tasks/${task.id}"
        return try {
            val uid = requireUserId()
            val actorName = currentUserDisplayName()
            val targetDue = if (approve && task.proposedDueAt != null) task.proposedDueAt else task.dueAt
            require(targetDue != null) { "Missing due timestamp" }

            val taskRef = db.collection("tasks").document(task.id)
            val timelineRef = taskRef.collection("events").document()
            val groupMembers = readActiveGroupMemberUids(task.groupId)
            val isGroupActiveForActor = uid in groupMembers
            val canNotifyAssignee = isGroupActiveForActor && task.assigneeId in groupMembers
            val userProfile = readCurrentUserProfileOrNull(uid)

            val eventType = if (approve) ActivityEventType.RESCHEDULE_APPROVED else ActivityEventType.RESCHEDULE_DECLINED
            val timelineType = if (approve) TaskTimelineEventType.RESCHEDULE_APPROVED else TaskTimelineEventType.RESCHEDULE_DECLINED
            val targetDueStr = RelayFormatters.formatDateTime(targetDue)
            val msg = if (approve) {
                "$actorName approved the new due time ($targetDueStr) for \"${task.title}\""
            } else {
                "$actorName kept the original due time (${RelayFormatters.formatDateTime(task.dueAt)}) for \"${task.title}\""
            }
            val groupPulse = if (approve) {
                "$actorName approved new due time for \"${task.title}\"".take(160)
            } else {
                "$actorName kept original time for \"${task.title}\"".take(160)
            }

            val timelinePayload = buildTimelineEventPayload(
                taskId = task.id,
                groupId = task.groupId,
                eventType = timelineType,
                actorUid = uid,
                actorName = actorName,
                summary = if (approve) "$actorName approved due time $targetDueStr" else "$actorName kept due time ${RelayFormatters.formatDateTime(task.dueAt)}",
                participantUids = listOf(task.assignerId, task.assigneeId),
                previousDueAt = task.dueAt,
                newDueAt = targetDue
            )

            db.runBatch { batch ->
                batch.update(
                    taskRef,
                    mapOf(
                        "status" to TaskStatus.PENDING.name,
                        "dueAt" to targetDue,
                        "proposedDueAt" to null,
                        "proposedReason" to null,
                        "lastRescheduleResolvedAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(timelineRef, timelinePayload)

                if (canNotifyAssignee) {
                    val activityRef = db.collection("activity").document()
                    batch.set(
                        activityRef,
                        mapOf(
                            "recipientUid" to task.assigneeId,
                            "actorUid" to uid,
                            "actorName" to actorName,
                            "groupId" to task.groupId,
                            "groupName" to task.groupName.take(60),
                            "taskId" to task.id,
                            "taskTitle" to task.title.take(120),
                            "importance" to task.importanceEnum().name,
                            "notifyImmediately" to true,
                            "eventType" to eventType.name,
                            "message" to msg.take(240),
                            "read" to false,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                if (isGroupActiveForActor) {
                    batch.update(
                        db.collection("groups").document(task.groupId),
                        mapOf(
                            "lastActivityAt" to FieldValue.serverTimestamp(),
                            "lastActivitySummary" to groupPulse,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                if (userProfile != null) {
                    batch.update(
                        db.collection("users").document(uid),
                        mapOf(
                            "lastActiveAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun sendManualNudge(task: SharedTask): Result<Unit> {
        val path = "tasks/${task.id}"
        return try {
            val uid = requireUserId()
            require(task.assignerId == uid) { "Only the task assigner can send manual nudges." }
            val status = task.statusEnum()
            require(status == TaskStatus.PENDING || status == TaskStatus.RESCHEDULE_PROPOSED) {
                "Nudges are disabled once a task has been completed or refused."
            }
            val actorName = currentUserDisplayName()
            val taskRef = db.collection("tasks").document(task.id)
            val freshSnap = taskRef.get().await()
            val lastNudgeMillis = (freshSnap.getTimestamp("lastNudgeAt") ?: task.lastNudgeAt)
                ?.toDate()?.time ?: 0L
            if (lastNudgeMillis > 0L) {
                val elapsed = System.currentTimeMillis() - lastNudgeMillis
                if (elapsed < TaskAccessPolicy.NUDGE_COOLDOWN_MS) {
                    val secsLeft = if (elapsed < 0L) {
                        (TaskAccessPolicy.NUDGE_COOLDOWN_MS / 1000L)
                    } else {
                        ((TaskAccessPolicy.NUDGE_COOLDOWN_MS - elapsed + 999L) / 1000L).coerceAtLeast(1L)
                    }
                    return Result.failure(
                        IllegalStateException("Please wait ${secsLeft}s before sending another nudge.")
                    )
                }
            }
            val timelineRef = taskRef.collection("events").document()
            val groupMembers = readActiveGroupMemberUids(task.groupId)
            val isGroupActiveForActor = uid in groupMembers
            val canNotifyAssignee = isGroupActiveForActor && task.assigneeId in groupMembers
            val userProfile = readCurrentUserProfileOrNull(uid)

            val customNote = task.overdueNudgeMessage.takeIf { it.isNotBlank() }
                ?: "Friendly reminder — this task is waiting on you!"
            val freshNudgeCount = freshSnap.getLong("nudgeCount") ?: task.nudgeCount
            val nextNudgeNumber = freshNudgeCount + 1L

            val timelinePayload = buildTimelineEventPayload(
                taskId = task.id,
                groupId = task.groupId,
                eventType = TaskTimelineEventType.NUDGED,
                actorUid = uid,
                actorName = actorName,
                summary = "$actorName sent nudge #$nextNudgeNumber",
                participantUids = listOf(task.assignerId, task.assigneeId),
                note = customNote
            )

            val groupPulse = "$actorName nudged ${task.assigneeName} on \"${task.title}\"".take(160)

            db.runBatch { batch ->
                batch.update(
                    taskRef,
                    mapOf(
                        "lastNudgeAt" to FieldValue.serverTimestamp(),
                        "nudgeCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(timelineRef, timelinePayload)

                if (canNotifyAssignee) {
                    val activityRef = db.collection("activity").document()
                    batch.set(
                        activityRef,
                        mapOf(
                            "recipientUid" to task.assigneeId,
                            "actorUid" to uid,
                            "actorName" to actorName,
                            "groupId" to task.groupId,
                            "groupName" to task.groupName.take(60),
                            "taskId" to task.id,
                            "taskTitle" to task.title.take(120),
                            "importance" to task.importanceEnum().name,
                            "notifyImmediately" to true,
                            "eventType" to ActivityEventType.MANUAL_NUDGE.name,
                            "message" to "$actorName nudged you on \"${task.title}\": $customNote".take(240),
                            "read" to false,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                if (isGroupActiveForActor) {
                    batch.update(
                        db.collection("groups").document(task.groupId),
                        mapOf(
                            "lastActivityAt" to FieldValue.serverTimestamp(),
                            "lastActivitySummary" to groupPulse,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                if (userProfile != null) {
                    batch.update(
                        db.collection("users").document(uid),
                        mapOf(
                            "lastActiveAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun reassignTask(
        task: SharedTask,
        group: TaskGroup,
        newAssigneeId: String,
        newDueAtMillis: Long
    ): Result<Unit> {
        val path = "tasks/${task.id}"
        return try {
            val uid = requireUserId()
            require(group.memberUids.size >= 2) { "Invite another teammate to ${group.name} before reassigning." }
            require(newAssigneeId != uid) { "Select another teammate to reassign this task." }
            require(newAssigneeId in group.memberUids) { "Assignee must belong to ${group.name}." }
            val actorName = currentUserDisplayName()
            val newAssigneeName = group.memberDisplayName(newAssigneeId).take(80)
            val dueTs = Timestamp(Date(newDueAtMillis))
            val dueLabel = RelayFormatters.formatDateTimeMillis(newDueAtMillis)

            val taskRef = db.collection("tasks").document(task.id)
            val timelineRef = taskRef.collection("events").document()
            val activityRef = db.collection("activity").document()
            val groupRef = db.collection("groups").document(group.id)
            val userProfile = readCurrentUserProfileOrNull(uid)

            val timelinePayload = buildTimelineEventPayload(
                taskId = task.id,
                groupId = group.id,
                eventType = TaskTimelineEventType.REASSIGNED,
                actorUid = uid,
                actorName = actorName,
                summary = "$actorName reassigned \"${task.title}\" to $newAssigneeName (due $dueLabel)",
                participantUids = listOf(uid, task.assigneeId, newAssigneeId),
                previousDueAt = task.dueAt,
                newDueAt = dueTs,
                targetUid = newAssigneeId,
                targetName = newAssigneeName
            )

            val activityPayload = mapOf(
                "recipientUid" to newAssigneeId,
                "actorUid" to uid,
                "actorName" to actorName,
                "groupId" to group.id,
                "groupName" to group.name.take(60),
                "taskId" to task.id,
                "taskTitle" to task.title.take(120),
                "importance" to task.importanceEnum().name,
                "notifyImmediately" to true,
                "eventType" to ActivityEventType.TASK_REASSIGNED.name,
                "message" to "$actorName reassigned \"${task.title}\" to you • Due $dueLabel".take(240),
                "read" to false,
                "createdAt" to FieldValue.serverTimestamp()
            )

            val groupPulse = "$actorName reassigned \"${task.title}\" to $newAssigneeName".take(160)

            db.runBatch { batch ->
                batch.update(
                    taskRef,
                    mapOf(
                        "assigneeId" to newAssigneeId,
                        "assigneeName" to newAssigneeName,
                        "dueAt" to dueTs,
                        "status" to TaskStatus.PENDING.name,
                        "firstOpenedAt" to null,
                        "refusalReason" to null,
                        "refusedAt" to null,
                        "proposedDueAt" to null,
                        "proposedReason" to null,
                        "reassignedAt" to FieldValue.serverTimestamp(),
                        "reassignmentCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(timelineRef, timelinePayload)
                batch.set(activityRef, activityPayload)
                if (task.assigneeId.isNotBlank() &&
                    task.assigneeId != newAssigneeId &&
                    task.assigneeId != uid &&
                    task.assigneeId in group.memberUids
                ) {
                    val prevActivityRef = db.collection("activity").document()
                    batch.set(
                        prevActivityRef,
                        mapOf(
                            "recipientUid" to task.assigneeId,
                            "actorUid" to uid,
                            "actorName" to actorName,
                            "groupId" to group.id,
                            "groupName" to group.name.take(60),
                            "taskId" to task.id,
                            "taskTitle" to task.title.take(120),
                            "importance" to task.importanceEnum().name,
                            "notifyImmediately" to true,
                            "eventType" to ActivityEventType.TASK_REASSIGNED.name,
                            "message" to "$actorName reassigned \"${task.title}\" to $newAssigneeName".take(240),
                            "read" to false,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.update(
                    groupRef,
                    mapOf(
                        "lastActivityAt" to FieldValue.serverTimestamp(),
                        "lastActivitySummary" to groupPulse,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                if (userProfile != null) {
                    batch.update(
                        db.collection("users").document(uid),
                        mapOf(
                            "lastActiveAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteTask(task: SharedTask): Result<Unit> {
        val path = "tasks/${task.id}"
        return try {
            val uid = requireUserId()
            require(task.id.isNotBlank()) { "Invalid task ID" }
            if (task.deleted) return Result.success(Unit)

            val actorName = currentUserDisplayName()
            val taskRef = db.collection("tasks").document(task.id)
            val timelineRef = taskRef.collection("events").document()
            val groupMembers = readActiveGroupMemberUids(task.groupId)
            val isGroupActiveForActor = uid in groupMembers
            val shouldNotifyAssignee = uid == task.assignerId &&
                task.assigneeId.isNotBlank() &&
                task.assigneeId != uid &&
                isGroupActiveForActor &&
                task.assigneeId in groupMembers
            val userProfile = readCurrentUserProfileOrNull(uid)

            val timelinePayload = buildTimelineEventPayload(
                taskId = task.id,
                groupId = task.groupId,
                eventType = TaskTimelineEventType.SOFT_DELETED,
                actorUid = uid,
                actorName = actorName,
                summary = "$actorName archived & deleted \"${task.title}\"",
                participantUids = listOf(task.assignerId, task.assigneeId)
            )

            val groupPulse = "$actorName deleted \"${task.title}\"".take(160)

            db.runBatch { batch ->
                batch.update(
                    taskRef,
                    mapOf(
                        "deleted" to true,
                        "deletedAt" to FieldValue.serverTimestamp(),
                        "deletedByUid" to uid,
                        "deletedByName" to actorName,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(timelineRef, timelinePayload)

                if (shouldNotifyAssignee) {
                    val activityRef = db.collection("activity").document()
                    batch.set(
                        activityRef,
                        mapOf(
                            "recipientUid" to task.assigneeId,
                            "actorUid" to uid,
                            "actorName" to actorName,
                            "groupId" to task.groupId,
                            "groupName" to task.groupName.take(60),
                            "taskId" to task.id,
                            "taskTitle" to task.title.take(120),
                            "importance" to task.importanceEnum().name,
                            "notifyImmediately" to true,
                            "eventType" to ActivityEventType.TASK_DELETED.name,
                            "message" to "$actorName deleted task \"${task.title}\"".take(240),
                            "read" to false,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                if (isGroupActiveForActor) {
                    batch.update(
                        db.collection("groups").document(task.groupId),
                        mapOf(
                            "totalTasksDeleted" to FieldValue.increment(1L),
                            "lastActivityAt" to FieldValue.serverTimestamp(),
                            "lastActivitySummary" to groupPulse,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                if (userProfile != null) {
                    batch.update(
                        db.collection("users").document(uid),
                        mapOf(
                            "lastActiveAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun markActivityRead(eventId: String): Result<Unit> {
        val path = "activity/$eventId"
        return try {
            requireUserId()
            db.collection("activity").document(eventId).update(
                mapOf(
                    "read" to true,
                    "readAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun markAllActivityRead(events: List<ActivityEvent>): Result<Unit> {
        val unread = events.filter { !it.read && it.id.isNotBlank() }
        if (unread.isEmpty()) return Result.success(Unit)
        return try {
            requireUserId()
            unread.chunked(400).forEach { chunk ->
                db.runBatch { batch ->
                    chunk.forEach { event ->
                        batch.update(
                            db.collection("activity").document(event.id),
                            mapOf(
                                "read" to true,
                                "readAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }.await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "activity")
            Result.failure(e)
        }
    }

    override suspend fun deleteActivityEvent(eventId: String): Result<Unit> {
        val path = "activity/$eventId"
        return try {
            requireUserId()
            db.collection("activity").document(eventId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override suspend fun clearAllActivity(events: List<ActivityEvent>): Result<Unit> {
        val deletable = events.filter { it.id.isNotBlank() }
        if (deletable.isEmpty()) return Result.success(Unit)
        return try {
            requireUserId()
            deletable.chunked(400).forEach { chunk ->
                db.runBatch { batch ->
                    chunk.forEach { event ->
                        batch.delete(db.collection("activity").document(event.id))
                    }
                }.await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "activity")
            Result.failure(e)
        }
    }

    override suspend fun fetchUnreadActivitySnapshot(): Result<List<ActivityEvent>> {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) return Result.success(emptyList())
        return try {
            val snap = db.collection("activity")
                .whereEqualTo("recipientUid", uid)
                .limit(150)
                .get()
                .await()
            val unread = snap.toObjects(ActivityEvent::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .filter { !it.read }
            Result.success(unread)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "activity")
            Result.failure(e)
        }
    }

    override suspend fun fetchAssignedTasksSnapshot(): Result<List<SharedTask>> {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) return Result.success(emptyList())
        return try {
            val snap = db.collection("tasks")
                .whereEqualTo("assigneeId", uid)
                .limit(250)
                .get()
                .await()
            val tasks = snap.toObjects(SharedTask::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .filter { !it.deleted }
            Result.success(tasks)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "tasks")
            Result.failure(e)
        }
    }

    companion object {
        private const val TAG = "RelayDoRepo"
    }
}
