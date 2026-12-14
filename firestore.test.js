const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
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

// Helper to seed a valid Duo or Squad group + invite atomically
async function seedGroupWithMembers(groupId, inviteCode, type, memberUids, memberNames) {
  const maxMembers = type === "DUO" ? 2 : 20;
  const created = pastDate(10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("groups").doc(groupId).set({
      name: type === "DUO" ? "Study Duo" : "Launch Squad",
      type,
      maxMembers,
      ownerId: memberUids[0],
      memberUids,
      memberNames,
      inviteCode,
      accentIndex: 1,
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

// --- 1. USERS COLLECTION (PII ISOLATION) ---

test("Users: owner can create/read/update own profile; others & unauth denied", async () => {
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
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice R.",
      updatedAt: pastDate(1000),
    })
  );

  // PII isolation: Bob cannot read or list Alice's profile
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").get());
  // Shadow field rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastDate(500),
    })
  );
});

// --- 2. GROUPS & INVITES (DUO / SQUAD CREATION, JOIN & CAPACITY) ---

test("Groups & Invites: batch create works, invite lookup works, Duo caps at 2 members", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = pastDate();

  // Atomic batch create mirroring Kotlin GroupRepository.createGroup
  const batch = aliceDb.batch();
  batch.set(aliceDb.collection("groups").doc("grp_duo_1"), {
    name: "Roommate Duo",
    type: "DUO",
    maxMembers: 2,
    ownerId: ALICE_UID,
    memberUids: [ALICE_UID],
    memberNames: { [ALICE_UID]: "Alice" },
    inviteCode: "DUO123",
    accentIndex: 2,
    createdAt: now,
    updatedAt: now,
  });
  batch.set(aliceDb.collection("invites").doc("DUO123"), {
    inviteCode: "DUO123",
    groupId: "grp_duo_1",
    groupName: "Roommate Duo",
    groupType: "DUO",
    maxMembers: 2,
    ownerId: ALICE_UID,
    createdAt: now,
  });
  await assertSucceeds(batch.commit());

  // Invites cannot be listed (anti-scraping), only direct get by secret code
  await assertFails(bobDb.collection("invites").get());
  await assertSucceeds(bobDb.collection("invites").doc("DUO123").get());

  // Outsider cannot read group before joining
  await assertFails(bobDb.collection("groups").doc("grp_duo_1").get());

  // Joining with wrong invite code fails
  await assertFails(
    bobDb.collection("groups").doc("grp_duo_1").update({
      memberUids: [ALICE_UID, BOB_UID],
      memberNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      lastUsedInviteCode: "WRONG1",
      updatedAt: pastDate(1000),
    })
  );

  // Joining with valid invite code succeeds
  await assertSucceeds(
    bobDb.collection("groups").doc("grp_duo_1").update({
      memberUids: [ALICE_UID, BOB_UID],
      memberNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      lastUsedInviteCode: "DUO123",
      updatedAt: pastDate(1000),
    })
  );

  // Now Bob can query groups where memberUids contains Bob
  await assertSucceeds(
    bobDb.collection("groups").where("memberUids", "array-contains", BOB_UID).get()
  );
  // Unfiltered groups query rejected
  await assertFails(bobDb.collection("groups").get());

  // 3rd person Charlie cannot join a DUO (maxMembers == 2)
  await assertFails(
    charlieDb.collection("groups").doc("grp_duo_1").update({
      memberUids: [ALICE_UID, BOB_UID, CHARLIE_UID],
      memberNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob", [CHARLIE_UID]: "Charlie" },
      lastUsedInviteCode: "DUO123",
      updatedAt: pastDate(500),
    })
  );
});

// --- 3. TASKS: CREATE, COMPLETE, REFUSE, RESCHEDULE, NUDGE & TERMINAL LOCK ---

