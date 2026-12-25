const { onDocumentCreated } = require("firebase-functions/v2/firestore");
const { initializeApp } = require("firebase-admin/app");
const { getFirestore } = require("firebase-admin/firestore");
const { getMessaging } = require("firebase-admin/messaging");

initializeApp();

const DATABASE_ID =
  process.env.RELAYDO_DATABASE_ID || "ai-studio-android-relaydo-3233229c-38b6-499f-af94-e5373be1980e";
const REGION = process.env.RELAYDO_REGION || "us-central1";
const PUSH_TTL_MS = 24 * 60 * 60 * 1000; // 24 hours so offline phones still receive task alerts

/** Mirrors client-side notification channel routing in RelayDoNotificationManager.kt. */
function resolveChannelId(eventType, importance) {
  if (eventType === "MANUAL_NUDGE") return "relaydo_persistent_overdue";
  const isTaskChange =
    eventType === "TASK_ASSIGNED" ||
    eventType === "TASK_REASSIGNED" ||
    eventType === "TASK_EDITED";
  if (isTaskChange && (importance === "URGENT" || importance === "HIGH")) {
    return "relaydo_urgent_priority";
  }
  if (isTaskChange) return "relaydo_assigned_tasks";
  return "relaydo_task_updates";
}

function isWithinQuietHours(userDoc, now = new Date()) {
  if (!userDoc.get("quietHoursEnabled")) return false;
  const startHour = Number(userDoc.get("quietHoursStartHour") ?? 22);
  const endHour = Number(userDoc.get("quietHoursEndHour") ?? 7);
  if (!Number.isFinite(startHour) || !Number.isFinite(endHour) || startHour === endHour) {
    return false;
  }
  const offsetMin = Number(userDoc.get("utcOffsetMinutes") ?? 0);
  const shiftedMs = now.getTime() + (Number.isFinite(offsetMin) ? offsetMin : 0) * 60 * 1000;
  const hour = new Date(shiftedMs).getUTCHours();
  return startHour < endHour ? hour >= startHour && hour < endHour : hour >= startHour || hour < endHour;
}

/**
 * Dispatches high-priority FCM data payloads immediately whenever a new /activity/{eventId}
 * event is created, waking Android devices even when locked or killed.
 * Respects `notifyImmediately === false`, self-actions, muted teams, and quiet hours.
 */
exports.dispatchRelayDoActivityPush = onDocumentCreated(
  {
    document: "activity/{eventId}",
    database: DATABASE_ID,
    region: REGION,
  },
  async (event) => {
    const snap = event.data;
    if (!snap) return;

    const data = snap.data();
    if (!data) return;

    if (data.notifyImmediately === false) {
      return;
    }

    const recipientUid = data.recipientUid;
    const actorUid = data.actorUid;
    if (!recipientUid || (actorUid && actorUid === recipientUid)) return;

    const db = getFirestore(DATABASE_ID);
    const userDoc = await db.collection("users").doc(recipientUid).get();
    if (!userDoc.exists) return;

    const fcmToken = userDoc.get("fcmToken");
    if (!fcmToken) return;

    const groupId = String(data.groupId || "");
    const mutedGroups = userDoc.get("mutedGroupIds");
    if (groupId && Array.isArray(mutedGroups) && mutedGroups.includes(groupId)) {
      return;
    }

    const importance = String(data.importance || "MEDIUM");
    const eventType = String(data.eventType || "TASK_ASSIGNED");
    if (importance !== "URGENT" && isWithinQuietHours(userDoc)) {
      return;
    }

    const channelId = resolveChannelId(eventType, importance);

    const payload = {
      token: fcmToken,
      data: {
        eventId: String(event.params.eventId || ""),
        taskId: String(data.taskId || ""),
        taskTitle: String(data.taskTitle || "Shared Task"),
        eventType,
        importance,
        notifyImmediately: String(data.notifyImmediately !== false),
        message: String(data.message || "Open RelayDo for team updates."),
        groupId,
        groupName: String(data.groupName || ""),
        actorName: String(data.actorName || "Teammate"),
        channelId,
      },
      android: {
        priority: "high",
        ttl: PUSH_TTL_MS,
      },
    };

    try {
      await getMessaging().send(payload);
    } catch (err) {
      const code = err && err.code ? String(err.code) : "";
      if (
        code === "messaging/registration-token-not-registered" ||
        code === "messaging/invalid-registration-token"
      ) {
        await db.collection("users").doc(recipientUid).update({ fcmToken: null }).catch(() => {});
      }
      console.warn("Failed to deliver FCM push:", code, err && err.message);
    }
  }
);
