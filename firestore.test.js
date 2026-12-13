const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastTimestamp(msAgo = 2000) {
  return new Date(Date.now() - msAgo);
}

function makeDebatePayload(ownerId, overrides = {}) {
  const now = pastTimestamp(5000);
  return {
    ownerId,
    topic: "Should artificial superintelligence be open-sourced?",
    agentOneName: "AETERNA",
    agentTwoName: "NOVA",
    agentOneVotes: 0,
    agentTwoVotes: 0,
    visibility: "public",
    status: "open",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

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

test("Unauthenticated user cannot read or write debates, messages, or votes", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(
    unauthDb.collection("debates").where("visibility", "==", "public").get()
  );
  await assertFails(
    unauthDb.collection("debates").doc("debate_1").set(makeDebatePayload(ALICE_UID))
  );
  await assertFails(
    unauthDb.collection("debates").doc("debate_1").collection("votes").doc(ALICE_UID).get()
  );
});

test("Owner can create valid debate; invalid/spoofed/extra-key creates fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // Valid Kotlin-mirrored create payload
  await assertSucceeds(
    aliceDb.collection("debates").doc("debate_1").set(makeDebatePayload(ALICE_UID))
  );

  // Reject non-zero starting vote tallies
  await assertFails(
    aliceDb
      .collection("debates")
      .doc("debate_bad_votes")
      .set(makeDebatePayload(ALICE_UID, { agentOneVotes: 5 }))
  );

  // Reject @DocumentId 'id' field in payload
  await assertFails(
    aliceDb
      .collection("debates")
      .doc("debate_extra_id")
      .set(makeDebatePayload(ALICE_UID, { id: "debate_extra_id" }))
  );

  // Reject ghost field (Shadow Update/Create test)
  await assertFails(
    aliceDb
      .collection("debates")
      .doc("debate_ghost")
      .set(makeDebatePayload(ALICE_UID, { isVerified: true }))
  );

  // Reject identity spoofing
  await assertFails(
    aliceDb
      .collection("debates")
      .doc("debate_spoof")
      .set(makeDebatePayload(BOB_UID))
  );

  // Reject future timestamp
  await assertFails(
    aliceDb
      .collection("debates")
      .doc("debate_future")
      .set(makeDebatePayload(ALICE_UID, { createdAt: new Date(Date.now() + 60000) }))
  );
});

test("Filtered debate queries succeed; unfiltered list query fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("debates").doc("debate_pub").set(makeDebatePayload(ALICE_UID))
  );
  await assertSucceeds(
    aliceDb
      .collection("debates")
      .doc("debate_priv")
      .set(makeDebatePayload(ALICE_UID, { visibility: "private" }))
  );

  // Filtered public list query succeeds for both Alice and Bob
  await assertSucceeds(
    bobDb.collection("debates").where("visibility", "==", "public").get()
  );
  // Owner-scoped query succeeds for Alice
  await assertSucceeds(
    aliceDb.collection("debates").where("ownerId", "==", ALICE_UID).get()
  );

  // Unfiltered query on top-level collection MUST be rejected
  await assertFails(bobDb.collection("debates").get());

  // Bob cannot read Alice's private debate
  await assertFails(bobDb.collection("debates").doc("debate_priv").get());
});

test("Atomic voting: cast, switch, and withdraw vote with synchronized parent tallies", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("debates").doc("debate_live").set(makeDebatePayload(ALICE_UID))
  );

  const bobDebateRef = bobDb.collection("debates").doc("debate_live");
  const bobVoteRef = bobDebateRef.collection("votes").doc(BOB_UID);
  const voteCreated = pastTimestamp(3000);

  // 1. Bob casts initial vote for agent_one atomically
  const castBatch = bobDb.batch();
  castBatch.set(bobVoteRef, {
    debateId: "debate_live",
    userId: BOB_UID,
    choice: "agent_one",
    createdAt: voteCreated,
    updatedAt: voteCreated,
  });
  castBatch.update(bobDebateRef, {
    agentOneVotes: 1,
    agentTwoVotes: 0,
    updatedAt: voteCreated,
  });
  await assertSucceeds(castBatch.commit());

  // Bob can read his own vote; Alice cannot read Bob's vote; nobody can list votes
  await assertSucceeds(bobVoteRef.get());
  await assertFails(
    aliceDb.collection("debates").doc("debate_live").collection("votes").doc(BOB_UID).get()
  );
  await assertFails(
    aliceDb.collection("debates").doc("debate_live").collection("votes").get()
  );

  // 2. Bob switches vote from agent_one to agent_two atomically
  const switchTime = pastTimestamp(2000);
  const switchBatch = bobDb.batch();
  switchBatch.update(bobVoteRef, {
    choice: "agent_two",
    updatedAt: switchTime,
  });
  switchBatch.update(bobDebateRef, {
    agentOneVotes: 0,
    agentTwoVotes: 1,
    updatedAt: switchTime,
  });
  await assertSucceeds(switchBatch.commit());

  // 3. Bob withdraws vote atomically
  const withdrawTime = pastTimestamp(1000);
  const withdrawBatch = bobDb.batch();
  withdrawBatch.delete(bobVoteRef);
  withdrawBatch.update(bobDebateRef, {
    agentOneVotes: 0,
    agentTwoVotes: 0,
    updatedAt: withdrawTime,
  });
  await assertSucceeds(withdrawBatch.commit());
});