test("Tasks: assigner creates, assignee completes with timestamp, terminal lock blocks edits", async () => {
  await seedGroupWithMembers("grp_1", "SQD999", "SQUAD", [ALICE_UID, BOB_UID], {
    [ALICE_UID]: "Alice",
    [BOB_UID]: "Bob",
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = pastDate();

  const taskPayload = {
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
    dueAt: futureDate(7200000),
    allowRefusal: false,
    persistentOverdueEnabled: true,
    overdueIntervalMinutes: 15,
    overdueNudgeMessage: "Needs to be ready before standup!",
    status: "PENDING",
    createdAt: now,
    updatedAt: now,
  };

  // Non-member Charlie cannot create task in grp_1
  await assertFails(
    charlieDb.collection("tasks").doc("task_bad").set({
      ...taskPayload,
      assignerId: CHARLIE_UID,
    })
  );

  // @DocumentId `id` field must be rejected
  await assertFails(
    aliceDb.collection("tasks").doc("task_with_id").set({
      id: "task_with_id",
      ...taskPayload,
    })
  );

  // Alice assigns task to Bob
  await assertSucceeds(aliceDb.collection("tasks").doc("task_1").set(taskPayload));

  // Scoped queries matching Kotlin TaskRepository succeed; unfiltered fails
  await assertSucceeds(
    bobDb.collection("tasks").where("assigneeId", "==", BOB_UID).get()
  );
  await assertSucceeds(
    aliceDb.collection("tasks").where("assignerId", "==", ALICE_UID).get()
  );
  await assertFails(bobDb.collection("tasks").get());
  await assertFails(charlieDb.collection("tasks").doc("task_1").get());

  // Because allowRefusal is false, Bob CANNOT refuse or propose reschedule
  await assertFails(
    bobDb.collection("tasks").doc("task_1").update({
      status: "REFUSED",
      refusalReason: "Too busy",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    bobDb.collection("tasks").doc("task_1").update({
      status: "RESCHEDULE_PROPOSED",
      proposedDueAt: futureDate(14400000),
      proposedReason: "Need 2 more hours",
      updatedAt: pastDate(1000),
    })
  );

  // Assigner sends a manual nudge
  await assertSucceeds(
    aliceDb.collection("tasks").doc("task_1").update({
      lastNudgeAt: pastDate(2000),
      updatedAt: pastDate(2000),
    })
  );

  // Assignee marks task COMPLETED with valid server timestamp
  await assertSucceeds(
    bobDb.collection("tasks").doc("task_1").update({
      status: "COMPLETED",
      completedAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );

  // Terminal state lock: neither assigner nor assignee can mutate COMPLETED task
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

test("Tasks: allowRefusal=true enables reschedule proposal & assigner approval, plus refusal", async () => {
  await seedGroupWithMembers("grp_2", "REF456", "DUO", [ALICE_UID, BOB_UID], {
    [ALICE_UID]: "Alice",
    [BOB_UID]: "Bob",
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate();

  await assertSucceeds(
    aliceDb.collection("tasks").doc("task_ref").set({
      groupId: "grp_2",
      groupName: "Study Duo",
      assignerId: ALICE_UID,
      assignerName: "Alice",
      assigneeId: BOB_UID,
      assigneeName: "Bob",
      title: "Buy groceries",
      description: "Milk and fruit",
      importance: "MEDIUM",
      category: "ERRANDS",
      cadence: "DAILY",
      dueAt: futureDate(3600000),
      allowRefusal: true,
      persistentOverdueEnabled: false,
      overdueIntervalMinutes: 30,
      overdueNudgeMessage: "",
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob proposes a new due time
  const proposedDue = futureDate(10800000);
  await assertSucceeds(
    bobDb.collection("tasks").doc("task_ref").update({
      status: "RESCHEDULE_PROPOSED",
      proposedDueAt: proposedDue,
      proposedReason: "Stuck in class until 6 PM",
      updatedAt: pastDate(1000),
    })
  );

  // Alice approves new due time
  await assertSucceeds(
    aliceDb.collection("tasks").doc("task_ref").update({
      status: "PENDING",
      dueAt: proposedDue,
      proposedDueAt: null,
      proposedReason: null,
      updatedAt: pastDate(800),
    })
  );

  // Bob refuses task
  await assertSucceeds(
    bobDb.collection("tasks").doc("task_ref").update({
      status: "REFUSED",
      refusalReason: "Store is closed",
      updatedAt: pastDate(500),
    })
  );
});

// --- 4. ACTIVITY EVENTS (REAL-TIME ALERTS) ---

test("Activity: group member can emit alert to teammate; recipient reads & marks read; outsiders blocked", async () => {
  await seedGroupWithMembers("grp_act", "ACT777", "DUO", [ALICE_UID, BOB_UID], {
    [ALICE_UID]: "Alice",
    [BOB_UID]: "Bob",
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = pastDate();

  // Alice notifies Bob about an assigned task
  await assertSucceeds(
    aliceDb.collection("activity").doc("evt_1").set({
      recipientUid: BOB_UID,
      actorUid: ALICE_UID,
      actorName: "Alice",
      groupId: "grp_act",
      groupName: "Study Duo",
      taskId: "task_1",
      taskTitle: "Read Chapter 4",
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

  // Bob queries own activity & marks read
  await assertSucceeds(
    bobDb.collection("activity").where("recipientUid", "==", BOB_UID).get()
  );
  await assertFails(bobDb.collection("activity").get());
  await assertFails(aliceDb.collection("activity").doc("evt_1").get());

  await assertSucceeds(
    bobDb.collection("activity").doc("evt_1").update({ read: true })
  );
  // Recipient can delete own notification
  await assertSucceeds(bobDb.collection("activity").doc("evt_1").delete());
});

test("Groups: owner can revoke invite link blocking joins, and rotate to a fresh link", async () => {
  await seedGroupWithMembers("grp_rev", "OLD123", "SQUAD", [ALICE_UID], {
    [ALICE_UID]: "Alice",
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Owner revokes link atomically
  const revokeBatch = aliceDb.batch();
  revokeBatch.update(aliceDb.collection("groups").doc("grp_rev"), {
    inviteRevoked: true,
    updatedAt: pastDate(2000),
  });
  revokeBatch.delete(aliceDb.collection("invites").doc("OLD123"));
  await assertSucceeds(revokeBatch.commit());

  // Bob cannot join using revoked invite
  await assertFails(
    bobDb.collection("groups").doc("grp_rev").update({
      memberUids: [ALICE_UID, BOB_UID],
      memberNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      lastUsedInviteCode: "OLD123",
      updatedAt: pastDate(1000),
    })
  );

  // Owner rotates to a fresh invite code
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

  // Now Bob can join using NEW789
  await assertSucceeds(
    bobDb.collection("groups").doc("grp_rev").update({
      memberUids: [ALICE_UID, BOB_UID],
      memberNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      lastUsedInviteCode: "NEW789",
      updatedAt: pastDate(500),
    })
  );
});

test("Tasks: silent notifyImmediately=false assignment and assignee deletion of completed task", async () => {
  await seedGroupWithMembers("grp_sil", "SIL123", "DUO", [ALICE_UID, BOB_UID], {
    [ALICE_UID]: "Alice",
    [BOB_UID]: "Bob",
  });
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate();

  await assertSucceeds(
    aliceDb.collection("tasks").doc("task_silent").set({
      groupId: "grp_sil",
      groupName: "Study Duo",
      assignerId: ALICE_UID,
      assignerName: "Alice",
      assigneeId: BOB_UID,
      assigneeName: "Bob",
      title: "Quiet note review",
      description: "",
      importance: "LOW",
      category: "STUDY",
      cadence: "ONCE",
      dueAt: futureDate(7200000),
      allowRefusal: true,
      notifyImmediately: false,
      persistentOverdueEnabled: false,
      overdueIntervalMinutes: 15,
      overdueNudgeMessage: "",
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Assignee cannot delete while PENDING
  await assertFails(bobDb.collection("tasks").doc("task_silent").delete());

  // Assignee completes, then can delete completed task
  await assertSucceeds(
    bobDb.collection("tasks").doc("task_silent").update({
      status: "COMPLETED",
      completedAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );
  await assertSucceeds(bobDb.collection("tasks").doc("task_silent").delete());
});

test("Tasks & Groups: solo team cannot assign tasks, and owner can delete group card", async () => {
  await seedGroupWithMembers("grp_solo", "SOLO11", "DUO", [ALICE_UID], {
    [ALICE_UID]: "Alice",
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate();

  // Solo team cannot assign a task (no other teammate)
  await assertFails(
    aliceDb.collection("tasks").doc("task_solo_fail").set({
      groupId: "grp_solo",
      groupName: "Study Duo",
      assignerId: ALICE_UID,
      assignerName: "Alice",
      assigneeId: ALICE_UID,
      assigneeName: "Alice",
      title: "Solo self task",
      description: "",
      importance: "HIGH",
      category: "PRODUCTIVITY",
      cadence: "ONCE",
      dueAt: futureDate(3600000),
      allowRefusal: true,
      notifyImmediately: true,
      persistentOverdueEnabled: false,
      overdueIntervalMinutes: 15,
      overdueNudgeMessage: "",
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Non-owner cannot delete group
  await assertFails(bobDb.collection("groups").doc("grp_solo").delete());

  // Owner can delete group and its invite atomically
  const delBatch = aliceDb.batch();
  delBatch.delete(aliceDb.collection("groups").doc("grp_solo"));
  delBatch.delete(aliceDb.collection("invites").doc("SOLO11"));
  await assertSucceeds(delBatch.commit());
});

test("Tasks: assignee can delete PENDING tasks after leaving the team or when team is deleted", async () => {
  await seedGroupWithMembers("grp_leave", "LVE777", "DUO", [ALICE_UID, BOB_UID], {
    [ALICE_UID]: "Alice",
    [BOB_UID]: "Bob",
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate();

  await assertSucceeds(
    aliceDb.collection("tasks").doc("task_left_1").set({
      groupId: "grp_leave",
      groupName: "Weekend Duo",
      assignerId: ALICE_UID,
      assignerName: "Alice",
      assigneeId: BOB_UID,
      assigneeName: "Bob",
      title: "Return library books",
      description: "",
      importance: "MEDIUM",
      category: "ERRANDS",
      cadence: "ONCE",
      dueAt: futureDate(7200000),
      allowRefusal: true,
      notifyImmediately: true,
      persistentOverdueEnabled: false,
      overdueIntervalMinutes: 15,
      overdueNudgeMessage: "",
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );

  // While still a member, Bob CANNOT delete a PENDING task assigned to him
  await assertFails(bobDb.collection("tasks").doc("task_left_1").delete());

  // Bob leaves the team
  await assertSucceeds(
    bobDb.collection("groups").doc("grp_leave").update({
      memberUids: [ALICE_UID],
      updatedAt: pastDate(1000),
    })
  );

  // Now that Bob has left grp_leave, he CAN delete the disabled PENDING task
  await assertSucceeds(bobDb.collection("tasks").doc("task_left_1").delete());
});

test("Tasks & Activity: assigner deleting a task atomically notifies assignee with TASK_DELETED", async () => {
  await seedGroupWithMembers("grp_del_notif", "DEL888", "DUO", [ALICE_UID, BOB_UID], {
    [ALICE_UID]: "Alice",
    [BOB_UID]: "Bob",
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate();

  await assertSucceeds(
    aliceDb.collection("tasks").doc("task_del_1").set({
      groupId: "grp_del_notif",
      groupName: "Study Duo",
      assignerId: ALICE_UID,
      assignerName: "Alice",
      assigneeId: BOB_UID,
      assigneeName: "Bob",
      title: "Draft slide deck",
      description: "",
      importance: "HIGH",
      category: "PRODUCTIVITY",
      cadence: "ONCE",
      dueAt: futureDate(3600000),
      allowRefusal: true,
      notifyImmediately: true,
      persistentOverdueEnabled: false,
      overdueIntervalMinutes: 15,
      overdueNudgeMessage: "",
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Assigner atomically deletes task and sends TASK_DELETED alert to assignee
  const batch = aliceDb.batch();
  batch.delete(aliceDb.collection("tasks").doc("task_del_1"));
  batch.set(aliceDb.collection("activity").doc("evt_del_1"), {
    recipientUid: BOB_UID,
    actorUid: ALICE_UID,
    actorName: "Alice",
    groupId: "grp_del_notif",
    groupName: "Study Duo",
    taskId: "task_del_1",
    taskTitle: "Draft slide deck",
    importance: "HIGH",
    notifyImmediately: true,
    eventType: "TASK_DELETED",
    message: 'Alice deleted task "Draft slide deck"',
    read: false,
    createdAt: pastDate(500),
  });
  await assertSucceeds(batch.commit());

  // Assignee can read and delete the TASK_DELETED alert
  await assertSucceeds(bobDb.collection("activity").doc("evt_del_1").get());
  await assertSucceeds(bobDb.collection("activity").doc("evt_del_1").delete());
});



