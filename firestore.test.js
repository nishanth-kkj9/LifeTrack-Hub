import { test, before, after, beforeEach } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} from '@firebase/rules-unit-testing';

const PROJECT_ID = 'gen-lang-client-0676204001';
const DB_ID = 'ai-studio-android-lifetrac-4cc881a0-4730-42a4-bbb7-6ae5ac7d8426';

let testEnv;

before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      databaseId: DB_ID,
      rules: fs.readFileSync('./firestore.rules', 'utf8'),
      host: '127.0.0.1',
      port: 8085,
    },
  });
});

beforeEach(async () => {
  await testEnv.clearFirestore();
});

after(async () => {
  await testEnv.cleanup();
});

const validUserDoc = () => ({
  tasks: [],
  transactions: [],
  recurringTransactions: [],
  budget: { monthlyBudget: 8000, savingsGoal: 2000, categoryBudgets: {}, rollover: true },
  exams: [],
  habits: [],
  notes: [],
  dailyMetrics: [],
  vtuProfile: { usn: '1MS22CS084', scheme: '2022', currentSemester: 3 },
  masterPlan: '',
  lastUpdated: Date.now(),
  version: 1,
});

test('unauthenticated read and write are denied', async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.doc('users/user-a').get());
  await assertFails(unauth.doc('users/user-a').set(validUserDoc()));
});

test('cross-user read, write, and delete are denied', async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().doc('users/user-a').set(validUserDoc());
  });
  const userB = testEnv.authenticatedContext('user-b').firestore();
  await assertFails(userB.doc('users/user-a').get());
  await assertFails(userB.doc('users/user-a').set(validUserDoc()));
  await assertFails(userB.doc('users/user-a').delete());
});

test('owner can create, read, update, and delete valid user document', async () => {
  const userA = testEnv.authenticatedContext('user-a').firestore();
  const ref = userA.doc('users/user-a');
  await assertSucceeds(ref.set(validUserDoc()));
  const snap = await assertSucceeds(ref.get());
  assert.equal(snap.exists, true);
  await assertSucceeds(ref.update({ masterPlan: 'Sem 3 Distinction', lastUpdated: Date.now() }));
  await assertSucceeds(ref.delete());
});

test('rejects unknown extra fields and missing lastUpdated', async () => {
  const userA = testEnv.authenticatedContext('user-a').firestore();
  const ref = userA.doc('users/user-a');
  await assertFails(ref.set({ ...validUserDoc(), role: 'admin' }));
  const { lastUpdated, ...noStamp } = validUserDoc();
  await assertFails(ref.set(noStamp));
});

test('listing /users collection is denied', async () => {
  const userA = testEnv.authenticatedContext('user-a').firestore();
  await assertFails(userA.collection('users').get());
});
