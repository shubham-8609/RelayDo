const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const firebase = require("firebase/compat/app");
require("firebase/compat/firestore");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_001";
const BOB_UID = "bob_uid_002";
const CHARLIE_UID = "charlie_uid_003";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

const pastDate = (offsetMs = 5000) => new Date(Date.now() - offsetMs);
const futureDate = (offsetMs = 3600000) => new Date(Date.now() + offsetMs);
const serverTimestamp = () => firebase.firestore.FieldValue.serverTimestamp();

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

async function seedUserProfile(uid, displayName, email) {
  const now = pastDate(20000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(uid).set({
      uid,
      displayName,
      email,
      lastActiveAt: now,
      totalTasksSent: 0,
      totalTasksCompleted: 0,
      onTimeCompletedCount: 0,
      totalTasksRefused: 0,
      currentStreak: 0,
      bestStreak: 0,
      totalResponseTimeMinutes: 0,
      responseCount: 0,
      createdAt: now,
      updatedAt: now,
    });
  });
}

async function seedGroupWithMembers(groupId, inviteCode, type, memberUids, memberNames) {
  const maxMembers = type === "DUO" ? 2 : 20;
  const created = pastDate(15000);
  const memberJoinedAt = {};
  for (const uid of memberUids) {
    memberJoinedAt[uid] = created;
  }
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("groups").doc(groupId).set({
      name: type === "DUO" ? "Study Duo" : "Launch Squad",
      type,
      maxMembers,
      ownerId: memberUids[0],
      memberUids,
      memberNames,
      memberJoinedAt,
      inviteCode,
      inviteRevoked: false,
      accentIndex: 1,
      totalTasksAssigned: 0,
      totalTasksCompleted: 0,
      totalTasksRefused: 0,
      totalTasksDeleted: 0,
      lastActivityAt: created,
      lastActivitySummary: "Group initialized",
      createdAt: created,
      updatedAt: created,
    });
    await db.collection("invites").doc(inviteCode).set({
      inviteCode,
      groupId,
      groupName: type === "DUO" ? "Study Duo" : "Launch Squad",
      groupType: type,
      maxMembers,
      ownerId: memberUids[0],
      createdAt: created,
    });
  });
}

function buildValidTaskPayload(overrides = {}) {
  const now = pastDate(8000);
  const due = futureDate(7200000);
  return {
    groupId: "grp_1",
    groupName: "Launch Squad",
    assignerId: ALICE_UID,
    assignerName: "Alice",
    assigneeId: BOB_UID,
    assigneeName: "Bob",
    title: "Finish sprint slides",
    description: "Add Q4 roadmap",
    importance: "HIGH",
    category: "PRODUCTIVITY",
    cadence: "ONCE",
    originalDueAt: due,
    dueAt: due,
    allowRefusal: true,
    notifyImmediately: true,
    persistentOverdueEnabled: true,
    overdueIntervalMinutes: 15,
    overdueNudgeMessage: "Needs to be ready before standup!",
    status: "PENDING",
    nudgeCount: 0,
    rescheduleCount: 0,
    reassignmentCount: 0,
    deleted: false,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

// --- 1. USERS COLLECTION (PII ISOLATION & PERSONAL ANALYTICS) ---

test("Users: owner creates/updates profile with analytics; rejects cross-user, list, shadow fields, negative counters & future timestamps", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate();

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      lastActiveAt: now,
      totalTasksSent: 0,
      totalTasksCompleted: 0,
      onTimeCompletedCount: 0,
      totalTasksRefused: 0,
      currentStreak: 0,
      bestStreak: 0,
      totalResponseTimeMinutes: 0,
      responseCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice R.",
      totalTasksCompleted: 3,
      onTimeCompletedCount: 2,
      currentStreak: 2,
      bestStreak: 4,
      lastCompletedAt: pastDate(1500),
      totalResponseTimeMinutes: 45,
      responseCount: 3,
      lastActiveAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );

  // PII isolation: Bob cannot read or list Alice's profile
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      totalTasksCompleted: 99,
      updatedAt: pastDate(500),
    })
  );

  // Shadow field rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastDate(500),
    })
  );

  // Negative analytics counter rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      currentStreak: -1,
      updatedAt: pastDate(500),
    })
  );

  // Tampered future timestamp rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      lastActiveAt: futureDate(120000),
      updatedAt: pastDate(500),
    })
  );
});

// --- 2. GROUPS & INVITES (MEMBER JOIN DATES, TEAM PULSE, JOIN/LEAVE ALERTS, CAPACITY) ---

test("Groups & Invites: batch create with memberJoinedAt, join with GROUP_JOINED alert, Duo 2-member cap, and leave with MEMBER_LEFT alert", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = pastDate(10000);

  // Atomic batch create mirroring RelayDoRepository.createGroup
  const createBatch = aliceDb.batch();
  createBatch.set(aliceDb.collection("groups").doc("grp_duo_1"), {
    name: "Roommate Duo",
    type: "DUO",
    maxMembers: 2,
    ownerId: ALICE_UID,
    memberUids: [ALICE_UID],
    memberNames: { [ALICE_UID]: "Alice" },
    memberJoinedAt: { [ALICE_UID]: now },
    inviteCode: "DUO123",
    inviteRevoked: false,
    accentIndex: 0,
    totalTasksAssigned: 0,
    totalTasksCompleted: 0,
    totalTasksRefused: 0,
    totalTasksDeleted: 0,
    lastActivityAt: now,
    lastActivitySummary: "Alice created Roommate Duo",
    createdAt: now,
    updatedAt: now,
  });
  createBatch.set(aliceDb.collection("invites").doc("DUO123"), {
    inviteCode: "DUO123",
    groupId: "grp_duo_1",
    groupName: "Roommate Duo",
    groupType: "DUO",
    maxMembers: 2,
    ownerId: ALICE_UID,
    createdAt: now,
  });
  await assertSucceeds(createBatch.commit());

  // Invites cannot be listed; direct get by invite code succeeds
  await assertFails(bobDb.collection("invites").get());
  await assertSucceeds(bobDb.collection("invites").doc("DUO123").get());
  await assertFails(bobDb.collection("groups").doc("grp_duo_1").get());

  // Wrong invite code rejected
  await assertFails(
    bobDb.collection("groups").doc("grp_duo_1").update({
      memberUids: [ALICE_UID, BOB_UID],
      memberNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      memberJoinedAt: { [ALICE_UID]: now, [BOB_UID]: pastDate(3000) },
      lastUsedInviteCode: "WRONG1",
      updatedAt: pastDate(3000),
    })
  );

  // Bob joins atomically with memberJoinedAt + GROUP_JOINED alert to Alice
  const joinTime = pastDate(3000);
  const joinBatch = bobDb.batch();
  joinBatch.update(bobDb.collection("groups").doc("grp_duo_1"), {
    memberUids: [ALICE_UID, BOB_UID],
    memberNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
    memberJoinedAt: { [ALICE_UID]: now, [BOB_UID]: joinTime },
    lastUsedInviteCode: "DUO123",
    lastActivityAt: joinTime,
    lastActivitySummary: "Bob joined Roommate Duo",
    updatedAt: joinTime,
  });
  joinBatch.set(bobDb.collection("activity").doc("act_join_1"), {
    recipientUid: ALICE_UID,
    actorUid: BOB_UID,
    actorName: "Bob",
    groupId: "grp_duo_1",
    groupName: "Roommate Duo",
    taskId: "grp_duo_1",
    taskTitle: "Roommate Duo",
    importance: "MEDIUM",
    notifyImmediately: true,
    eventType: "GROUP_JOINED",
    message: 'Bob joined your Duo "Roommate Duo"',
    read: false,
    createdAt: joinTime,
  });
  await assertSucceeds(joinBatch.commit());

  // Scoped group list query succeeds; unfiltered fails
  await assertSucceeds(
    bobDb.collection("groups").where("memberUids", "array-contains", BOB_UID).get()
  );
  await assertFails(bobDb.collection("groups").get());

  // 3rd person Charlie blocked from joining DUO (maxMembers == 2)
  await assertFails(
    charlieDb.collection("groups").doc("grp_duo_1").update({
      memberUids: [ALICE_UID, BOB_UID, CHARLIE_UID],
      memberNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob", [CHARLIE_UID]: "Charlie" },
      memberJoinedAt: { [ALICE_UID]: now, [BOB_UID]: joinTime, [CHARLIE_UID]: pastDate(2000) },
      lastUsedInviteCode: "DUO123",
      updatedAt: pastDate(2000),
    })
  );

  // Outsider Charlie cannot update group telemetry (Action 6)
  await assertFails(
    charlieDb.collection("groups").doc("grp_duo_1").update({
      totalTasksAssigned: 5,
      lastActivitySummary: "Hijacked",
      updatedAt: pastDate(1500),
    })
  );

  // Active member Bob CAN update team telemetry (Action 6)
  await assertSucceeds(
    bobDb.collection("groups").doc("grp_duo_1").update({
      totalTasksCompleted: 1,
      lastActivityAt: pastDate(1200),
      lastActivitySummary: 'Bob completed "Clean kitchen"',
      updatedAt: pastDate(1200),
    })
  );

  // Bob leaves atomically with MEMBER_LEFT alert to Alice
  const leaveTime = pastDate(800);
  const leaveBatch = bobDb.batch();
  leaveBatch.update(bobDb.collection("groups").doc("grp_duo_1"), {
    memberUids: [ALICE_UID],
    lastActivityAt: leaveTime,
    lastActivitySummary: "Bob left Roommate Duo",
    updatedAt: leaveTime,
  });
  leaveBatch.set(bobDb.collection("activity").doc("act_leave_1"), {
    recipientUid: ALICE_UID,
    actorUid: BOB_UID,
    actorName: "Bob",
    groupId: "grp_duo_1",
    groupName: "Roommate Duo",
    taskId: "grp_duo_1",
    taskTitle: "Roommate Duo",
    importance: "LOW",
    notifyImmediately: true,
    eventType: "MEMBER_LEFT",
    message: 'Bob left "Roommate Duo"',
    read: false,
    createdAt: leaveTime,
  });
  await assertSucceeds(leaveBatch.commit());

  await assertSucceeds(aliceDb.collection("activity").doc("act_join_1").get());
  await assertSucceeds(aliceDb.collection("activity").doc("act_leave_1").get());
});

