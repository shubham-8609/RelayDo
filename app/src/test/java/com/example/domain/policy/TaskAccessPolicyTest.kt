package com.example.domain.policy

import com.google.firebase.Timestamp
import com.example.domain.model.GroupType
import com.example.domain.model.SharedTask
import com.example.domain.model.TaskCategory
import com.example.domain.model.TaskGroup
import com.example.domain.model.TaskImportance
import com.example.domain.model.TaskStatus
import com.example.domain.model.TaskTimelineEvent
import com.example.domain.model.TaskTimelineEventType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

class TaskAccessPolicyTest {

    @Test
    fun `solo team cannot assign tasks`() {
        val soloGroup = TaskGroup(
            id = "g1",
            name = "Solo",
            type = GroupType.DUO.name,
            ownerId = "u1",
            memberUids = listOf("u1")
        )
        assertFalse(TaskAccessPolicy.canAssignInGroup(soloGroup, "u1"))
        assertTrue(TaskAccessPolicy.assignableMembers(soloGroup, "u1").isEmpty())
    }

    @Test
    fun `team with two members assigns to teammate only`() {
        val duo = TaskGroup(
            id = "g1",
            name = "Duo",
            type = GroupType.DUO.name,
            ownerId = "u1",
            memberUids = listOf("u1", "u2"),
            memberNames = mapOf("u1" to "Alice", "u2" to "Bob")
        )
        assertTrue(TaskAccessPolicy.canAssignInGroup(duo, "u1"))
        assertEquals(listOf("u2"), TaskAccessPolicy.assignableMembers(duo, "u1"))
    }

    @Test
    fun `left team task disables completion editing and reminders while allowing cleanup`() {
        val task = SharedTask(
            id = "t1",
            groupId = "g_deleted",
            assignerId = "u1",
            assigneeId = "u2",
            status = TaskStatus.PENDING.name
        )
        val activeGroups = setOf("g_other")

        val leftTeam = TaskAccessPolicy.isTaskFromLeftTeam(task, activeGroups, groupsLoaded = true)
        assertTrue(leftTeam)
        assertFalse(TaskAccessPolicy.canCompleteTask(task, "u2", leftTeam))
        assertFalse(TaskAccessPolicy.canRespondToTask(task, "u2", leftTeam))
        assertFalse(TaskAccessPolicy.canEditSentTask(task, "u1", leftTeam))
        assertFalse(TaskAccessPolicy.isEligibleForReminder(task, activeGroups, groupsLoaded = true))
        assertTrue(TaskAccessPolicy.canDeleteTask(task, "u2", leftTeam))
    }

    @Test
    fun `active assignee cannot delete active task and completed task cannot be edited`() {
        val pendingTask = SharedTask(
            id = "t2",
            groupId = "g_active",
            assignerId = "u1",
            assigneeId = "u2",
            status = TaskStatus.PENDING.name
        )
        assertFalse(TaskAccessPolicy.canDeleteTask(pendingTask, "u2", isLeftTeam = false))
        assertTrue(TaskAccessPolicy.canDeleteTask(pendingTask, "u1", isLeftTeam = false))
        assertTrue(TaskAccessPolicy.canEditSentTask(pendingTask, "u1", isLeftTeam = false))

        val completedTask = pendingTask.copy(status = TaskStatus.COMPLETED.name)
        assertFalse(TaskAccessPolicy.canEditSentTask(completedTask, "u1", isLeftTeam = false))
    }

    @Test
    fun `filterTasks applies status including REFUSED, category, importance, and searchQuery`() {
        val now = 1_000_000_000L
        val overdueUrgent = SharedTask(
            id = "1",
            title = "Pick up groceries",
            groupId = "g1",
            importance = TaskImportance.URGENT.name,
            category = TaskCategory.ERRANDS.name,
            status = TaskStatus.PENDING.name,
            dueAt = Timestamp(Date(now - 120_000L))
        )
        val futureUrgent = SharedTask(
            id = "2",
            title = "Buy coffee beans",
            groupId = "g1",
            importance = TaskImportance.URGENT.name,
            category = TaskCategory.ERRANDS.name,
            status = TaskStatus.PENDING.name,
            dueAt = Timestamp(Date(now + 120_000L))
        )
        val refusedFitness = SharedTask(
            id = "3",
            title = "Evening run",
            groupId = "g1",
            importance = TaskImportance.LOW.name,
            category = TaskCategory.FITNESS.name,
            status = TaskStatus.REFUSED.name,
            dueAt = Timestamp(Date(now - 60_000L))
        )

        val all = listOf(overdueUrgent, futureUrgent, refusedFitness)
        val overdueMatches = TaskAccessPolicy.filterTasks(
            tasks = all,
            criteria = TaskFilterCriteria(
                status = TaskFilter.OVERDUE,
                category = TaskCategory.ERRANDS,
                importance = TaskImportance.URGENT,
                searchQuery = "grocer"
            ),
            nowMillis = now
        )
        assertEquals(listOf("1"), overdueMatches.map { it.id })

        val refusedMatches = TaskAccessPolicy.filterTasks(
            tasks = all,
            criteria = TaskFilterCriteria(status = TaskFilter.REFUSED),
            nowMillis = now
        )
        assertEquals(listOf("3"), refusedMatches.map { it.id })
    }

