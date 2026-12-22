package com.example.widget

import android.content.Context
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.example.domain.model.SharedTask
import com.example.domain.model.TaskImportance
import com.example.domain.model.TaskStatus
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Date

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WidgetProvidersTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        WidgetSnapshotStore.clear(context)
    }

    @Test
    fun `snapshot prioritizes overdue and higher importance tasks while skipping left teams`() {
        val now = 1_700_000_000_000L
        val tasks = listOf(
            SharedTask(
                id = "t_low_later",
                groupId = "g1",
                groupName = "Roommates",
                assignerId = "u2",
                assignerName = "Alex",
                assigneeId = "u1",
                title = "Water plants",
                importance = TaskImportance.LOW.name,
                status = TaskStatus.PENDING.name,
                dueAt = Timestamp(Date(now + 3_600_000L))
            ),
            SharedTask(
                id = "t_overdue",
                groupId = "g1",
                groupName = "Roommates",
                assignerId = "u2",
                assignerName = "Alex",
                assigneeId = "u1",
                title = "Pay internet bill",
                importance = TaskImportance.HIGH.name,
                status = TaskStatus.PENDING.name,
                dueAt = Timestamp(Date(now - 900_000L))
            ),
            SharedTask(
                id = "t_left",
                groupId = "g_old",
                groupName = "Old Squad",
                assignerId = "u3",
                assigneeId = "u1",
                title = "Should be excluded",
                importance = TaskImportance.URGENT.name,
                status = TaskStatus.PENDING.name,
                dueAt = Timestamp(Date(now - 120_000L))
            )
        )

        val changed = WidgetSnapshotStore.saveFromAssignedTasks(
            context = context,
            assignedTasks = tasks,
            activeGroupIds = setOf("g1"),
            groupsLoaded = true,
            completedCountOverride = 4,
            teamsCount = 1,
            nowMillis = now
        )

        assertTrue(changed)
        val snapshot = WidgetSnapshotStore.read(context)
        assertTrue(snapshot.isSignedIn)
        assertEquals(2, snapshot.activeCount)
        assertEquals(1, snapshot.overdueCount)
        assertEquals(4, snapshot.completedCount)
        assertEquals(listOf("t_overdue", "t_low_later"), snapshot.tasks.map { it.id })

        val removed = WidgetSnapshotStore.markTaskCompletedOptimistically(
            context = context,
            taskId = "t_overdue",
            nowMillis = now + 10_000L
        )
        assertNotNull(removed)
        val afterComplete = WidgetSnapshotStore.read(context)
        assertEquals(1, afterComplete.activeCount)
        assertEquals(0, afterComplete.overdueCount)
        assertEquals(5, afterComplete.completedCount)
        assertEquals(listOf("t_low_later"), afterComplete.tasks.map { it.id })
    }

    @Test
    fun `Quick Pulse RemoteViews inflates signed-out, empty, and active states cleanly`() {
        val parent = FrameLayout(context)

        val signedOutSummary = RelayDoWidgetUpdater.buildSummaryRemoteViews(context, WidgetStateSnapshot())
        val signedOutSummaryView = signedOutSummary.apply(context, parent)
        assertNotNull(signedOutSummaryView)
        assertEquals(View.GONE, signedOutSummaryView.findViewById<View>(com.example.R.id.widget_summary_complete_btn).visibility)

        val emptySignedIn = RelayDoWidgetUpdater.buildSummaryRemoteViews(
            context,
            WidgetStateSnapshot(isSignedIn = true, teamsCount = 2, completedCount = 5)
        ).apply(context, parent)
        assertEquals(View.GONE, emptySignedIn.findViewById<View>(com.example.R.id.widget_summary_complete_btn).visibility)

        val now = 1_700_000_000_000L
        val populatedSnapshot = WidgetStateSnapshot(
            isSignedIn = true,
            activeCount = 2,
            overdueCount = 1,
            completedCount = 6,
            teamsCount = 2,
            tasks = listOf(
                WidgetTaskItem(
                    id = "w1",
                    groupId = "g1",
                    groupName = "Study Squad",
                    assignerId = "u2",
                    assignerName = "Sugandh",
                    assigneeId = "u1",
                    assigneeName = "Shubham",
                    title = "Review widget build",
                    importance = TaskImportance.URGENT.name,
                    cadence = "ONCE",
                    status = TaskStatus.PENDING.name,
                    dueAtMillis = now - 600_000L,
                    allowRefusal = true,
                    persistentOverdueEnabled = false,
                    overdueIntervalMinutes = 15,
                    overdueNudgeMessage = ""
                )
            ),
            updatedAtMillis = now
        )

        val summaryView = RelayDoWidgetUpdater.buildSummaryRemoteViews(context, populatedSnapshot, now).apply(context, parent)
        assertNotNull(summaryView)
        assertEquals(View.VISIBLE, summaryView.findViewById<View>(com.example.R.id.widget_summary_complete_btn).visibility)
        assertEquals("Review widget build", summaryView.findViewById<TextView>(com.example.R.id.widget_summary_top_title).text.toString())
        assertEquals("2", summaryView.findViewById<TextView>(com.example.R.id.widget_summary_active_count).text.toString())
        assertEquals("1", summaryView.findViewById<TextView>(com.example.R.id.widget_summary_overdue_count).text.toString())
        assertEquals("6", summaryView.findViewById<TextView>(com.example.R.id.widget_summary_done_count).text.toString())
    }

    @Test
    fun `unchanged snapshot skips disk rewrite and preserves render signature to avoid repeated refresh`() {
        val now = 1_700_000_000_000L
        val tasks = listOf(
            SharedTask(
                id = "t1",
                groupId = "g1",
                groupName = "Core",
                assignerId = "u2",
                assignerName = "Alex",
                assigneeId = "u1",
                title = "Ship build",
                importance = TaskImportance.HIGH.name,
                status = TaskStatus.PENDING.name,
                dueAt = Timestamp(Date(now + 3_600_000L))
            )
        )
        assertTrue(
            WidgetSnapshotStore.saveFromAssignedTasks(
                context = context,
                assignedTasks = tasks,
                activeGroupIds = setOf("g1"),
                groupsLoaded = true,
                completedCountOverride = 2,
                teamsCount = 1,
                nowMillis = now
            )
        )
        val firstTimestamp = WidgetSnapshotStore.read(context).updatedAtMillis
        assertFalse(
            WidgetSnapshotStore.saveFromAssignedTasks(
                context = context,
                assignedTasks = tasks,
                activeGroupIds = setOf("g1"),
                groupsLoaded = true,
                completedCountOverride = 2,
                teamsCount = 1,
                nowMillis = now + 45_000L
            )
        )
        assertEquals(firstTimestamp, WidgetSnapshotStore.read(context).updatedAtMillis)

        val snap = WidgetSnapshotStore.read(context)
        val sigA = RelayDoWidgetUpdater.computeSummarySignature(snap, intArrayOf(11), now)
        val sigB = RelayDoWidgetUpdater.computeSummarySignature(snap, intArrayOf(11), now + 60_000L)
        assertEquals(sigA, sigB)
        val sigChanged = RelayDoWidgetUpdater.computeSummarySignature(snap.copy(completedCount = 3), intArrayOf(11), now + 60_000L)
        assertNotEquals(sigA, sigChanged)
    }
}