test("Groups: owner can revoke invite link blocking joins, and rotate to a fresh link", async () => {
  await seedGroupWithMembers("grp_rev", "OLD123", "SQUAD", [ALICE_UID], {
    [ALICE_UID]: "Alice",
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  const revokeBatch = aliceDb.batch();
  revokeBatch.update(aliceDb.collection("groups").doc("grp_rev"), {
    inviteRevoked: true,
    updatedAt: pastDate(2000),
  });
  revokeBatch.delete(aliceDb.collection("invites").doc("OLD123"));
  await assertSucceeds(revokeBatch.commit());

  await assertFails(
    bobDb.collection("groups").doc("grp_rev").update({
      memberUids: [ALICE_UID, BOB_UID],
      memberNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      lastUsedInviteCode: "OLD123",
      updatedAt: pastDate(1000),
    })
  );

  const rotateBatch = aliceDb.batch();
  rotateBatch.set(aliceDb.collection("invites").doc("NEW789"), {
    inviteCode: "NEW789",
    groupId: "grp_rev",
    groupName: "Launch Squad",
    groupType: "SQUAD",
    maxMembers: 20,
    ownerId: ALICE_UID,
    createdAt: pastDate(900),
  });
  rotateBatch.update(aliceDb.collection("groups").doc("grp_rev"), {
    inviteCode: "NEW789",
    inviteRevoked: false,
    updatedAt: pastDate(900),
  });
  await assertSucceeds(rotateBatch.commit());

  await assertSucceeds(
    bobDb.collection("groups").doc("grp_rev").update({
      memberUids: [ALICE_UID, BOB_UID],
      memberNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      lastUsedInviteCode: "NEW789",
      updatedAt: pastDate(500),
    })
  );
});

// --- 3. TASKS + /tasks/{taskId}/events IMMUTABLE TIMELINE SUBCOLLECTION ---

test("Tasks & Timeline: full atomic lifecycle (CREATE -> OPENED once -> NUDGE -> COMPLETED -> terminal lock) & timeline isolation", async () => {
  await seedUserProfile(ALICE_UID, "Alice", "alice@example.com");
  await seedUserProfile(BOB_UID, "Bob", "bob@example.com");
  await seedGroupWithMembers("grp_1", "SQD999", "SQUAD", [ALICE_UID, BOB_UID], {
    [ALICE_UID]: "Alice",
    [BOB_UID]: "Bob",
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const createTs = pastDate(8000);
  const taskPayload = buildValidTaskPayload({
    allowRefusal: false,
    createdAt: createTs,
    updatedAt: createTs,
  });

  // Non-member Charlie cannot create task
  await assertFails(
    charlieDb.collection("tasks").doc("task_bad").set({
      ...taskPayload,
      assignerId: CHARLIE_UID,
    })
  );

  // @DocumentId `id` field rejected
  await assertFails(
    aliceDb.collection("tasks").doc("task_with_id").set({
      id: "task_with_id",
      ...taskPayload,
    })
  );

  // Atomic createTask batch: task + CREATED timeline event + TASK_ASSIGNED activity + group counter + assigner user stats
  const createBatch = aliceDb.batch();
  const taskRef = aliceDb.collection("tasks").doc("task_1");
  createBatch.set(taskRef, taskPayload);
  createBatch.set(taskRef.collection("events").doc("ev_created"), {
    taskId: "task_1",
    groupId: "grp_1",
    eventType: "CREATED",
    actorUid: ALICE_UID,
    actorName: "Alice",
    summary: 'Alice assigned "Finish sprint slides" to Bob',
    note: "Add Q4 roadmap",
    newDueAt: taskPayload.dueAt,
    targetUid: BOB_UID,
    targetName: "Bob",
    participantUids: [ALICE_UID, BOB_UID],
    createdAt: createTs,
  });
  createBatch.set(aliceDb.collection("activity").doc("act_created"), {
    recipientUid: BOB_UID,
    actorUid: ALICE_UID,
    actorName: "Alice",
    groupId: "grp_1",
    groupName: "Launch Squad",
    taskId: "task_1",
    taskTitle: "Finish sprint slides",
    importance: "HIGH",
    notifyImmediately: true,
    eventType: "TASK_ASSIGNED",
    message: 'Alice assigned "Finish sprint slides" (High)',
    read: false,
    createdAt: createTs,
  });
  createBatch.update(aliceDb.collection("groups").doc("grp_1"), {
    totalTasksAssigned: 1,
    lastActivityAt: createTs,
    lastActivitySummary: 'Alice assigned "Finish sprint slides" to Bob',
    updatedAt: createTs,
  });
  createBatch.update(aliceDb.collection("users").doc(ALICE_UID), {
    totalTasksSent: 1,
    lastActiveAt: createTs,
    updatedAt: createTs,
  });
  await assertSucceeds(createBatch.commit());

  // Scoped task & timeline queries succeed; unfiltered queries & outsider Charlie fail
  await assertSucceeds(bobDb.collection("tasks").where("assigneeId", "==", BOB_UID).get());
  await assertSucceeds(aliceDb.collection("tasks").where("assignerId", "==", ALICE_UID).get());
  await assertFails(bobDb.collection("tasks").get());
  await assertFails(charlieDb.collection("tasks").doc("task_1").get());

  await assertSucceeds(
    bobDb.collection("tasks").doc("task_1").collection("events")
      .where("participantUids", "array-contains", BOB_UID).get()
  );
  await assertSucceeds(
    aliceDb.collection("tasks").doc("task_1").collection("events")
      .where("participantUids", "array-contains", ALICE_UID).get()
  );
  await assertFails(bobDb.collection("tasks").doc("task_1").collection("events").get());
  await assertFails(charlieDb.collection("tasks").doc("task_1").collection("events").doc("ev_created").get());
  await assertFails(
    charlieDb.collection("tasks").doc("task_1").collection("events")
      .where("participantUids", "array-contains", ALICE_UID).get()
  );
  const charlieTimelineSnap = await assertSucceeds(
    charlieDb.collection("tasks").doc("task_1").collection("events")
      .where("participantUids", "array-contains", CHARLIE_UID).get()
  );
  if (charlieTimelineSnap.size !== 0) {
    throw new Error(`Expected 0 timeline docs for outsider Charlie, got ${charlieTimelineSnap.size}`);
  }

  // Timeline events are strictly append-only (no update/delete even by participants)
  await assertFails(
    aliceDb.collection("tasks").doc("task_1").collection("events").doc("ev_created").update({
      summary: "Tampered history",
    })
  );
  await assertFails(
    aliceDb.collection("tasks").doc("task_1").collection("events").doc("ev_created").delete()
  );

  // Forged actorUid on timeline event rejected
  await assertFails(
    bobDb.collection("tasks").doc("task_1").collection("events").doc("ev_forged").set({
      taskId: "task_1",
      groupId: "grp_1",
      eventType: "OPENED",
      actorUid: ALICE_UID,
      actorName: "Alice",
      summary: "Forged actor",
      participantUids: [ALICE_UID, BOB_UID],
      createdAt: pastDate(5000),
    })
  );

  // Action 0: Bob silently records firstOpenedAt + OPENED timeline event ONCE
  const openTs = pastDate(5000);
  const openBatch = bobDb.batch();
  openBatch.update(bobDb.collection("tasks").doc("task_1"), {
    firstOpenedAt: openTs,
    updatedAt: openTs,
  });
  openBatch.set(bobDb.collection("tasks").doc("task_1").collection("events").doc("ev_opened"), {
    taskId: "task_1",
    groupId: "grp_1",
    eventType: "OPENED",
    actorUid: BOB_UID,
    actorName: "Bob",
    summary: "Bob opened task details",
    participantUids: [ALICE_UID, BOB_UID],
    createdAt: openTs,
  });
  await assertSucceeds(openBatch.commit());

  // Second firstOpenedAt write MUST be rejected (one-shot guard)
  await assertFails(
    bobDb.collection("tasks").doc("task_1").update({
      firstOpenedAt: pastDate(4000),
      updatedAt: pastDate(4000),
    })
  );

  // allowRefusal=false blocks refusal and reschedule proposals
  await assertFails(
    bobDb.collection("tasks").doc("task_1").update({
      status: "REFUSED",
      refusedAt: pastDate(3500),
      refusalReason: "Too busy",
      responseTimeMinutes: 10,
      updatedAt: pastDate(3500),
    })
  );
  await assertFails(
    bobDb.collection("tasks").doc("task_1").update({
      status: "RESCHEDULE_PROPOSED",
      proposedDueAt: futureDate(14400000),
      proposedReason: "Need 2 more hours",
      lastRescheduleProposedAt: pastDate(3500),
      rescheduleCount: 1,
      responseTimeMinutes: 10,
      updatedAt: pastDate(3500),
    })
  );

  // Action 5: Assigner sends manual nudge with nudgeCount + NUDGED timeline event
  const nudgeTs = pastDate(3000);
  const nudgeBatch = aliceDb.batch();
  nudgeBatch.update(aliceDb.collection("tasks").doc("task_1"), {
    lastNudgeAt: serverTimestamp(),
    nudgeCount: 1,
    updatedAt: nudgeTs,
  });
  nudgeBatch.set(aliceDb.collection("tasks").doc("task_1").collection("events").doc("ev_nudge"), {
    taskId: "task_1",
    groupId: "grp_1",
    eventType: "NUDGED",
    actorUid: ALICE_UID,
    actorName: "Alice",
    summary: "Alice sent nudge #1",
    note: "Needs to be ready before standup!",
    participantUids: [ALICE_UID, BOB_UID],
    createdAt: nudgeTs,
  });
  await assertSucceeds(nudgeBatch.commit());

  // Action 1: Assignee completes task atomically with metrics, timeline, activity, group counter, and own user streak
  const doneTs = pastDate(1500);
  const completeBatch = bobDb.batch();
  completeBatch.update(bobDb.collection("tasks").doc("task_1"), {
    status: "COMPLETED",
    completedAt: doneTs,
    completionDeltaMinutes: 118,
    responseTimeMinutes: 1,
    updatedAt: doneTs,
  });
  completeBatch.set(bobDb.collection("tasks").doc("task_1").collection("events").doc("ev_done"), {
    taskId: "task_1",
    groupId: "grp_1",
    eventType: "COMPLETED",
    actorUid: BOB_UID,
    actorName: "Bob",
    summary: 'Bob completed "Finish sprint slides" (1h 58m early)',
    participantUids: [ALICE_UID, BOB_UID],
    createdAt: doneTs,
  });
  completeBatch.set(bobDb.collection("activity").doc("act_done"), {
    recipientUid: ALICE_UID,
    actorUid: BOB_UID,
    actorName: "Bob",
    groupId: "grp_1",
    groupName: "Launch Squad",
    taskId: "task_1",
    taskTitle: "Finish sprint slides",
    importance: "HIGH",
    notifyImmediately: true,
    eventType: "TASK_COMPLETED",
    message: 'Bob completed "Finish sprint slides" (1h 58m early)',
    read: false,
    createdAt: doneTs,
  });
  completeBatch.update(bobDb.collection("groups").doc("grp_1"), {
    totalTasksCompleted: 1,
    lastActivityAt: doneTs,
    lastActivitySummary: 'Bob completed "Finish sprint slides"',
    updatedAt: doneTs,
  });
  completeBatch.update(bobDb.collection("users").doc(BOB_UID), {
    totalTasksCompleted: 1,
    onTimeCompletedCount: 1,
    currentStreak: 1,
    bestStreak: 1,
    lastCompletedAt: doneTs,
    totalResponseTimeMinutes: 1,
    responseCount: 1,
    lastActiveAt: doneTs,
    updatedAt: doneTs,
  });
  await assertSucceeds(completeBatch.commit());

  // Terminal state lock: neither assigner nor assignee can mutate status/title after COMPLETED
  await assertFails(
    aliceDb.collection("tasks").doc("task_1").update({
      title: "Tampered after completion",
      status: "PENDING",
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    bobDb.collection("tasks").doc("task_1").update({
      status: "REFUSED",
      updatedAt: pastDate(500),
    })
  );
});

test("Tasks & Timeline: reschedule propose/approve, refusal, and reassignment with 3-participant timeline", async () => {
  await seedGroupWithMembers("grp_2", "REF456", "SQUAD", [ALICE_UID, BOB_UID, CHARLIE_UID], {
    [ALICE_UID]: "Alice",
    [BOB_UID]: "Bob",
    [CHARLIE_UID]: "Charlie",
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const origDue = futureDate(3600000);
  const taskPayload = buildValidTaskPayload({
    groupId: "grp_2",
    groupName: "Launch Squad",
    title: "Buy groceries",
    originalDueAt: origDue,
    dueAt: origDue,
    allowRefusal: true,
  });

  await assertSucceeds(aliceDb.collection("tasks").doc("task_ref").set(taskPayload));

  // Action 3: Bob proposes reschedule with rescheduleCount + timeline
  const proposedDue = futureDate(10800000);
  const propTs = pastDate(4000);
  const propBatch = bobDb.batch();
  propBatch.update(bobDb.collection("tasks").doc("task_ref"), {
    status: "RESCHEDULE_PROPOSED",
    proposedDueAt: proposedDue,
    proposedReason: "Stuck in class until 6 PM",
    lastRescheduleProposedAt: propTs,
    rescheduleCount: 1,
    responseTimeMinutes: 2,
    updatedAt: propTs,
  });
  propBatch.set(bobDb.collection("tasks").doc("task_ref").collection("events").doc("ev_prop"), {
    taskId: "task_ref",
    groupId: "grp_2",
    eventType: "RESCHEDULE_PROPOSED",
    actorUid: BOB_UID,
    actorName: "Bob",
    summary: "Bob suggested a new due time",
    note: "Stuck in class until 6 PM",
    previousDueAt: origDue,
    newDueAt: proposedDue,
    participantUids: [ALICE_UID, BOB_UID],
    createdAt: propTs,
  });
  await assertSucceeds(propBatch.commit());

  // Action 4: Alice approves reschedule with lastRescheduleResolvedAt
  const resolveTs = pastDate(3000);
  const approveBatch = aliceDb.batch();
  approveBatch.update(aliceDb.collection("tasks").doc("task_ref"), {
    status: "PENDING",
    dueAt: proposedDue,
    proposedDueAt: null,
    proposedReason: null,
    lastRescheduleResolvedAt: resolveTs,
    updatedAt: resolveTs,
  });
  approveBatch.set(aliceDb.collection("tasks").doc("task_ref").collection("events").doc("ev_app"), {
    taskId: "task_ref",
    groupId: "grp_2",
    eventType: "RESCHEDULE_APPROVED",
    actorUid: ALICE_UID,
    actorName: "Alice",
    summary: "Alice approved new due time",
    previousDueAt: origDue,
    newDueAt: proposedDue,
    participantUids: [ALICE_UID, BOB_UID],
    createdAt: resolveTs,
  });
  await assertSucceeds(approveBatch.commit());

  // Action 2: Bob refuses task
  const refTs = pastDate(2000);
  const refuseBatch = bobDb.batch();
  refuseBatch.update(bobDb.collection("tasks").doc("task_ref"), {
    status: "REFUSED",
    refusedAt: refTs,
    refusalReason: "Store is closed",
    responseTimeMinutes: 2,
    updatedAt: refTs,
  });
  refuseBatch.set(bobDb.collection("tasks").doc("task_ref").collection("events").doc("ev_ref"), {
    taskId: "task_ref",
    groupId: "grp_2",
    eventType: "REFUSED",
    actorUid: BOB_UID,
    actorName: "Bob",
    summary: 'Bob refused "Buy groceries"',
    note: "Store is closed",
    participantUids: [ALICE_UID, BOB_UID],
    createdAt: refTs,
  });
  await assertSucceeds(refuseBatch.commit());

  // Action 6: Alice reassigns refused task to Charlie + resets firstOpenedAt + logs REASSIGNED timeline + TASK_REASSIGNED activity
  const reassTs = pastDate(1000);
  const newDue = futureDate(18000000);
  const reassignBatch = aliceDb.batch();
  reassignBatch.update(aliceDb.collection("tasks").doc("task_ref"), {
    assigneeId: CHARLIE_UID,
    assigneeName: "Charlie",
    dueAt: newDue,
    status: "PENDING",
    firstOpenedAt: null,
    refusalReason: null,
    refusedAt: null,
    proposedDueAt: null,
    proposedReason: null,
    reassignedAt: serverTimestamp(),
    reassignmentCount: 1,
    updatedAt: reassTs,
  });
  reassignBatch.set(aliceDb.collection("tasks").doc("task_ref").collection("events").doc("ev_reass"), {
    taskId: "task_ref",
    groupId: "grp_2",
    eventType: "REASSIGNED",
    actorUid: ALICE_UID,
    actorName: "Alice",
    summary: 'Alice reassigned "Buy groceries" to Charlie',
    previousDueAt: proposedDue,
    newDueAt: newDue,
    targetUid: CHARLIE_UID,
    targetName: "Charlie",
    participantUids: [ALICE_UID, BOB_UID, CHARLIE_UID],
    createdAt: reassTs,
  });
  reassignBatch.set(aliceDb.collection("activity").doc("act_reass"), {
    recipientUid: CHARLIE_UID,
    actorUid: ALICE_UID,
    actorName: "Alice",
    groupId: "grp_2",
    groupName: "Launch Squad",
    taskId: "task_ref",
    taskTitle: "Buy groceries",
    importance: "HIGH",
    notifyImmediately: true,
    eventType: "TASK_REASSIGNED",
    message: 'Alice reassigned "Buy groceries" to you',
    read: false,
    createdAt: reassTs,
  });
  await assertSucceeds(reassignBatch.commit());

  // Charlie can now read the reassigned task, its REASSIGNED event, and the TASK_REASSIGNED alert
  await assertSucceeds(charlieDb.collection("tasks").doc("task_ref").get());
  await assertSucceeds(
    charlieDb.collection("tasks").doc("task_ref").collection("events")
      .where("participantUids", "array-contains", CHARLIE_UID).get()
  );
  await assertSucceeds(charlieDb.collection("activity").doc("act_reass").get());
});

// --- 4. SOFT-DELETE ARCHIVAL, TERMINAL LOCK & HARD DELETE DENIAL ---

test("Tasks: hard delete is ALWAYS denied; soft-delete archives task, locks mutations, and notifies assignee", async () => {
  await seedGroupWithMembers("grp_del", "DEL888", "DUO", [ALICE_UID, BOB_UID], {
    [ALICE_UID]: "Alice",
    [BOB_UID]: "Bob",
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("tasks").doc("task_del_1").set(
      buildValidTaskPayload({
        groupId: "grp_del",
        groupName: "Study Duo",
        title: "Draft slide deck",
      })
    )
  );

  // Hard delete is ALWAYS forbidden (even by assigner)
  await assertFails(aliceDb.collection("tasks").doc("task_del_1").delete());
  await assertFails(bobDb.collection("tasks").doc("task_del_1").delete());

  // Assignee CANNOT soft-delete an active PENDING task while still in the team
  await assertFails(
    bobDb.collection("tasks").doc("task_del_1").update({
      deleted: true,
      deletedAt: pastDate(2000),
      deletedByUid: BOB_UID,
      deletedByName: "Bob",
      updatedAt: pastDate(2000),
    })
  );

  // Assigner atomically soft-deletes task + SOFT_DELETED timeline + TASK_DELETED activity + group counter
  const delTs = pastDate(1000);
  const softDelBatch = aliceDb.batch();
  softDelBatch.update(aliceDb.collection("tasks").doc("task_del_1"), {
    deleted: true,
    deletedAt: delTs,
    deletedByUid: ALICE_UID,
    deletedByName: "Alice",
    updatedAt: delTs,
  });
  softDelBatch.set(aliceDb.collection("tasks").doc("task_del_1").collection("events").doc("ev_del"), {
    taskId: "task_del_1",
    groupId: "grp_del",
    eventType: "SOFT_DELETED",
    actorUid: ALICE_UID,
    actorName: "Alice",
    summary: 'Alice archived & deleted "Draft slide deck"',
    participantUids: [ALICE_UID, BOB_UID],
    createdAt: delTs,
  });
  softDelBatch.set(aliceDb.collection("activity").doc("act_del_1"), {
    recipientUid: BOB_UID,
    actorUid: ALICE_UID,
    actorName: "Alice",
    groupId: "grp_del",
    groupName: "Study Duo",
    taskId: "task_del_1",
    taskTitle: "Draft slide deck",
    importance: "HIGH",
    notifyImmediately: true,
    eventType: "TASK_DELETED",
    message: 'Alice deleted task "Draft slide deck"',
    read: false,
    createdAt: delTs,
  });
  softDelBatch.update(aliceDb.collection("groups").doc("grp_del"), {
    totalTasksDeleted: 1,
    lastActivityAt: delTs,
    lastActivitySummary: 'Alice deleted "Draft slide deck"',
    updatedAt: delTs,
  });
  await assertSucceeds(softDelBatch.commit());

  // Both assigner and assignee can STILL read the soft-deleted task & its timeline for history!
  await assertSucceeds(aliceDb.collection("tasks").doc("task_del_1").get());
  await assertSucceeds(bobDb.collection("tasks").doc("task_del_1").get());
  await assertSucceeds(
    bobDb.collection("tasks").doc("task_del_1").collection("events")
      .where("participantUids", "array-contains", BOB_UID).get()
  );

  // Soft-deleted task is permanently locked against ALL further updates
  await assertFails(
    bobDb.collection("tasks").doc("task_del_1").update({
      status: "COMPLETED",
      completedAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    aliceDb.collection("tasks").doc("task_del_1").update({
      lastNudgeAt: pastDate(500),
      nudgeCount: 1,
      updatedAt: pastDate(500),
    })
  );
});

test("Tasks: assignee can soft-delete COMPLETED tasks, or PENDING tasks after leaving the team", async () => {
  await seedGroupWithMembers("grp_leave", "LVE777", "DUO", [ALICE_UID, BOB_UID], {
    [ALICE_UID]: "Alice",
    [BOB_UID]: "Bob",
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("tasks").doc("task_comp").set(
      buildValidTaskPayload({
        groupId: "grp_leave",
        groupName: "Study Duo",
        title: "Read chapter 3",
      })
    )
  );
  await assertSucceeds(
    aliceDb.collection("tasks").doc("task_left").set(
      buildValidTaskPayload({
        groupId: "grp_leave",
        groupName: "Study Duo",
        title: "Return library books",
      })
    )
  );

  // Complete task_comp -> Bob CAN soft-delete it
  await assertSucceeds(
    bobDb.collection("tasks").doc("task_comp").update({
      status: "COMPLETED",
      completedAt: pastDate(3000),
      completionDeltaMinutes: 50,
      responseTimeMinutes: 1,
      updatedAt: pastDate(3000),
    })
  );
  await assertSucceeds(
    bobDb.collection("tasks").doc("task_comp").update({
      deleted: true,
      deletedAt: pastDate(2500),
      deletedByUid: BOB_UID,
      deletedByName: "Bob",
      updatedAt: pastDate(2500),
    })
  );

  // While still in grp_leave, Bob CANNOT soft-delete PENDING task_left
  await assertFails(
    bobDb.collection("tasks").doc("task_left").update({
      deleted: true,
      deletedAt: pastDate(2000),
      deletedByUid: BOB_UID,
      deletedByName: "Bob",
      updatedAt: pastDate(2000),
    })
  );

  // Bob leaves grp_leave -> now he CAN soft-delete task_left
  await assertSucceeds(
    bobDb.collection("groups").doc("grp_leave").update({
      memberUids: [ALICE_UID],
      lastActivityAt: pastDate(1500),
      lastActivitySummary: "Bob left Study Duo",
      updatedAt: pastDate(1500),
    })
  );
  await assertSucceeds(
    bobDb.collection("tasks").doc("task_left").update({
      deleted: true,
      deletedAt: pastDate(1000),
      deletedByUid: BOB_UID,
      deletedByName: "Bob",
      updatedAt: pastDate(1000),
    })
  );
});

test("Tasks & Groups: solo team cannot assign tasks, and owner can delete group card", async () => {
  await seedGroupWithMembers("grp_solo", "SOLO11", "DUO", [ALICE_UID], {
    [ALICE_UID]: "Alice",
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertFails(
    aliceDb.collection("tasks").doc("task_solo_fail").set(
      buildValidTaskPayload({
        groupId: "grp_solo",
        groupName: "Study Duo",
        assigneeId: ALICE_UID,
        assigneeName: "Alice",
      })
    )
  );

  await assertFails(bobDb.collection("groups").doc("grp_solo").delete());

  const delBatch = aliceDb.batch();
  delBatch.delete(aliceDb.collection("groups").doc("grp_solo"));
  delBatch.delete(aliceDb.collection("invites").doc("SOLO11"));
  await assertSucceeds(delBatch.commit());
});

// --- 5. ACTIVITY EVENTS (READ RECEIPT TIMESTAMP & ANTI-SPAM) ---

test("Activity: member sends alert, outsider spam fails, recipient reads with readAt timestamp & deletes", async () => {
  await seedGroupWithMembers("grp_act", "ACT777", "DUO", [ALICE_UID, BOB_UID], {
    [ALICE_UID]: "Alice",
    [BOB_UID]: "Bob",
  });
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("tasks").doc("task_1").set(
      buildValidTaskPayload({
        groupId: "grp_act",
        groupName: "Study Duo",
        title: "Read Chapter 4",
      })
    );
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = pastDate(4000);

  await assertSucceeds(
    aliceDb.collection("activity").doc("evt_1").set({
      recipientUid: BOB_UID,
      actorUid: ALICE_UID,
      actorName: "Alice",
      groupId: "grp_act",
      groupName: "Study Duo",
      taskId: "task_1",
      taskTitle: "Read Chapter 4",
      importance: "MEDIUM",
      notifyImmediately: true,
      eventType: "TASK_ASSIGNED",
      message: "Alice assigned 'Read Chapter 4' to you",
      read: false,
      createdAt: now,
    })
  );

  // Outsider Charlie cannot spam Bob
  await assertFails(
    charlieDb.collection("activity").doc("evt_spam").set({
      recipientUid: BOB_UID,
      actorUid: CHARLIE_UID,
      actorName: "Charlie",
      groupId: "grp_act",
      groupName: "Study Duo",
      taskId: "task_1",
      taskTitle: "Spam",
      eventType: "MANUAL_NUDGE",
      message: "Spam alert",
      read: false,
      createdAt: now,
    })
  );

  await assertSucceeds(bobDb.collection("activity").where("recipientUid", "==", BOB_UID).get());
  await assertFails(bobDb.collection("activity").get());
  await assertFails(aliceDb.collection("activity").doc("evt_1").get());

  // Mark read with server readAt timestamp
  await assertSucceeds(
    bobDb.collection("activity").doc("evt_1").update({
      read: true,
      readAt: pastDate(1000),
    })
  );

  // Recipient deletes notification
  await assertSucceeds(bobDb.collection("activity").doc("evt_1").delete());
});

// --- 6. FCM TOKEN VALIDATION & ISOLATION ---

test("Users: optional fcmToken create/update/clear, 512-char bound, type safety & PII isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = pastDate(5000);

  // Create with valid fcmToken succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      fcmToken: "fcm_valid_token_001",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Create with oversized (>512) or non-string fcmToken fails
  await assertFails(
    charlieDb.collection("users").doc(CHARLIE_UID).set({
      uid: CHARLIE_UID,
      displayName: "Charlie",
      email: "charlie@example.com",
      fcmToken: "a".repeat(513),
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    charlieDb.collection("users").doc(CHARLIE_UID).set({
      uid: CHARLIE_UID,
      displayName: "Charlie",
      email: "charlie@example.com",
      fcmToken: 12345,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Update fcmToken at exact 512-char boundary succeeds; >512 & non-string fail
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      fcmToken: "t".repeat(512),
      updatedAt: pastDate(3000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      fcmToken: "t".repeat(513),
      updatedAt: pastDate(2500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      fcmToken: { token: "bad" },
      updatedAt: pastDate(2500),
    })
  );

  // Clearing fcmToken to null succeeds (e.g. token invalidation/sign-out)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      fcmToken: null,
      updatedAt: pastDate(2000),
    })
  );

  // Cross-user read/update of fcmToken remains blocked
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      fcmToken: "hijacked_token",
      updatedAt: pastDate(1000),
    })
  );
});

// --- 7. TASK EDITING (EDITED / TASK_EDITED) & ACTION 6 TAMPER GUARDS ---

test("Tasks & Timeline: assigner edit logs EDITED + TASK_EDITED, preserves firstOpenedAt, and blocks field tampering", async () => {
  await seedGroupWithMembers("grp_edit", "EDT123", "SQUAD", [ALICE_UID, BOB_UID, CHARLIE_UID], {
    [ALICE_UID]: "Alice",
    [BOB_UID]: "Bob",
    [CHARLIE_UID]: "Charlie",
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const createTs = pastDate(12000);
  const origDue = futureDate(3600000);

  await assertSucceeds(
    aliceDb.collection("tasks").doc("task_edit_1").set(
      buildValidTaskPayload({
        groupId: "grp_edit",
        groupName: "Launch Squad",
        dueAt: origDue,
        originalDueAt: origDue,
        createdAt: createTs,
        updatedAt: createTs,
      })
    )
  );

  // Bob opens the task once -> sets firstOpenedAt
  const openTs = pastDate(10000);
  await assertSucceeds(
    bobDb.collection("tasks").doc("task_edit_1").update({
      firstOpenedAt: openTs,
      updatedAt: openTs,
    })
  );

  // Bob proposes a reschedule
  const propDue = futureDate(7200000);
  await assertSucceeds(
    bobDb.collection("tasks").doc("task_edit_1").update({
      status: "RESCHEDULE_PROPOSED",
      proposedDueAt: propDue,
      proposedReason: "Need an extra hour",
      lastRescheduleProposedAt: pastDate(8000),
      rescheduleCount: 1,
      responseTimeMinutes: 1,
      updatedAt: pastDate(8000),
    })
  );

  // Pure edit CANNOT reset firstOpenedAt to null or forge a timestamp
  await assertFails(
    aliceDb.collection("tasks").doc("task_edit_1").update({
      title: "Edited title",
      status: "PENDING",
      firstOpenedAt: null,
      proposedDueAt: null,
      proposedReason: null,
      updatedAt: pastDate(6000),
    })
  );
  await assertFails(
    aliceDb.collection("tasks").doc("task_edit_1").update({
      title: "Edited title",
      status: "PENDING",
      firstOpenedAt: pastDate(9000),
      updatedAt: pastDate(6000),
    })
  );
  // Cannot spoof reassignment on RESCHEDULE_PROPOSED task with same assignee to wipe firstOpenedAt
  await assertFails(
    aliceDb.collection("tasks").doc("task_edit_1").update({
      title: "Edited title",
      status: "PENDING",
      firstOpenedAt: null,
      reassignedAt: pastDate(6000),
      updatedAt: pastDate(6000),
    })
  );

  // Assigner CANNOT forge refusal/proposal fields or corrupt notifyImmediately type
  await assertFails(
    aliceDb.collection("tasks").doc("task_edit_1").update({
      status: "PENDING",
      refusalReason: "Forged refusal",
      updatedAt: pastDate(6000),
    })
  );
  await assertFails(
    aliceDb.collection("tasks").doc("task_edit_1").update({
      status: "PENDING",
      refusedAt: pastDate(6500),
      updatedAt: pastDate(6000),
    })
  );
  await assertFails(
    aliceDb.collection("tasks").doc("task_edit_1").update({
      status: "PENDING",
      proposedReason: "Forged proposal",
      updatedAt: pastDate(6000),
    })
  );
  await assertFails(
    aliceDb.collection("tasks").doc("task_edit_1").update({
      status: "PENDING",
      notifyImmediately: "yes",
      updatedAt: pastDate(6000),
    })
  );

  // Valid assigner edit (preserving firstOpenedAt) + EDITED timeline + TASK_EDITED activity
  const editTs = pastDate(5000);
  const editedDue = futureDate(10800000);
  const editBatch = aliceDb.batch();
  editBatch.update(aliceDb.collection("tasks").doc("task_edit_1"), {
    title: "Finalize sprint slides",
    description: "Include Q4 metrics & timeline",
    importance: "URGENT",
    category: "STUDY",
    cadence: "DAILY",
    dueAt: editedDue,
    allowRefusal: false,
    notifyImmediately: false,
    persistentOverdueEnabled: true,
    overdueIntervalMinutes: 30,
    overdueNudgeMessage: "Updated priority!",
    assigneeId: BOB_UID,
    assigneeName: "Bob",
    status: "PENDING",
    refusalReason: null,
    refusedAt: null,
    proposedDueAt: null,
    proposedReason: null,
    updatedAt: editTs,
  });
  editBatch.set(aliceDb.collection("tasks").doc("task_edit_1").collection("events").doc("ev_edit_1"), {
    taskId: "task_edit_1",
    groupId: "grp_edit",
    eventType: "EDITED",
    actorUid: ALICE_UID,
    actorName: "Alice",
    summary: 'Alice updated "Finalize sprint slides"',
    note: "Include Q4 metrics & timeline",
    previousDueAt: origDue,
    newDueAt: editedDue,
    targetUid: BOB_UID,
    targetName: "Bob",
    participantUids: [ALICE_UID, BOB_UID],
    createdAt: editTs,
  });
  editBatch.set(aliceDb.collection("activity").doc("act_edit_1"), {
    recipientUid: BOB_UID,
    actorUid: ALICE_UID,
    actorName: "Alice",
    groupId: "grp_edit",
    groupName: "Launch Squad",
    taskId: "task_edit_1",
    taskTitle: "Finalize sprint slides",
    importance: "URGENT",
    notifyImmediately: false,
    eventType: "TASK_EDITED",
    message: 'Alice updated "Finalize sprint slides"',
    read: false,
    createdAt: editTs,
  });
  await assertSucceeds(editBatch.commit());

  const editedSnap = await aliceDb.collection("tasks").doc("task_edit_1").get();
  if (!editedSnap.data().firstOpenedAt) {
    throw new Error("Expected firstOpenedAt to remain preserved after pure edit");
  }

  // Reassigning during edit to Charlie CANNOT forge non-null firstOpenedAt
  await assertFails(
    aliceDb.collection("tasks").doc("task_edit_1").update({
      assigneeId: CHARLIE_UID,
      assigneeName: "Charlie",
      status: "PENDING",
      firstOpenedAt: pastDate(4000),
      reassignedAt: pastDate(4000),
      reassignmentCount: 1,
      updatedAt: pastDate(4000),
    })
  );

  // Reassigning during edit to Charlie WITH firstOpenedAt: null succeeds
  await assertSucceeds(
    aliceDb.collection("tasks").doc("task_edit_1").update({
      assigneeId: CHARLIE_UID,
      assigneeName: "Charlie",
      status: "PENDING",
      firstOpenedAt: null,
      reassignedAt: pastDate(3000),
      reassignmentCount: 1,
      updatedAt: pastDate(3000),
    })
  );

  // Cannot decrement reassignmentCount or wipe reassignedAt to null
  await assertFails(
    aliceDb.collection("tasks").doc("task_edit_1").update({
      reassignmentCount: 0,
      updatedAt: pastDate(2000),
    })
  );
  await assertFails(
    aliceDb.collection("tasks").doc("task_edit_1").update({
      reassignedAt: null,
      updatedAt: pastDate(2000),
    })
  );

  // Non-owner assigner who left the Squad CANNOT edit or reassign their old task
  await seedGroupWithMembers("grp_left_asg", "ASG999", "SQUAD", [BOB_UID, ALICE_UID, CHARLIE_UID], {
    [BOB_UID]: "Bob",
    [ALICE_UID]: "Alice",
    [CHARLIE_UID]: "Charlie",
  });
  await assertSucceeds(
    aliceDb.collection("tasks").doc("task_left_asg").set(
      buildValidTaskPayload({
        groupId: "grp_left_asg",
        assignerId: ALICE_UID,
        assigneeId: CHARLIE_UID,
        assigneeName: "Charlie",
      })
    )
  );
  await assertSucceeds(
    aliceDb.collection("groups").doc("grp_left_asg").update({
      memberUids: [BOB_UID, CHARLIE_UID],
      updatedAt: pastDate(1500),
    })
  );
  await assertFails(
    aliceDb.collection("tasks").doc("task_left_asg").update({
      title: "Post-leave edit attempt",
      updatedAt: pastDate(1000),
    })
  );
});

// --- 8. AUDIT HARDENING: DUO REASSIGN, ANTI-EVICTION, INVITE BINDING, TIMELINE LOCK & ATOMIC LEAVE ---

test("Hardening: Duo REFUSED reassign, leave anti-eviction, cross-bound invite, post-delete timeline lock, and atomic leave soft-delete", async () => {
  await seedGroupWithMembers("grp_duo_h", "DUO777", "DUO", [ALICE_UID, BOB_UID], {
    [ALICE_UID]: "Alice",
    [BOB_UID]: "Bob",
  });
  await seedGroupWithMembers("grp_sqd_h", "SQD777", "SQUAD", [ALICE_UID, BOB_UID, CHARLIE_UID], {
    [ALICE_UID]: "Alice",
    [BOB_UID]: "Bob",
    [CHARLIE_UID]: "Charlie",
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();

  // 1. Duo reassign to same assignee (Bob) after REFUSED succeeds and resets firstOpenedAt
  await assertSucceeds(
    aliceDb.collection("tasks").doc("task_duo_reass").set(
      buildValidTaskPayload({
        groupId: "grp_duo_h",
        groupName: "Study Duo",
        allowRefusal: true,
      })
    )
  );
  await assertSucceeds(
    bobDb.collection("tasks").doc("task_duo_reass").update({
      firstOpenedAt: pastDate(5000),
      updatedAt: pastDate(5000),
    })
  );
  await assertSucceeds(
    bobDb.collection("tasks").doc("task_duo_reass").update({
      status: "REFUSED",
      refusedAt: pastDate(4000),
      refusalReason: "Not today",
      responseTimeMinutes: 1,
      updatedAt: pastDate(4000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("tasks").doc("task_duo_reass").update({
      assigneeId: BOB_UID,
      assigneeName: "Bob",
      dueAt: futureDate(14400000),
      status: "PENDING",
      firstOpenedAt: null,
      refusalReason: null,
      refusedAt: null,
      proposedDueAt: null,
      proposedReason: null,
      reassignedAt: serverTimestamp(),
      reassignmentCount: 1,
      updatedAt: pastDate(3000),
    })
  );

  // 2. Group leave duplicate UID eviction attack fails; valid leave succeeds
  await assertFails(
    bobDb.collection("groups").doc("grp_sqd_h").update({
      memberUids: [ALICE_UID, ALICE_UID],
      updatedAt: pastDate(2500),
    })
  );
  await assertSucceeds(
    bobDb.collection("groups").doc("grp_sqd_h").update({
      memberUids: [ALICE_UID, CHARLIE_UID],
      updatedAt: pastDate(2400),
    })
  );

  // 3. Spoofed invite pointing to someone else's group or group referencing existing invite fails
  await assertFails(
    charlieDb.collection("invites").doc("SPOOF1").set({
      inviteCode: "SPOOF1",
      groupId: "grp_duo_h",
      groupName: "Study Duo",
      groupType: "DUO",
      maxMembers: 2,
      ownerId: CHARLIE_UID,
      createdAt: pastDate(2000),
    })
  );
  await assertFails(
    charlieDb.collection("groups").doc("grp_spoof_2").set({
      name: "Spoof Group",
      type: "DUO",
      maxMembers: 2,
      ownerId: CHARLIE_UID,
      memberUids: [CHARLIE_UID],
      memberNames: { [CHARLIE_UID]: "Charlie" },
      inviteCode: "DUO777",
      createdAt: pastDate(2000),
      updatedAt: pastDate(2000),
    })
  );

  // 4. Outsider cannot be added to non-reassign/non-edit timeline events; post-soft-delete timeline append blocked
  await assertFails(
    aliceDb.collection("tasks").doc("task_duo_reass").collection("events").doc("ev_leak").set({
      taskId: "task_duo_reass",
      groupId: "grp_duo_h",
      eventType: "NUDGED",
      actorUid: ALICE_UID,
      actorName: "Alice",
      summary: "Alice sent nudge",
      participantUids: [ALICE_UID, BOB_UID, CHARLIE_UID],
      createdAt: pastDate(2000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("tasks").doc("task_duo_reass").update({
      deleted: true,
      deletedAt: pastDate(1500),
      deletedByUid: ALICE_UID,
      deletedByName: "Alice",
      updatedAt: pastDate(1500),
    })
  );
  await assertFails(
    aliceDb.collection("tasks").doc("task_duo_reass").collection("events").doc("ev_after_del").set({
      taskId: "task_duo_reass",
      groupId: "grp_duo_h",
      eventType: "EDITED",
      actorUid: ALICE_UID,
      actorName: "Alice",
      summary: "Edited after soft delete",
      participantUids: [ALICE_UID, BOB_UID],
      createdAt: pastDate(1200),
    })
  );

  // 5. Atomic single-batch leaveGroup + assignee soft-delete of PENDING task succeeds
  await assertSucceeds(
    aliceDb.collection("tasks").doc("task_atomic_leave").set(
      buildValidTaskPayload({
        groupId: "grp_duo_h",
        groupName: "Study Duo",
      })
    )
  );
  const leaveDelTs = pastDate(1000);
  const atomicLeaveBatch = bobDb.batch();
  atomicLeaveBatch.update(bobDb.collection("groups").doc("grp_duo_h"), {
    memberUids: [ALICE_UID],
    lastActivityAt: leaveDelTs,
    lastActivitySummary: "Bob left Study Duo",
    updatedAt: leaveDelTs,
  });
  atomicLeaveBatch.update(bobDb.collection("tasks").doc("task_atomic_leave"), {
    deleted: true,
    deletedAt: leaveDelTs,
    deletedByUid: BOB_UID,
    deletedByName: "Bob",
    updatedAt: leaveDelTs,
  });
  await assertSucceeds(atomicLeaveBatch.commit());
});

// --- 9. AUDIT HARDENING: ANTI-SPAM, COOLDOWN, ROLE-SCOPED TIMELINE, CAPS, COUNTERS & NAMES ---

test("Hardening (Activity): rejects self-spam, bad eventType, fake/empty/mismatched taskId & spoofed role; allows team-scoped empty taskId", async () => {
  await seedGroupWithMembers("grp_a1", "ACT111", "SQUAD", [ALICE_UID, BOB_UID], {
    [ALICE_UID]: "Alice",
    [BOB_UID]: "Bob",
  });
  await seedGroupWithMembers("grp_a2", "ACT222", "SQUAD", [ALICE_UID, BOB_UID], {
    [ALICE_UID]: "Alice",
    [BOB_UID]: "Bob",
  });
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("tasks").doc("task_a1").set(
      buildValidTaskPayload({ groupId: "grp_a1", groupName: "Launch Squad" })
    );
    await db.collection("tasks").doc("task_a2").set(
      buildValidTaskPayload({ groupId: "grp_a2", groupName: "Launch Squad" })
    );
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate(3000);

  const base = {
    recipientUid: BOB_UID,
    actorUid: ALICE_UID,
    actorName: "Alice",
    groupId: "grp_a1",
    groupName: "Launch Squad",
    taskId: "task_a1",
    taskTitle: "Finish sprint slides",
    importance: "HIGH",
    notifyImmediately: true,
    eventType: "TASK_ASSIGNED",
    message: "Alice assigned task",
    read: false,
    createdAt: now,
  };

  // Self-notification spam rejected
  await assertFails(
    aliceDb.collection("activity").doc("act_self").set({
      ...base,
      recipientUid: ALICE_UID,
    })
  );

  // Unknown eventType rejected
  await assertFails(
    aliceDb.collection("activity").doc("act_bad_type").set({
      ...base,
      eventType: "FAKE_EVENT",
    })
  );

  // Task-scoped with empty taskId rejected
  await assertFails(
    aliceDb.collection("activity").doc("act_empty_task").set({
      ...base,
      taskId: "",
    })
  );

  // Task-scoped with nonexistent taskId rejected
  await assertFails(
    aliceDb.collection("activity").doc("act_missing_task").set({
      ...base,
      taskId: "does_not_exist",
    })
  );

  // Task-scoped referencing task in another group rejected
  await assertFails(
    aliceDb.collection("activity").doc("act_wrong_grp").set({
      ...base,
      taskId: "task_a2",
    })
  );

  // Spoofed role: assignee sending assigner-only MANUAL_NUDGE rejected
  await assertFails(
    bobDb.collection("activity").doc("act_spoof_role").set({
      ...base,
      actorUid: BOB_UID,
      actorName: "Bob",
      recipientUid: ALICE_UID,
      eventType: "MANUAL_NUDGE",
    })
  );

  // Non-boolean notifyImmediately rejected; omitted and false allowed
  await assertFails(
    aliceDb.collection("activity").doc("act_bad_notify").set({
      ...base,
      notifyImmediately: "true",
    })
  );
  await assertSucceeds(
    aliceDb.collection("activity").doc("act_quiet").set({
      ...base,
      notifyImmediately: false,
    })
  );
  const { notifyImmediately: _omitted, ...withoutNotify } = base;
  await assertSucceeds(
    aliceDb.collection("activity").doc("act_no_notify").set(withoutNotify)
  );

  // Team-scoped GROUP_JOINED / MEMBER_LEFT allow empty taskId OR groupId, reject random taskId
  await assertSucceeds(
    bobDb.collection("activity").doc("act_team_empty").set({
      ...base,
      actorUid: BOB_UID,
      actorName: "Bob",
      recipientUid: ALICE_UID,
      eventType: "GROUP_JOINED",
      taskId: "",
      taskTitle: "Launch Squad",
    })
  );
  await assertSucceeds(
    bobDb.collection("activity").doc("act_team_grp").set({
      ...base,
      actorUid: BOB_UID,
      actorName: "Bob",
      recipientUid: ALICE_UID,
      eventType: "MEMBER_LEFT",
      taskId: "grp_a1",
      taskTitle: "Launch Squad",
    })
  );
  await assertFails(
    bobDb.collection("activity").doc("act_team_fake").set({
      ...base,
      actorUid: BOB_UID,
      actorName: "Bob",
      recipientUid: ALICE_UID,
      eventType: "MEMBER_LEFT",
      taskId: "random_fake_id",
      taskTitle: "Launch Squad",
    })
  );
});

test("Hardening (Nudge): enforces 60s server cooldown, serverTimestamp lastNudgeAt, and monotonic +1 nudgeCount", async () => {
  await seedGroupWithMembers("grp_ndg", "NDG111", "DUO", [ALICE_UID, BOB_UID], {
    [ALICE_UID]: "Alice",
    [BOB_UID]: "Bob",
  });
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("tasks").doc("task_ndg").set(
      buildValidTaskPayload({ groupId: "grp_ndg", groupName: "Study Duo" })
    );
    await db.collection("tasks").doc("task_ndg_old").set(
      buildValidTaskPayload({
        groupId: "grp_ndg",
        groupName: "Study Duo",
        lastNudgeAt: pastDate(65000),
        nudgeCount: 1,
      })
    );
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // Backdated lastNudgeAt rejected (would defeat cooldown)
  await assertFails(
    aliceDb.collection("tasks").doc("task_ndg").update({
      lastNudgeAt: pastDate(120000),
      nudgeCount: 1,
      updatedAt: serverTimestamp(),
    })
  );

  // First nudge with serverTimestamp succeeds
  await assertSucceeds(
    aliceDb.collection("tasks").doc("task_ndg").update({
      lastNudgeAt: serverTimestamp(),
      nudgeCount: 1,
      updatedAt: serverTimestamp(),
    })
  );

  // Immediate second nudge within 60s rejected
  await assertFails(
    aliceDb.collection("tasks").doc("task_ndg").update({
      lastNudgeAt: serverTimestamp(),
      nudgeCount: 2,
      updatedAt: serverTimestamp(),
    })
  );

  // Non-monotonic nudgeCount jump/reset rejected even after cooldown
  await assertFails(
    aliceDb.collection("tasks").doc("task_ndg_old").update({
      lastNudgeAt: serverTimestamp(),
      nudgeCount: 5,
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(
    aliceDb.collection("tasks").doc("task_ndg_old").update({
      lastNudgeAt: serverTimestamp(),
      nudgeCount: 0,
      updatedAt: serverTimestamp(),
    })
  );

  // Nudge after >= 60s cooldown succeeds
  await assertSucceeds(
    aliceDb.collection("tasks").doc("task_ndg_old").update({
      lastNudgeAt: serverTimestamp(),
      nudgeCount: 2,
      updatedAt: serverTimestamp(),
    })
  );
});

test("Hardening (Timeline): restricts eventType by actor role and locks SOFT_DELETED to actual deletion", async () => {
  await seedGroupWithMembers("grp_tl", "TLM111", "DUO", [ALICE_UID, BOB_UID], {
    [ALICE_UID]: "Alice",
    [BOB_UID]: "Bob",
  });
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("tasks").doc("task_tl").set(
      buildValidTaskPayload({ groupId: "grp_tl", groupName: "Study Duo" })
    );
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate(2000);
  const eventsRef = (db) => db.collection("tasks").doc("task_tl").collection("events");
  const ev = (actorUid, actorName, eventType) => ({
    taskId: "task_tl",
    groupId: "grp_tl",
    eventType,
    actorUid,
    actorName,
    summary: `${actorName} logged ${eventType}`,
    participantUids: [ALICE_UID, BOB_UID],
    createdAt: now,
  });

  // Assigner CANNOT spoof assignee-only events
  for (const evtType of ["OPENED", "RESCHEDULE_PROPOSED", "COMPLETED", "REFUSED"]) {
    await assertFails(eventsRef(aliceDb).doc(`a_spoof_${evtType}`).set(ev(ALICE_UID, "Alice", evtType)));
  }

  // Assignee CANNOT spoof assigner-only events
  for (const evtType of ["CREATED", "NUDGED", "RESCHEDULE_APPROVED", "RESCHEDULE_DECLINED", "EDITED", "REASSIGNED"]) {
    await assertFails(eventsRef(bobDb).doc(`b_spoof_${evtType}`).set(ev(BOB_UID, "Bob", evtType)));
  }

  // Assignee CANNOT write SOFT_DELETED without actually soft-deleting the task
  await assertFails(eventsRef(bobDb).doc("b_fake_del").set(ev(BOB_UID, "Bob", "SOFT_DELETED")));

  // Legitimate assigner EDITED and assignee OPENED succeed
  await assertSucceeds(eventsRef(aliceDb).doc("a_ok_edit").set(ev(ALICE_UID, "Alice", "EDITED")));
  await assertSucceeds(eventsRef(bobDb).doc("b_ok_open").set(ev(BOB_UID, "Bob", "OPENED")));

  // Assignee completing + soft-deleting in separate steps logs valid SOFT_DELETED atomically
  await assertSucceeds(
    bobDb.collection("tasks").doc("task_tl").update({
      status: "COMPLETED",
      completedAt: pastDate(1500),
      completionDeltaMinutes: 10,
      responseTimeMinutes: 1,
      updatedAt: pastDate(1500),
    })
  );
  const delBatch = bobDb.batch();
  delBatch.update(bobDb.collection("tasks").doc("task_tl"), {
    deleted: true,
    deletedAt: serverTimestamp(),
    deletedByUid: BOB_UID,
    deletedByName: "Bob",
    updatedAt: serverTimestamp(),
  });
  delBatch.set(eventsRef(bobDb).doc("b_ok_del"), ev(BOB_UID, "Bob", "SOFT_DELETED"));
  await assertSucceeds(delBatch.commit());
});

test("Hardening (Reschedule & Refused): Action 4 dueAt lock, Action 3 max 2 & +1 count, and Action 6 REFUSED->PENDING guard", async () => {
  await seedGroupWithMembers("grp_rs", "RSC111", "DUO", [ALICE_UID, BOB_UID], {
    [ALICE_UID]: "Alice",
    [BOB_UID]: "Bob",
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const origDue = futureDate(3600000);
  const propDue1 = futureDate(7200000);
  const propDue2 = futureDate(10800000);
  const rogueDue = futureDate(99999999);

  // Creating a task with pre-inflated rescheduleCount or nudgeCount rejected
  await assertFails(
    aliceDb.collection("tasks").doc("task_bad_cnt").set(
      buildValidTaskPayload({ groupId: "grp_rs", groupName: "Study Duo", rescheduleCount: 2 })
    )
  );
  await assertFails(
    aliceDb.collection("tasks").doc("task_bad_ndg").set(
      buildValidTaskPayload({ groupId: "grp_rs", groupName: "Study Duo", nudgeCount: 1 })
    )
  );

  await assertSucceeds(
    aliceDb.collection("tasks").doc("task_rs").set(
      buildValidTaskPayload({
        groupId: "grp_rs",
        groupName: "Study Duo",
        originalDueAt: origDue,
        dueAt: origDue,
        allowRefusal: true,
      })
    )
  );

  // Reschedule count skip/unchanged/omit rejected
  await assertFails(
    bobDb.collection("tasks").doc("task_rs").update({
      status: "RESCHEDULE_PROPOSED",
      proposedDueAt: propDue1,
      proposedReason: "Skip count",
      lastRescheduleProposedAt: serverTimestamp(),
      rescheduleCount: 2,
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(
    bobDb.collection("tasks").doc("task_rs").update({
      status: "RESCHEDULE_PROPOSED",
      proposedDueAt: propDue1,
      proposedReason: "Same count",
      lastRescheduleProposedAt: serverTimestamp(),
      rescheduleCount: 0,
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(
    bobDb.collection("tasks").doc("task_rs").update({
      status: "RESCHEDULE_PROPOSED",
      proposedDueAt: propDue1,
      proposedReason: "Missing count",
      lastRescheduleProposedAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  // Proposal #1 succeeds (0 -> 1)
  await assertSucceeds(
    bobDb.collection("tasks").doc("task_rs").update({
      status: "RESCHEDULE_PROPOSED",
      proposedDueAt: propDue1,
      proposedReason: "Need 1h more",
      lastRescheduleProposedAt: serverTimestamp(),
      rescheduleCount: 1,
      updatedAt: serverTimestamp(),
    })
  );

  // Action 4: Rogue assigner setting arbitrary dueAt rejected
  await assertFails(
    aliceDb.collection("tasks").doc("task_rs").update({
      status: "PENDING",
      dueAt: rogueDue,
      proposedDueAt: null,
      proposedReason: null,
      lastRescheduleResolvedAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  // Action 4: Declining keeps exact prev.dueAt -> succeeds
  await assertSucceeds(
    aliceDb.collection("tasks").doc("task_rs").update({
      status: "PENDING",
      dueAt: origDue,
      proposedDueAt: null,
      proposedReason: null,
      lastRescheduleResolvedAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  // Proposal #2 succeeds (1 -> 2)
  await assertSucceeds(
    bobDb.collection("tasks").doc("task_rs").update({
      status: "RESCHEDULE_PROPOSED",
      proposedDueAt: propDue2,
      proposedReason: "Still stuck",
      lastRescheduleProposedAt: serverTimestamp(),
      rescheduleCount: 2,
      updatedAt: serverTimestamp(),
    })
  );

  // Action 4: Approving sets exact prev.proposedDueAt -> succeeds
  await assertSucceeds(
    aliceDb.collection("tasks").doc("task_rs").update({
      status: "PENDING",
      dueAt: propDue2,
      proposedDueAt: null,
      proposedReason: null,
      lastRescheduleResolvedAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  // Proposal #3 rejected (MAX_RESCHEDULE_REQUESTS = 2)
  await assertFails(
    bobDb.collection("tasks").doc("task_rs").update({
      status: "RESCHEDULE_PROPOSED",
      proposedDueAt: rogueDue,
      proposedReason: "Third attempt",
      lastRescheduleProposedAt: serverTimestamp(),
      rescheduleCount: 3,
      updatedAt: serverTimestamp(),
    })
  );

  // Refuse task -> Action 6 overwrite back to PENDING without serverTimestamp reassignedAt rejected
  await assertSucceeds(
    bobDb.collection("tasks").doc("task_rs").update({
      status: "REFUSED",
      refusedAt: serverTimestamp(),
      refusalReason: "Cannot finish",
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(
    aliceDb.collection("tasks").doc("task_rs").update({
      title: "Sneaky overwrite",
      status: "PENDING",
      refusalReason: null,
      refusedAt: null,
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(
    aliceDb.collection("tasks").doc("task_rs").update({
      assigneeId: BOB_UID,
      assigneeName: "Bob",
      status: "PENDING",
      reassignedAt: pastDate(5000),
      reassignmentCount: 1,
      updatedAt: serverTimestamp(),
    })
  );

  // Proper reassignment with serverTimestamp reassignedAt succeeds
  await assertSucceeds(
    aliceDb.collection("tasks").doc("task_rs").update({
      assigneeId: BOB_UID,
      assigneeName: "Bob",
      status: "PENDING",
      firstOpenedAt: null,
      refusalReason: null,
      refusedAt: null,
      reassignedAt: serverTimestamp(),
      reassignmentCount: 1,
      updatedAt: serverTimestamp(),
    })
  );
});

test("Hardening (Groups & Names): Action 6 monotonic +1 counters, task create denormalized name check, Action 3b removal, Action 1 rename, and user self-delete", async () => {
  await seedUserProfile(ALICE_UID, "Alice", "alice@example.com");
  await seedUserProfile(BOB_UID, "Bob", "bob@example.com");
  await seedGroupWithMembers("grp_gn", "GNM111", "SQUAD", [ALICE_UID, BOB_UID, CHARLIE_UID], {
    [ALICE_UID]: "Alice",
    [BOB_UID]: "Bob",
  });
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("groups").doc("grp_gn").update({
      totalTasksAssigned: 3,
      totalTasksCompleted: 2,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Action 6: counter reset to 0, decrement, wild jump, and oversized summary rejected
  await assertFails(
    bobDb.collection("groups").doc("grp_gn").update({
      totalTasksAssigned: 0,
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(
    bobDb.collection("groups").doc("grp_gn").update({
      totalTasksCompleted: 1,
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(
    bobDb.collection("groups").doc("grp_gn").update({
      totalTasksAssigned: 10,
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(
    bobDb.collection("groups").doc("grp_gn").update({
      lastActivitySummary: "x".repeat(161),
      updatedAt: serverTimestamp(),
    })
  );

  // Action 6: pulse-only (unchanged counters) and exact +1 increment succeed
  await assertSucceeds(
    bobDb.collection("groups").doc("grp_gn").update({
      lastActivityAt: serverTimestamp(),
      lastActivitySummary: "Bob nudged a task",
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(
    bobDb.collection("groups").doc("grp_gn").update({
      totalTasksCompleted: 3,
      lastActivityAt: serverTimestamp(),
      lastActivitySummary: "Bob completed a task",
      updatedAt: serverTimestamp(),
    })
  );

  // Task create denormalized names must match group doc when present
  await assertFails(
    aliceDb.collection("tasks").doc("task_bad_gname").set(
      buildValidTaskPayload({ groupId: "grp_gn", groupName: "Fake Group" })
    )
  );
  await assertFails(
    aliceDb.collection("tasks").doc("task_bad_asgr").set(
      buildValidTaskPayload({ groupId: "grp_gn", groupName: "Launch Squad", assignerName: "Not Alice" })
    )
  );
  await assertFails(
    aliceDb.collection("tasks").doc("task_bad_asge").set(
      buildValidTaskPayload({ groupId: "grp_gn", groupName: "Launch Squad", assigneeName: "Not Bob" })
    )
  );
  // Missing memberNames[CHARLIE_UID] falls back safely
  await assertSucceeds(
    aliceDb.collection("tasks").doc("task_fallback_name").set(
      buildValidTaskPayload({
        groupId: "grp_gn",
        groupName: "Launch Squad",
        assigneeId: CHARLIE_UID,
        assigneeName: "Charlie Fallback",
      })
    )
  );

  // Action 1: owner renames group and updates accentIndex; non-owner rejected
  await assertFails(
    bobDb.collection("groups").doc("grp_gn").update({
      name: "Bob Hijacked",
      accentIndex: 4,
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(
    aliceDb.collection("groups").doc("grp_gn").update({
      name: "Launch Squad v2",
      accentIndex: 4,
      updatedAt: serverTimestamp(),
    })
  );

  // Action 3b: owner removes Bob atomically with MEMBER_LEFT activity
  const removeBatch = aliceDb.batch();
  removeBatch.update(aliceDb.collection("groups").doc("grp_gn"), {
    memberUids: [ALICE_UID, CHARLIE_UID],
    lastActivityAt: serverTimestamp(),
    lastActivitySummary: "Alice removed Bob from Launch Squad v2",
    updatedAt: serverTimestamp(),
  });
  removeBatch.set(aliceDb.collection("activity").doc("act_removed_bob"), {
    recipientUid: BOB_UID,
    actorUid: ALICE_UID,
    actorName: "Alice",
    groupId: "grp_gn",
    groupName: "Launch Squad v2",
    taskId: "grp_gn",
    taskTitle: "Launch Squad v2",
    importance: "MEDIUM",
    notifyImmediately: true,
    eventType: "MEMBER_LEFT",
    message: 'Alice removed you from "Launch Squad v2"',
    read: false,
    createdAt: serverTimestamp(),
  });
  await assertSucceeds(removeBatch.commit());

  // User self-delete allowed; cross-user delete rejected
  await assertFails(bobDb.collection("users").doc(ALICE_UID).delete());
  await assertSucceeds(bobDb.collection("users").doc(BOB_UID).delete());
});


