import { JSDOM } from 'jsdom';
import React, { act } from 'react';
import { createRoot, Root } from 'react-dom/client';
import type { User } from 'firebase/auth';
import type { UserAppData } from '../src/types/index.ts';

const dom = new JSDOM(
  '<!DOCTYPE html><html><head><title>Settings Confirm Dialogs Test</title></head><body><div id="root"></div></body></html>',
  {
    url: 'http://localhost:3000',
    pretendToBeVisual: true,
  }
);

Object.defineProperty(globalThis, 'window', { value: dom.window, writable: true, configurable: true });
Object.defineProperty(globalThis, 'document', { value: dom.window.document, writable: true, configurable: true });
Object.defineProperty(globalThis, 'navigator', { value: dom.window.navigator, writable: true, configurable: true });
Object.defineProperty(globalThis, 'HTMLElement', { value: dom.window.HTMLElement, writable: true, configurable: true });
Object.defineProperty(globalThis, 'localStorage', { value: dom.window.localStorage, writable: true, configurable: true });
(globalThis as any).IS_REACT_ACT_ENVIRONMENT = true;

function assert(condition: boolean, message: string) {
  if (!condition) {
    console.error(`✗ FAIL: ${message}`);
    throw new Error(`Assertion failed: ${message}`);
  }
  console.log(`  ✓ ${message}`);
}

function findButtonByText(container: ParentNode, text: string): HTMLButtonElement | undefined {
  return Array.from(container.querySelectorAll('button')).find(
    (btn) => (btn.textContent || '').trim() === text
  ) as HTMLButtonElement | undefined;
}