    @Test
    fun `refused task removes assigner edit and disables nudge completely`() {
        val refusedTask = SharedTask(
            id = "t_refused",
            groupId = "g1",
            assignerId = "u1",
            assigneeId = "u2",
            status = TaskStatus.REFUSED.name
        )
        assertFalse(TaskAccessPolicy.canEditSentTask(refusedTask, "u1", isLeftTeam = false))
        assertFalse(TaskAccessPolicy.canNudgeSentTask(refusedTask, "u1", isLeftTeam = false))
        assertTrue(TaskAccessPolicy.canManageSentTask(refusedTask, "u1", isLeftTeam = false))

        val pendingTask = refusedTask.copy(status = TaskStatus.PENDING.name)
        assertTrue(TaskAccessPolicy.canEditSentTask(pendingTask, "u1", isLeftTeam = false))
        assertTrue(TaskAccessPolicy.canNudgeSentTask(pendingTask, "u1", isLeftTeam = false))

        val rescheduleTask = refusedTask.copy(status = TaskStatus.RESCHEDULE_PROPOSED.name)
        assertTrue(TaskAccessPolicy.canEditSentTask(rescheduleTask, "u1", isLeftTeam = false))
        assertTrue(TaskAccessPolicy.canNudgeSentTask(rescheduleTask, "u1", isLeftTeam = false))
    }

    @Test
    fun `nudge cooldown enforces one minute rate limit`() {
        val now = 1_700_000_000_000L
        val justNudged = SharedTask(
            id = "t_nudge",
            assignerId = "u1",
            assigneeId = "u2",
            status = TaskStatus.PENDING.name,
            lastNudgeAt = Timestamp(Date(now - 25_000L))
        )
        assertEquals(35_000L, TaskAccessPolicy.remainingNudgeCooldownMs(justNudged, now))
        assertFalse(TaskAccessPolicy.canNudgeNow(justNudged, "u1", isLeftTeam = false, nowMillis = now))

        val cooledDown = justNudged.copy(lastNudgeAt = Timestamp(Date(now - 60_000L)))
        assertEquals(0L, TaskAccessPolicy.remainingNudgeCooldownMs(cooledDown, now))
        assertTrue(TaskAccessPolicy.canNudgeNow(cooledDown, "u1", isLeftTeam = false, nowMillis = now))
    }

    @Test
    fun `extension limit blocks asking for more time after two requests when assigner kept original deadline`() {
        val base = SharedTask(
            id = "t_ext",
            assignerId = "u1",
            assigneeId = "u2",
            allowRefusal = true,
            status = TaskStatus.PENDING.name,
            rescheduleCount = 1L
        )
        val oneDecline = listOf(
            TaskTimelineEvent(
                id = "e1",
                eventType = TaskTimelineEventType.RESCHEDULE_DECLINED.name,
                createdAt = Timestamp(Date(1_000L))
            )
        )
        assertFalse(TaskAccessPolicy.hasReachedExtensionLimit(base, oneDecline))

        val twoDeclines = oneDecline + TaskTimelineEvent(
            id = "e2",
            eventType = TaskTimelineEventType.RESCHEDULE_DECLINED.name,
            createdAt = Timestamp(Date(2_000L))
        )
        assertTrue(TaskAccessPolicy.hasReachedExtensionLimit(base.copy(rescheduleCount = 2L), twoDeclines))

        val approvedThenDeclined = listOf(
            TaskTimelineEvent(
                id = "e1",
                eventType = TaskTimelineEventType.RESCHEDULE_APPROVED.name,
                createdAt = Timestamp(Date(1_000L))
            ),
            TaskTimelineEvent(
                id = "e2",
                eventType = TaskTimelineEventType.RESCHEDULE_DECLINED.name,
                createdAt = Timestamp(Date(2_000L))
            )
        )
        assertTrue(TaskAccessPolicy.hasReachedExtensionLimit(base.copy(rescheduleCount = 2L), approvedThenDeclined))

        val twoApproved = listOf(
            TaskTimelineEvent(
                id = "e1",
                eventType = TaskTimelineEventType.RESCHEDULE_APPROVED.name,
                createdAt = Timestamp(Date(1_000L))
            ),
            TaskTimelineEvent(
                id = "e2",
                eventType = TaskTimelineEventType.RESCHEDULE_APPROVED.name,
                createdAt = Timestamp(Date(2_000L))
            )
        )
        // Server Firestore rules strictly cap total reschedule proposals at 2
        assertTrue(TaskAccessPolicy.hasReachedExtensionLimit(base.copy(rescheduleCount = 2L), twoApproved))
        assertFalse(TaskAccessPolicy.hasReachedExtensionLimit(base.copy(rescheduleCount = 1L), twoApproved))
    }

    @Test
    fun `nudge cooldown guards against negative clock skew and sortTasks honors order`() {
        val now = 1_700_000_000_000L
        val futureNudge = SharedTask(
            id = "t_skew",
            assignerId = "u1",
            assigneeId = "u2",
            lastNudgeAt = Timestamp(Date(now + 10_000L))
        )
        assertEquals(TaskAccessPolicy.NUDGE_COOLDOWN_MS, TaskAccessPolicy.remainingNudgeCooldownMs(futureNudge, now))

        val tUrgent = SharedTask(id = "u", title = "Urgent", importance = TaskImportance.URGENT.name, dueAt = Timestamp(Date(now + 90_000L)), assigneeName = "Zoe")
        val tLowSoon = SharedTask(id = "l", title = "Low Soon", importance = TaskImportance.LOW.name, dueAt = Timestamp(Date(now + 10_000L)), assigneeName = "Amy")
        assertEquals(listOf("l", "u"), TaskAccessPolicy.sortTasks(listOf(tUrgent, tLowSoon), TaskSortOption.DUE_SOONEST).map { it.id })
        assertEquals(listOf("u", "l"), TaskAccessPolicy.sortTasks(listOf(tUrgent, tLowSoon), TaskSortOption.PRIORITY).map { it.id })
        assertEquals(listOf("l", "u"), TaskAccessPolicy.sortTasks(listOf(tUrgent, tLowSoon), TaskSortOption.PERSON, preferAssigneeName = true).map { it.id })
    }
}
