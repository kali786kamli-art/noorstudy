const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_user_123";
const BOB_UID = "bob_user_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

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

function validProfilePayload(uid, now = new Date(Date.now() - 1000)) {
  return {
    userId: uid,
    displayName: "Arman",
    studyGoal: "Class 12 Science",
    email: "arman@example.com",
    eventName: "Ramazan Countdown",
    eventDateIso: "2027-02-08T00:00:00",
    soundEnabled: true,
    defaultsSeeded: true,
    createdAt: now,
    updatedAt: now,
  };
}

test("Unauthenticated user is denied all reads and writes", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID)));
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("notes").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("countdowns").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("checkIns").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("categories").get());
});

test("Owner can create, read, and partially update own profile; ghost fields and immutable mutations fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID, created))
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());

  // Partial update: main countdown exact-second update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      eventName: "Fajr Timer",
      eventDateIso: "2026-12-15T05:12:45",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      eventName: "Bad Time",
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Reject ghost field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject mutating createdAt
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Cross-user isolation: Bob cannot read, list, write, or delete Alice's data", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID, now)));
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notes").doc("note_1").set({
      userId: ALICE_UID,
      category: "General",
      title: "Physics",
      text: "Private formula notes",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob cannot list users collection
  await assertFails(bobDb.collection("users").get());
  // Bob cannot read or modify Alice's profile
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  // Bob cannot read, list, create, or delete Alice's notes
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("notes").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("notes").doc("note_1").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("notes").doc("note_1").delete());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("notes").doc("note_2").set({
      userId: BOB_UID,
      category: "General",
      title: "Intruder",
      text: "Nope",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Owner can manage countdowns, checkIns, categories, and notes with exact Kotlin payloads", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  // Countdowns
  const countdownRef = aliceDb.collection("users").doc(ALICE_UID).collection("countdowns").doc("evt_1");
  await assertSucceeds(
    countdownRef.set({
      userId: ALICE_UID,
      name: "Final Board Exams",
      targetDateIso: "2027-03-01T09:00:30",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("countdowns").get()
  );
  await assertSucceeds(countdownRef.delete());

  // Check-ins
  const checkInRef = aliceDb.collection("users").doc(ALICE_UID).collection("checkIns").doc("2026-12-14");
  await assertSucceeds(
    checkInRef.set({
      userId: ALICE_UID,
      dateKey: "2026-12-14",
      createdAt: now,
    })
  );
  // Mismatched dateKey rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("checkIns").doc("2026-12-15").set({
      userId: ALICE_UID,
      dateKey: "2026-12-14",
      createdAt: now,
    })
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("checkIns").get());

  // Categories
  const catRef = aliceDb.collection("users").doc(ALICE_UID).collection("categories").doc("cat_physics");
  await assertSucceeds(
    catRef.set({
      userId: ALICE_UID,
      name: "Ct 1 - Physics",
      createdAt: now,
    })
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("categories").get());
  await assertSucceeds(catRef.delete());

  // Notes create + partial update + reject empty title&text + reject extra id field
  const noteRef = aliceDb.collection("users").doc(ALICE_UID).collection("notes").doc("note_abc");
  await assertSucceeds(
    noteRef.set({
      userId: ALICE_UID,
      category: "General",
      title: "Optics",
      text: "Snell's law",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    noteRef.update({
      title: "Ray Optics",
      text: "n1 sin(i) = n2 sin(r)",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("notes").doc("note_empty").set({
      userId: ALICE_UID,
      category: "General",
      title: "",
      text: "",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("notes").doc("note_with_id").set({
      id: "note_with_id",
      userId: ALICE_UID,
      category: "General",
      title: "Bad",
      text: "Has @DocumentId key",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(noteRef.delete());
});

test("Owner can manage Planner todos, daily studyGoals, and hijriDayOffset while cross-user access is denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID, now))
  );

  // Valid hijriDayOffset (-1..1) succeeds; out-of-range fails
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      hijriDayOffset: -1,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      hijriDayOffset: 3,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Planner To-Do CRUD
  const todoRef = aliceDb.collection("users").doc(ALICE_UID).collection("todos").doc("todo_1");
  await assertSucceeds(
    todoRef.set({
      userId: ALICE_UID,
      dateKey: "2026-12-15",
      title: "Solve Electrostatics numericals",
      category: "Physics",
      priority: "HIGH",
      reminderTime: "07:30 pm",
      completed: false,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    todoRef.update({
      completed: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  // Invalid priority rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("todos").doc("todo_bad").set({
      userId: ALICE_UID,
      dateKey: "2026-12-15",
      title: "Bad priority",
      category: "Physics",
      priority: "URGENT",
      reminderTime: "",
      completed: false,
      createdAt: now,
      updatedAt: now,
    })
  );
  // Cross-user & unauth denied
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("todos").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("todos").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("todos").doc("todo_1").delete());
  await assertSucceeds(todoRef.delete());

  // Daily Study Goals CRUD
  const goalRef = aliceDb.collection("users").doc(ALICE_UID).collection("studyGoals").doc("goal_1");
  await assertSucceeds(
    goalRef.set({
      userId: ALICE_UID,
      title: "2 hrs Physics",
      completedDateKey: "",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    goalRef.update({
      completedDateKey: "2026-12-15",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    goalRef.update({
      completedDateKey: "not-a-date",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("studyGoals").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("studyGoals").get());
  await assertSucceeds(goalRef.delete());
});

test("Connect community doubts, upvotes, solution media, and extended profile settings enforce auth and schema validation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 2000);

  // Extended student profile & organized settings update succeeds for owner
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID, now))
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      studentClass: "Class 12 Science",
      studentAge: "17",
      targetExam: "JEE Main",
      subjects: "Physics, Chemistry, Math",
      pyqAutoTagEnabled: true,
      pyqFocusRange: "Last 10 Yrs",
      showStreakPublicly: true,
      showClassPublicly: true,
      notifyDoubtReplies: true,
      notifyDailyStreak: false,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Unauthenticated cannot read or post doubts
  await assertFails(unauthDb.collection("doubts").get());
  await assertFails(unauthDb.collection("doubtSolutions").get());

  // Alice posts a doubt with sender streak & class snapshot
  const doubtRef = aliceDb.collection("doubts").doc("doubt_1");
  await assertSucceeds(
    doubtRef.set({
      authorId: ALICE_UID,
      authorName: "Alice",
      authorStreak: 7,
      authorClass: "Class 12 Science",
      subject: "Physics",
      topic: "Rotational Motion",
      description: "How do we calculate moment of inertia of a hollow sphere?",
      photoPreset: "Free Body Diagram",
      photoLocalPath: "",
      videoLabel: "",
      upvoterIds: [],
      solved: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob can read doubts, upvote with his own UID, and post a solution with photo/video metadata
  await assertSucceeds(bobDb.collection("doubts").get());
  await assertSucceeds(
    bobDb.collection("doubts").doc("doubt_1").update({
      upvoterIds: [BOB_UID],
      updatedAt: new Date(Date.now() - 500),
    })
  );
  // Bob cannot forge someone else's UID in upvoterIds
  await assertFails(
    bobDb.collection("doubts").doc("doubt_1").update({
      upvoterIds: [BOB_UID, "fake_uid"],
      updatedAt: new Date(Date.now() - 400),
    })
  );
  // Bob can remove his own upvote
  await assertSucceeds(
    bobDb.collection("doubts").doc("doubt_1").update({
      upvoterIds: [],
      updatedAt: new Date(Date.now() - 300),
    })
  );

  const solRef = bobDb.collection("doubtSolutions").doc("sol_1");
  await assertSucceeds(
    solRef.set({
      doubtId: "doubt_1",
      authorId: BOB_UID,
      authorName: "Bob",
      text: "For a thin hollow sphere, I = (2/3) M R^2 about any diameter.",
      photoLocalPath: "",
      videoLabel: "derivation_clip.mp4",
      createdAt: now,
    })
  );

  // Bob cannot mark Alice's doubt solved or delete Alice's doubt
  await assertFails(
    bobDb.collection("doubts").doc("doubt_1").update({
      solved: true,
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertFails(bobDb.collection("doubts").doc("doubt_1").delete());

  // Alice can mark her own doubt solved and delete it; Bob can delete his own solution
  await assertSucceeds(
    doubtRef.update({
      solved: true,
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertSucceeds(solRef.delete());
  await assertSucceeds(doubtRef.delete());
});

test("Owner can manage private studyFolders and studyFiles while cross-user and invalid types are denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 2000);

  const folderRef = aliceDb.collection("users").doc(ALICE_UID).collection("studyFolders").doc("folder_1");
  await assertSucceeds(
    folderRef.set({
      userId: ALICE_UID,
      name: "Physics Notes",
      createdAt: now,
    })
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("studyFolders").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("studyFolders").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("studyFolders").get());

  const fileRef = aliceDb.collection("users").doc(ALICE_UID).collection("studyFiles").doc("file_1");
  await assertSucceeds(
    fileRef.set({
      userId: ALICE_UID,
      folderName: "Physics Notes",
      title: "NCERT Electrostatics PDF",
      fileType: "LINK",
      uriOrUrl: "https://ncert.nic.in/textbook.php",
      localPath: "",
      createdAt: now,
    })
  );
  // Invalid fileType rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("studyFiles").doc("file_bad").set({
      userId: ALICE_UID,
      folderName: "Physics Notes",
      title: "Bad File",
      fileType: "EXE",
      uriOrUrl: "",
      localPath: "",
      createdAt: now,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("studyFiles").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("studyFiles").doc("file_1").delete());

  await assertSucceeds(fileRef.delete());
  await assertSucceeds(folderRef.delete());
});

test("Connect peers directory and direct doubt solve requests enforce auth, ownership, and status transitions", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext("charlie_user_789").firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 3000);

  // Unauthenticated cannot read or write connectPeers or doubtRequests
  await assertFails(unauthDb.collection("connectPeers").get());
  await assertFails(unauthDb.collection("doubtRequests").where("recipientId", "==", BOB_UID).get());

  // Alice and Bob publish their public peer entries
  await assertSucceeds(
    aliceDb.collection("connectPeers").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      studentClass: "Class 12",
      targetExam: "JEE Main",
      streak: 5,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    bobDb.collection("connectPeers").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      studentClass: "Class 12",
      targetExam: "NEET",
      streak: 9,
      updatedAt: now,
    })
  );

  // Bob cannot overwrite Alice's peer entry or spoof PII field
  await assertFails(
    bobDb.collection("connectPeers").doc(ALICE_UID).update({
      displayName: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    bobDb.collection("connectPeers").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      studentClass: "Class 12",
      targetExam: "NEET",
      streak: 9,
      email: "bob@private.com",
      updatedAt: now,
    })
  );
  await assertSucceeds(aliceDb.collection("connectPeers").get());

  // Alice posts a doubt first
  const doubtRef = aliceDb.collection("doubts").doc("doubt_req_1");
  await assertSucceeds(
    doubtRef.set({
      authorId: ALICE_UID,
      authorName: "Alice",
      authorStreak: 5,
      authorClass: "Class 12",
      subject: "Physics",
      topic: "Gauss Law",
      description: "How to pick the Gaussian surface for a non-uniform sphere?",
      photoPreset: "",
      photoLocalPath: "",
      videoLabel: "",
      upvoterIds: [],
      solved: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice sends a direct solve request to Bob
  const reqRef = aliceDb.collection("doubtRequests").doc("req_1");
  await assertSucceeds(
    reqRef.set({
      doubtId: "doubt_req_1",
      doubtSubject: "Physics",
      doubtTopic: "Gauss Law",
      doubtDescription: "How to pick the Gaussian surface for a non-uniform sphere?",
      senderId: ALICE_UID,
      senderName: "Alice",
      recipientId: BOB_UID,
      recipientName: "Bob",
      note: "Please check step 2!",
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Self-request or forged status on create fails
  await assertFails(
    aliceDb.collection("doubtRequests").doc("req_self").set({
      doubtId: "doubt_req_1",
      doubtSubject: "Physics",
      doubtTopic: "Gauss Law",
      doubtDescription: "How to pick the Gaussian surface for a non-uniform sphere?",
      senderId: ALICE_UID,
      senderName: "Alice",
      recipientId: ALICE_UID,
      recipientName: "Alice",
      note: "",
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("doubtRequests").doc("req_bad_status").set({
      doubtId: "doubt_req_1",
      doubtSubject: "Physics",
      doubtTopic: "Gauss Law",
      doubtDescription: "How to pick the Gaussian surface for a non-uniform sphere?",
      senderId: ALICE_UID,
      senderName: "Alice",
      recipientId: BOB_UID,
      recipientName: "Bob",
      note: "",
      status: "ACCEPTED",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Charlie cannot send a request on Alice's doubt or read/query Alice & Bob's request
  await assertFails(
    charlieDb.collection("doubtRequests").doc("req_forged").set({
      doubtId: "doubt_req_1",
      doubtSubject: "Physics",
      doubtTopic: "Gauss Law",
      doubtDescription: "How to pick the Gaussian surface?",
      senderId: "charlie_user_789",
      senderName: "Charlie",
      recipientId: BOB_UID,
      recipientName: "Bob",
      note: "",
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(charlieDb.collection("doubtRequests").doc("req_1").get());
  await assertFails(charlieDb.collection("doubtRequests").get());

  // Unfiltered list fails; scoped sender/recipient queries succeed
  await assertFails(bobDb.collection("doubtRequests").get());
  await assertSucceeds(bobDb.collection("doubtRequests").where("recipientId", "==", BOB_UID).get());
  await assertSucceeds(aliceDb.collection("doubtRequests").where("senderId", "==", ALICE_UID).get());

  // Sender cannot mark ACCEPTED; Recipient Bob can accept and then mark SOLVED
  await assertFails(
    reqRef.update({
      status: "ACCEPTED",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    bobDb.collection("doubtRequests").doc("req_1").update({
      status: "ACCEPTED",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    bobDb.collection("doubtRequests").doc("req_1").update({
      status: "SOLVED",
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Terminal state locking: cannot update once SOLVED
  await assertFails(
    bobDb.collection("doubtRequests").doc("req_1").update({
      status: "DECLINED",
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Cleanup succeeds by owner/participant
  await assertSucceeds(reqRef.delete());
  await assertSucceeds(doubtRef.delete());
  await assertSucceeds(aliceDb.collection("connectPeers").doc(ALICE_UID).delete());
  await assertSucceeds(bobDb.collection("connectPeers").doc(BOB_UID).delete());
});
