package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.model.ActivityEvent
import com.example.data.model.ActivityEventType
import com.example.data.model.GroupInvite
import com.example.data.model.GroupType
import com.example.data.model.RelayFormatters
import com.example.data.model.SharedTask
import com.example.data.model.TaskCadence
import com.example.data.model.TaskCategory
import com.example.data.model.TaskGroup
import com.example.data.model.TaskImportance
import com.example.data.model.TaskStatus
import com.example.domain.repository.TaskBoardRepository
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.security.SecureRandom
import java.util.Date

class RelayDoRepository(private val db: FirebaseFirestore) : TaskBoardRepository {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth
    private val secureRandom = SecureRandom()
    private val inviteAlphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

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

    // --- User Profile Sync ---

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
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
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

    override fun observeAssignedToMe(): Flow<List<SharedTask>> = flow {
        val uid = requireUserId()
        val path = "tasks"
        emitAll(
            db.collection(path)
                .whereEqualTo("assigneeId", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(SharedTask::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareBy<SharedTask> {
                                when (it.statusEnum()) {
                                    TaskStatus.PENDING -> 0
                                    TaskStatus.RESCHEDULE_PROPOSED -> 1
                                    TaskStatus.REFUSED -> 2
                                    TaskStatus.COMPLETED -> 3
                                }
                            }.thenBy { it.dueMillis() }
                        )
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

    override fun observeAssignedByMe(): Flow<List<SharedTask>> = flow {
        val uid = requireUserId()
        val path = "tasks"
        emitAll(
            db.collection(path)
                .whereEqualTo("assignerId", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(SharedTask::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareBy<SharedTask> {
                                when (it.statusEnum()) {
                                    TaskStatus.RESCHEDULE_PROPOSED -> 0
                                    TaskStatus.PENDING -> 1
                                    TaskStatus.REFUSED -> 2
                                    TaskStatus.COMPLETED -> 3
                                }
                            }.thenByDescending { it.updatedAt?.toDate()?.time ?: 0L }
                        )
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

    override fun observeActivity(): Flow<List<ActivityEvent>> = flow {
        val uid = requireUserId()
        val path = "activity"
        emitAll(
            db.collection(path)
                .whereEqualTo("recipientUid", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ActivityEvent::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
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

    // --- Group Operations ---

    override suspend fun createGroup(
        name: String,
        type: GroupType,
        accentIndex: Int
    ): Result<TaskGroup> {
        var path = "groups"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(60)
            require(cleanName.isNotEmpty()) { "Group name cannot be empty." }

            val displayName = currentUserDisplayName()
            val groupRef = db.collection("groups").document()
            path = groupRef.path
            val inviteCode = generateInviteCode()
            val inviteRef = db.collection("invites").document(inviteCode)
            val safeAccent = accentIndex.coerceIn(0, 5)

            val groupPayload = mapOf(
                "name" to cleanName,
                "type" to type.name,
                "maxMembers" to type.maxMembers,
                "ownerId" to uid,
                "memberUids" to listOf(uid),
                "memberNames" to mapOf(uid to displayName),
                "inviteCode" to inviteCode,
                "inviteRevoked" to false,
                "accentIndex" to safeAccent,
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
                    inviteCode = inviteCode,
                    inviteRevoked = false,
                    accentIndex = safeAccent.toLong()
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
            require(group.ownerId == uid) { "Only the group creator can revoke the invite link." }
            val groupRef = db.collection("groups").document(group.id)
            val inviteRef = db.collection("invites").document(group.inviteCode)

            db.runBatch { batch ->
                batch.update(
                    groupRef,
                    mapOf(
                        "inviteRevoked" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                if (group.inviteCode.isNotBlank()) {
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
            require(group.ownerId == uid) { "Only the group creator can generate a new invite link." }
            val newCode = generateInviteCode()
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
            return Result.failure(IllegalArgumentException("Enter a valid 6-character invite code or https://relaydo.app/join link."))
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
            groupRef.update(
                mapOf(
                    "memberUids" to FieldValue.arrayUnion(uid),
                    "memberNames.$uid" to displayName,
                    "lastUsedInviteCode" to invite.inviteCode,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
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

    override suspend fun leaveGroup(groupId: String): Result<Unit> {
        val path = "groups/$groupId"
        return try {
            val uid = requireUserId()
            db.collection("groups").document(groupId).update(
                mapOf(
                    "memberUids" to FieldValue.arrayRemove(uid),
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

    override suspend fun deleteGroup(group: TaskGroup): Result<Unit> {
        val path = "groups/${group.id}"
        return try {
            val uid = requireUserId()
            require(group.ownerId == uid) { "Only the team creator can delete this team." }
            val groupRef = db.collection("groups").document(group.id)
            val shouldDeleteInvite = !group.inviteRevoked && group.inviteCode.isNotBlank()
            if (shouldDeleteInvite) {
                val inviteRef = db.collection("invites").document(group.inviteCode)
                db.runBatch { batch ->
                    batch.delete(groupRef)
                    batch.delete(inviteRef)
                }.await()
            } else {
                groupRef.delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Task Operations ---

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

            val assignerName = currentUserDisplayName()
            val assigneeName = group.memberDisplayName(assigneeId).take(80)
            val safeInterval = overdueIntervalMinutes.coerceIn(1, 1440)
            val cleanDescription = description.trim().take(500)
            val cleanNudgeMsg = overdueNudgeMessage.trim().take(160)
            val dueTs = Timestamp(Date(dueAtMillis))

            val taskRef = db.collection("tasks").document()
            path = taskRef.path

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
                "dueAt" to dueTs,
                "allowRefusal" to allowRefusal,
                "notifyImmediately" to notifyImmediately,
                "persistentOverdueEnabled" to persistentOverdueEnabled,
                "overdueIntervalMinutes" to safeInterval,
                "overdueNudgeMessage" to cleanNudgeMsg,
                "status" to TaskStatus.PENDING.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val activityRef = db.collection("activity").document()
            val dueLabel = RelayFormatters.formatDateTimeMillis(dueAtMillis)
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

            db.runBatch { batch ->
                batch.set(taskRef, taskPayload)
                batch.set(activityRef, activityPayload)
            }.await()

            Result.success(taskRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun completeTask(task: SharedTask): Result<Unit> {
        val path = "tasks/${task.id}"
        return try {
            val uid = requireUserId()
            require(task.id.isNotBlank()) { "Invalid task ID" }
            val actorName = currentUserDisplayName()
            val nowTimeLabel = RelayFormatters.formatDateTimeMillis(System.currentTimeMillis())

            val taskRef = db.collection("tasks").document(task.id)
            val activityRef = db.collection("activity").document()
            val activityPayload = mapOf(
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
                "message" to "$actorName completed \"${task.title}\" at $nowTimeLabel".take(240),
                "read" to false,
                "createdAt" to FieldValue.serverTimestamp()
            )

            db.runBatch { batch ->
                batch.update(
                    taskRef,
                    mapOf(
                        "status" to TaskStatus.COMPLETED.name,
                        "completedAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(activityRef, activityPayload)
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

            val taskRef = db.collection("tasks").document(task.id)
            val activityRef = db.collection("activity").document()
            val detail = if (cleanReason.isNotEmpty()) " Reason: $cleanReason" else ""
            val activityPayload = mapOf(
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

            db.runBatch { batch ->
                batch.update(
                    taskRef,
                    mapOf(
                        "status" to TaskStatus.REFUSED.name,
                        "refusalReason" to cleanReason,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(activityRef, activityPayload)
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

            val taskRef = db.collection("tasks").document(task.id)
            val activityRef = db.collection("activity").document()
            val noteSuffix = if (cleanReason.isNotEmpty()) " — $cleanReason" else ""
            val activityPayload = mapOf(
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

            db.runBatch { batch ->
                batch.update(
                    taskRef,
                    mapOf(
                        "status" to TaskStatus.RESCHEDULE_PROPOSED.name,
                        "proposedDueAt" to proposedTs,
                        "proposedReason" to cleanReason,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(activityRef, activityPayload)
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
            val activityRef = db.collection("activity").document()
            val eventType = if (approve) ActivityEventType.RESCHEDULE_APPROVED else ActivityEventType.RESCHEDULE_DECLINED
            val msg = if (approve) {
                "$actorName approved the new due time (${RelayFormatters.formatDateTime(targetDue)}) for \"${task.title}\""
            } else {
                "$actorName kept the original due time (${RelayFormatters.formatDateTime(task.dueAt)}) for \"${task.title}\""
            }

            val activityPayload = mapOf(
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

            db.runBatch { batch ->
                batch.update(
                    taskRef,
                    mapOf(
                        "status" to TaskStatus.PENDING.name,
                        "dueAt" to targetDue,
                        "proposedDueAt" to null,
                        "proposedReason" to null,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(activityRef, activityPayload)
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
            val actorName = currentUserDisplayName()
            val taskRef = db.collection("tasks").document(task.id)
            val activityRef = db.collection("activity").document()
            val customNote = task.overdueNudgeMessage.takeIf { it.isNotBlank() }
                ?: "Friendly reminder — this task is waiting on you!"

            val activityPayload = mapOf(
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

            db.runBatch { batch ->
                batch.update(
                    taskRef,
                    mapOf(
                        "lastNudgeAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(activityRef, activityPayload)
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

            val taskRef = db.collection("tasks").document(task.id)
            val activityRef = db.collection("activity").document()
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
                "eventType" to ActivityEventType.TASK_ASSIGNED.name,
                "message" to "$actorName assigned \"${task.title}\" to you • Due ${RelayFormatters.formatDateTimeMillis(newDueAtMillis)}".take(240),
                "read" to false,
                "createdAt" to FieldValue.serverTimestamp()
            )

            db.runBatch { batch ->
                batch.update(
                    taskRef,
                    mapOf(
                        "assigneeId" to newAssigneeId,
                        "assigneeName" to newAssigneeName,
                        "dueAt" to dueTs,
                        "status" to TaskStatus.PENDING.name,
                        "refusalReason" to null,
                        "proposedDueAt" to null,
                        "proposedReason" to null,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(activityRef, activityPayload)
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
            val taskRef = db.collection("tasks").document(task.id)

            // If the assigner deletes a task assigned to a teammate, notify the assignee in real time
            // (only when the team still exists and both users remain members, per Firestore rules).
            var shouldNotifyAssignee = false
            if (uid == task.assignerId && task.assigneeId.isNotBlank() && task.assigneeId != uid && task.groupId.isNotBlank()) {
                val groupSnap = runCatching {
                    db.collection("groups").document(task.groupId).get().await()
                }.getOrNull()
                val memberUids = (groupSnap?.get("memberUids") as? List<*>)
                    ?.filterIsInstance<String>()
                    .orEmpty()
                shouldNotifyAssignee = groupSnap?.exists() == true &&
                    uid in memberUids &&
                    task.assigneeId in memberUids
            }

            if (shouldNotifyAssignee) {
                val actorName = currentUserDisplayName()
                val activityRef = db.collection("activity").document()
                val activityPayload = mapOf(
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
                db.runBatch { batch ->
                    batch.delete(taskRef)
                    batch.set(activityRef, activityPayload)
                }.await()
            } else {
                taskRef.delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override suspend fun markActivityRead(eventId: String): Result<Unit> {
        val path = "activity/$eventId"
        return try {
            requireUserId()
            db.collection("activity").document(eventId).update("read", true).await()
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
            db.runBatch { batch ->
                unread.take(400).forEach { event ->
                    batch.update(db.collection("activity").document(event.id), "read", true)
                }
            }.await()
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
            db.runBatch { batch ->
                deletable.take(400).forEach { event ->
                    batch.delete(db.collection("activity").document(event.id))
                }
            }.await()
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
                .get()
                .await()
            val tasks = snap.toObjects(SharedTask::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            Result.success(tasks)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "tasks")
            Result.failure(e)
        }
    }
}