async function runSettingsConfirmDialogTests() {
  console.log('--- Starting Settings Confirm Dialogs Tests ---');

  // Track downloads cleanly in JSDOM
  const downloadedPayloads: string[] = [];
  let downloadCount = 0;
  (dom.window as any).Blob = class MockBlob {
    parts: any[];
    constructor(parts: any[]) {
      this.parts = parts;
      downloadedPayloads.push(parts.map(String).join(''));
    }
  };
  (globalThis as any).Blob = (dom.window as any).Blob;
  (dom.window.URL as any).createObjectURL = () => {
    downloadCount += 1;
    return `blob:settings-backup-${downloadCount}`;
  };
  (dom.window.URL as any).revokeObjectURL = () => {};
  (globalThis as any).URL = dom.window.URL;
  dom.window.HTMLAnchorElement.prototype.click = () => {};

  const { SettingsView } = await import('../src/components/views/SettingsView.tsx');

  const now = Date.now();
  const sampleAppData: UserAppData = {
    tasks: [
      {
        id: 't-1',
        title: 'Task One',
        category: 'study',
        priority: 'medium',
        dueDate: '2026-11-22',
        completed: false,
        subtasks: [],
        createdAt: now,
      },
      {
        id: 't-2',
        title: 'Task Two',
        category: 'work',
        priority: 'high',
        dueDate: '2026-11-23',
        completed: true,
        completedAt: now,
        subtasks: [],
        createdAt: now,
      },
    ],
    habits: [
      {
        id: 'h-1',
        name: 'Morning Walk',
        targetDaysPerWeek: 7,
        completedDates: ['2026-11-22'],
        streak: 1,
        bestStreak: 1,
        createdAt: now,
      },
    ],
    notes: [
      {
        id: 'n-1',
        title: 'Study Note',
        content: 'Review chapter 4',
        category: 'Study',
        updatedAt: now,
        createdAt: now,
      },
    ],
    transactions: [],
    budget: { monthlyBudget: 5000, savingsGoal: 1000 },
    exams: [],
    dailyMetrics: [],
    version: 1,
    lastUpdated: now,
  };

  const container = document.getElementById('root')!;
  const root: Root = createRoot(container);

  let loadDemoCalls = 0;
  let resetCalls = 0;

  const renderSettings = async (currentUser: User | null) => {
    await act(async () => {
      root.render(
        React.createElement(SettingsView, {
          currentUser,
          isCloudSynced: Boolean(currentUser && currentUser.isAnonymous !== true),
          appData: sampleAppData,
          onLogin: () => {},
          onLogout: () => {},
          onRestoreData: () => {},
          onResetData: () => {
            resetCalls += 1;
          },
          onLoadDemoData: () => {
            loadDemoCalls += 1;
          },
        })
      );
    });
  };

  // --- 1. Load Sample Data confirmation flow ---
  await renderSettings(null);
  assert(
    container.querySelector('[role="alertdialog"]') === null,
    'No confirmation dialog is open initially'
  );

  const loadSampleBtn = findButtonByText(container, 'Load Sample Data');
  assert(Boolean(loadSampleBtn), 'Load Sample Data button is rendered');

  await act(async () => {
    loadSampleBtn!.click();
  });

  const sampleDialog = container.querySelector('[role="alertdialog"]');
  const sampleCancelBtn = sampleDialog ? findButtonByText(sampleDialog, 'Cancel') : undefined;
  const sampleDownloadBtn = sampleDialog
    ? findButtonByText(sampleDialog, 'Download backup first')
    : undefined;
  const sampleConfirmBtn = sampleDialog
    ? findButtonByText(sampleDialog, 'Replace with sample data')
    : undefined;
  const sampleDialogText = sampleDialog?.textContent || '';

  assert(
    Boolean(sampleDialog && sampleCancelBtn && sampleDownloadBtn && sampleConfirmBtn) &&
      sampleDialogText.includes('Replace your current data with sample data?') &&
      sampleDialogText.includes('You currently have 2 tasks, 1 habit, 1 note, 0 transactions, 0 exams, 0 daily logs') &&
      document.activeElement === sampleCancelBtn &&
      loadDemoCalls === 0,
    'Clicking Load Sample Data opens alertdialog with counts, expected buttons, focus on Cancel, and makes no data change yet'
  );

  // Download backup first inside sample dialog
  await act(async () => {
    sampleDownloadBtn!.click();
  });
  assert(
    downloadCount === 1 &&
      downloadedPayloads.some((p) => p.includes('"Task One"')) &&
      container.querySelector('[role="alertdialog"]') !== null &&
      loadDemoCalls === 0,
    'Download backup first exports current appData JSON without closing dialog or loading sample data'
  );

  // Cancel keeps existing tasks and calls nothing
  await act(async () => {
    sampleCancelBtn!.click();
  });
  assert(
    container.querySelector('[role="alertdialog"]') === null && loadDemoCalls === 0,
    'Clicking Cancel in Load Sample Data dialog closes it and preserves existing tasks'
  );

  // Escape key also cancels
  await act(async () => {
    findButtonByText(container, 'Load Sample Data')!.click();
  });
  assert(
    container.querySelector('[role="alertdialog"]') !== null,
    'Reopening Load Sample Data dialog renders alertdialog'
  );
  await act(async () => {
    document.dispatchEvent(new dom.window.KeyboardEvent('keydown', { key: 'Escape', bubbles: true }));
  });
  assert(
    container.querySelector('[role="alertdialog"]') === null && loadDemoCalls === 0,
    'Pressing Escape cancels Load Sample Data dialog without mutating data'
  );

  // Confirm replaces with sample data
  await act(async () => {
    findButtonByText(container, 'Load Sample Data')!.click();
  });
  await act(async () => {
    findButtonByText(container.querySelector('[role="alertdialog"]')!, 'Replace with sample data')!.click();
  });
  assert(
    container.querySelector('[role="alertdialog"]') === null && loadDemoCalls === 1,
    'Confirming "Replace with sample data" calls onLoadDemoData once and closes dialog'
  );

  // --- 2. Reset All Local Data confirmation flow (null user & anonymous local user) ---
  const resetBtn = findButtonByText(container, 'Reset All Local Data');
  assert(Boolean(resetBtn), 'Reset All Local Data button is rendered');

  await act(async () => {
    resetBtn!.click();
  });

  const resetDialogNull = container.querySelector('[role="alertdialog"]');
  const resetCancelNull = resetDialogNull ? findButtonByText(resetDialogNull, 'Cancel') : undefined;
  const resetDownloadNull = resetDialogNull
    ? findButtonByText(resetDialogNull, 'Download backup first')
    : undefined;
  const resetConfirmNull = resetDialogNull
    ? findButtonByText(resetDialogNull, 'Delete all data')
    : undefined;
  const resetTextNull = resetDialogNull?.textContent || '';
  const fullPageText = container.textContent || '';

  assert(
    Boolean(resetDialogNull && resetCancelNull && resetDownloadNull && resetConfirmNull) &&
      document.activeElement === resetCancelNull &&
      resetTextNull.includes('This will delete all your data and leave the app empty. Sample data is not reloaded.') &&
      resetTextNull.includes('You currently have 2 tasks, 1 habit, 1 note') &&
      !resetTextNull.includes('Your cloud copy will be emptied too.') &&
      !fullPageText.toLowerCase().includes('starter items') &&
      resetCalls === 0,
    'Reset dialog for null user states empty reset truth, includes counts and Download backup first, omits cloud copy note and "starter items", and focuses Cancel'
  );

  await act(async () => {
    resetCancelNull!.click();
  });
  assert(
    container.querySelector('[role="alertdialog"]') === null && resetCalls === 0,
    'Cancelling Reset dialog does not invoke onResetData'
  );

  // Anonymous offline/local fallback profile should NOT mention cloud copy
  const localAnonUser = {
    uid: 'local_123456',
    email: 'local@example.com',
    isAnonymous: true,
  } as unknown as User;
  await renderSettings(localAnonUser);
  await act(async () => {
    findButtonByText(container, 'Reset All Local Data')!.click();
  });
  const resetTextAnon = container.querySelector('[role="alertdialog"]')?.textContent || '';
  assert(
    resetTextAnon.includes('This will delete all your data and leave the app empty. Sample data is not reloaded.') &&
      !resetTextAnon.includes('Your cloud copy will be emptied too.'),
    'Reset dialog for anonymous/local profile does not mention cloud copy'
  );
  await act(async () => {
    document.dispatchEvent(new dom.window.KeyboardEvent('keydown', { key: 'Escape', bubbles: true }));
  });
  assert(
    container.querySelector('[role="alertdialog"]') === null && resetCalls === 0,
    'Pressing Escape cancels Reset dialog without calling onResetData'
  );

  // --- 3. Reset confirmation flow for a real signed-in Firebase user ---
  const realFirebaseUser = {
    uid: 'firebase_real_uid_999',
    email: 'student@example.com',
    isAnonymous: false,
  } as unknown as User;
  await renderSettings(realFirebaseUser);
  await act(async () => {
    findButtonByText(container, 'Reset All Local Data')!.click();
  });

  const resetDialogCloud = container.querySelector('[role="alertdialog"]')!;
  const resetTextCloud = resetDialogCloud.textContent || '';
  assert(
    resetTextCloud.includes('This will delete all your data and leave the app empty. Sample data is not reloaded.') &&
      resetTextCloud.includes('Your cloud copy will be emptied too.') &&
      resetTextCloud.includes('2 tasks, 1 habit, 1 note'),
    'Reset dialog for real Firebase user adds "Your cloud copy will be emptied too." alongside counts'
  );

  const prevDownloadCount = downloadCount;
  await act(async () => {
    findButtonByText(resetDialogCloud, 'Download backup first')!.click();
  });
  assert(
    downloadCount === prevDownloadCount + 1 &&
      container.querySelector('[role="alertdialog"]') !== null &&
      resetCalls === 0,
    'Download backup first in Reset dialog exports JSON backup without calling onResetData'
  );

  await act(async () => {
    findButtonByText(resetDialogCloud, 'Delete all data')!.click();
  });
  assert(
    container.querySelector('[role="alertdialog"]') === null && resetCalls === 1,
    'Confirming Delete all data invokes onResetData once and closes dialog'
  );

  await act(async () => {
    root.unmount();
  });

  console.log('--- All Settings Confirm Dialogs Tests Passed! ---');
}

await runSettingsConfirmDialogTests();