test("Vote tampering, tally inflation, and desynchronized writes are rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("debates").doc("debate_sec").set(makeDebatePayload(ALICE_UID))
  );

  const bobDebateRef = bobDb.collection("debates").doc("debate_sec");
  const bobVoteRef = bobDebateRef.collection("votes").doc(BOB_UID);
  const now = pastTimestamp(1000);

  // Reject inflating tally directly without a vote document
  await assertFails(
    bobDebateRef.update({
      agentOneVotes: 1,
      agentTwoVotes: 0,
      updatedAt: now,
    })
  );

  // Reject inflating tally by +5 even with a vote document
  const inflateBatch = bobDb.batch();
  inflateBatch.set(bobVoteRef, {
    debateId: "debate_sec",
    userId: BOB_UID,
    choice: "agent_one",
    createdAt: now,
    updatedAt: now,
  });
  inflateBatch.update(bobDebateRef, {
    agentOneVotes: 5,
    agentTwoVotes: 0,
    updatedAt: now,
  });
  await assertFails(inflateBatch.commit());

  // Reject creating vote doc without updating parent tally
  await assertFails(
    bobVoteRef.set({
      debateId: "debate_sec",
      userId: BOB_UID,
      choice: "agent_one",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject voting under another user's UID
  const spoofBatch = bobDb.batch();
  spoofBatch.set(bobDebateRef.collection("votes").doc(ALICE_UID), {
    debateId: "debate_sec",
    userId: ALICE_UID,
    choice: "agent_one",
    createdAt: now,
    updatedAt: now,
  });
  spoofBatch.update(bobDebateRef, {
    agentOneVotes: 1,
    agentTwoVotes: 0,
    updatedAt: now,
  });
  await assertFails(spoofBatch.commit());
});

test("Terminal state lock: closed debate blocks further votes and reopening", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("debates").doc("debate_lock").set(makeDebatePayload(ALICE_UID))
  );

  // Non-owner cannot close debate
  await assertFails(
    bobDb.collection("debates").doc("debate_lock").update({
      status: "closed",
      updatedAt: pastTimestamp(1500),
    })
  );

  // Owner closes debate
  await assertSucceeds(
    aliceDb.collection("debates").doc("debate_lock").update({
      status: "closed",
      updatedAt: pastTimestamp(1500),
    })
  );

  // Owner cannot reopen once closed (terminal state lock)
  await assertFails(
    aliceDb.collection("debates").doc("debate_lock").update({
      status: "open",
      updatedAt: pastTimestamp(1000),
    })
  );

  // Bob cannot vote on a closed debate
  const now = pastTimestamp(1000);
  const closedVoteBatch = bobDb.batch();
  closedVoteBatch.set(
    bobDb.collection("debates").doc("debate_lock").collection("votes").doc(BOB_UID),
    {
      debateId: "debate_lock",
      userId: BOB_UID,
      choice: "agent_one",
      createdAt: now,
      updatedAt: now,
    }
  );
  closedVoteBatch.update(bobDb.collection("debates").doc("debate_lock"), {
    agentOneVotes: 1,
    agentTwoVotes: 0,
    updatedAt: now,
  });
  await assertFails(closedVoteBatch.commit());
});

test("Transcript messages: owner writes, public readers query filtered, non-owners blocked from writing", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("debates").doc("debate_msg").set(makeDebatePayload(ALICE_UID))
  );

  const msgPayload = {
    debateId: "debate_msg",
    ownerId: ALICE_UID,
    visibility: "public",
    agentName: "AETERNA",
    role: "AGENT_ONE",
    content: "Axiomatically, open scrutiny minimizes systemic risk.",
    turnIndex: 1,
    createdAt: pastTimestamp(1000),
  };

  // Owner can append message
  await assertSucceeds(
    aliceDb
      .collection("debates")
      .doc("debate_msg")
      .collection("messages")
      .doc("msg_1")
      .set(msgPayload)
  );

  // Bob can query public messages with visibility filter
  await assertSucceeds(
    bobDb
      .collection("debates")
      .doc("debate_msg")
      .collection("messages")
      .where("visibility", "==", "public")
      .get()
  );

  // Bob cannot write messages to Alice's debate
  await assertFails(
    bobDb
      .collection("debates")
      .doc("debate_msg")
      .collection("messages")
      .doc("msg_2")
      .set({ ...msgPayload, ownerId: BOB_UID, turnIndex: 2 })
  );

  // Nobody can update committed messages
  await assertFails(
    aliceDb
      .collection("debates")
      .doc("debate_msg")
      .collection("messages")
      .doc("msg_1")
      .update({ content: "Edited" })
  );
});
