const { onDocumentCreated } = require("firebase-functions/v2/firestore");
const { initializeApp } = require("firebase-admin/app");
const { getFirestore } = require("firebase-admin/firestore");
const { getMessaging } = require("firebase-admin/messaging");

initializeApp();

const DATABASE_ID = "ai-studio-android-relaydo-3233229c-38b6-499f-af94-e5373be1980e";

/**
 * Dispatches high-priority FCM data payloads immediately whenever a new /activity/{eventId}
 * event is created, waking Android devices even when locked or killed.
 * Respects `notifyImmediately === false` for quiet task delivery.
 */
exports.dispatchRelayDoActivityPush = onDocumentCreated(
  {
    document: "activity/{eventId}",
    database: DATABASE_ID,
    region: "us-central1",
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
    if (!recipientUid) return;

    const db = getFirestore(DATABASE_ID);
    const userDoc = await db.collection("users").doc(recipientUid).get();
    const fcmToken = userDoc.exists ? userDoc.get("fcmToken") : null;
    if (!fcmToken) return;

    const importance = String(data.importance || "MEDIUM");
    const eventType = String(data.eventType || "TASK_ASSIGNED");
    const channelId =
      eventType === "MANUAL_NUDGE"
        ? "relaydo_persistent_overdue"
        : (eventType === "TASK_ASSIGNED" || eventType === "TASK_REASSIGNED" || eventType === "TASK_EDITED") &&
          (importance === "URGENT" || importance === "HIGH")
        ? "relaydo_urgent_priority"
        : eventType === "TASK_ASSIGNED" || eventType === "TASK_REASSIGNED" || eventType === "TASK_EDITED"
        ? "relaydo_assigned_tasks"
        : "relaydo_task_updates";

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
        groupId: String(data.groupId || ""),
        groupName: String(data.groupName || ""),
        actorName: String(data.actorName || "Teammate"),
        channelId,
      },
      android: {
        priority: "high",
        ttl: 3600 * 1000,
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
