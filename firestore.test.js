import { createRequire } from "node:module";
const require = createRequire(import.meta.url);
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
const ADMIN_UID = "admin_789";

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

test("Support ticket creation succeeds with valid open payload", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertSucceeds(
    unauthDb.collection("support_tickets").doc("ticket_valid_1").set({
      email: "operator@example.com",
      subject: "Question about log export",
      message: "How do I export my ADIF log?",
      appVersion: "1.0.91",
      osVersion: "14",
      deviceModel: "Google Pixel 8",
      status: "open",
      createdAt: new Date(),
    })
  );
});

test("Support ticket creation fails with ghost field (Shadow Update Test)", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(
    unauthDb.collection("support_tickets").doc("ticket_ghost_1").set({
      email: "operator@example.com",
      subject: "Question",
      message: "Hello",
      appVersion: "1.0.91",
      osVersion: "14",
      deviceModel: "Google Pixel 8",
      status: "open",
      createdAt: new Date(),
      isAdmin: true,
    })
  );
});

test("Support ticket creation fails with non-open status", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(
    unauthDb.collection("support_tickets").doc("ticket_closed_1").set({
      email: "operator@example.com",
      subject: "Question",
      message: "Hello",
      appVersion: "1.0.91",
      osVersion: "14",
      deviceModel: "Google Pixel 8",
      status: "closed",
      createdAt: new Date(),
    })
  );
});

test("Unauthenticated user cannot read support tickets", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("support_tickets").doc("ticket_1").set({
      email: "operator@example.com",
      subject: "Subj",
      message: "Msg",
      appVersion: "1.0.91",
      osVersion: "14",
      deviceModel: "Pixel",
      status: "open",
      createdAt: new Date(),
    });
  });

  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("support_tickets").doc("ticket_1").get());
});

test("Authenticated user cannot read another user's support ticket", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("support_tickets").doc("bob_ticket").set({
      email: "bob@example.com",
      subject: "Subj",
      message: "Msg",
      appVersion: "1.0.91",
      osVersion: "14",
      deviceModel: "Pixel",
      status: "open",
      userId: BOB_UID,
      createdAt: new Date(),
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("support_tickets").doc("bob_ticket").get());
});

test("Email spoofing test: unverified admin email cannot read other tickets", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("support_tickets").doc("bob_ticket").set({
      email: "bob@example.com",
      subject: "Subj",
      message: "Msg",
      appVersion: "1.0.91",
      osVersion: "14",
      deviceModel: "Pixel",
      status: "open",
      userId: BOB_UID,
      createdAt: new Date(),
    });
  });

  const spoofedAdminDb = testEnv
    .authenticatedContext(ADMIN_UID, {
      email: "dralon.clinic@gmail.com",
      email_verified: false,
    })
    .firestore();
  await assertFails(spoofedAdminDb.collection("support_tickets").doc("bob_ticket").get());
});

test("Verified admin can read and update support ticket status", async () => {
  const createdAt = new Date(Date.now() - 10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("support_tickets").doc("bob_ticket").set({
      email: "bob@example.com",
      subject: "Subj",
      message: "Msg",
      appVersion: "1.0.91",
      osVersion: "14",
      deviceModel: "Pixel",
      status: "open",
      userId: BOB_UID,
      createdAt,
    });
  });

  const verifiedAdminDb = testEnv
    .authenticatedContext(ADMIN_UID, {
      email: "dralon.clinic@gmail.com",
      email_verified: true,
    })
    .firestore();
  await assertSucceeds(verifiedAdminDb.collection("support_tickets").doc("bob_ticket").get());
  await assertSucceeds(
    verifiedAdminDb.collection("support_tickets").doc("bob_ticket").update({
      status: "resolved",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Public app_config version document can be read, but non-admin cannot write", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("app_config").doc("version").set({
      latest_version_code: 195,
      latest_version_name: "1.0.91",
    });
  });

  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertSucceeds(unauthDb.collection("app_config").doc("version").get());
  await assertFails(
    unauthDb.collection("app_config").doc("version").set({
      latest_version_code: 999,
    })
  );
});
