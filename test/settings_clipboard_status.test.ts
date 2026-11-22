import { JSDOM } from 'jsdom';
import React, { act } from 'react';
import { createRoot, Root } from 'react-dom/client';
import type { User } from 'firebase/auth';
import type { UserAppData } from '../src/types/index.ts';

const dom = new JSDOM(
  '<!DOCTYPE html><html><head><title>Settings Clipboard & Status Timer Test</title></head><body><div id="root"></div></body></html>',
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

async function runSettingsClipboardAndStatusTests() {
  console.log('--- Starting Settings Clipboard & Status Timer Tests ---');

  let unhandledRejections = 0;
  const onUnhandled = () => {
    unhandledRejections += 1;
  };
  process.on('unhandledRejection', onUnhandled);

  const origClipboardDesc = Object.getOwnPropertyDescriptor(dom.window.navigator, 'clipboard');
  const origExecCommand = (dom.window.document as any).execCommand;
  const origSetTimeout = globalThis.setTimeout;
  const origClearTimeout = globalThis.clearTimeout;

  // Mock download hooks cleanly in JSDOM
  (dom.window.URL as any).createObjectURL = () => 'blob:settings-backup-status';
  (dom.window.URL as any).revokeObjectURL = () => {};
  (globalThis as any).URL = dom.window.URL;
  dom.window.HTMLAnchorElement.prototype.click = () => {};

  const { SettingsView } = await import('../src/components/views/SettingsView.tsx');

  const now = Date.now();
  const sampleAppData: UserAppData = {
    tasks: [
      {
        id: 't-1',
        title: 'Task 1',
        category: 'study',
        priority: 'medium',
        dueDate: '2026-11-22',
        completed: false,
        subtasks: [],
        createdAt: now,
      },
      {
        id: 't-2',
        title: 'Task 2',
        category: 'work',
        priority: 'high',
        dueDate: '2026-11-23',
        completed: false,
        subtasks: [],
        createdAt: now,
      },
    ],
    habits: [
      {
        id: 'h-1',
        name: 'Read',
        targetDaysPerWeek: 7,
        completedDates: [],
        streak: 0,
        bestStreak: 0,
        createdAt: now,
      },
    ],
    notes: [
      {
        id: 'n-1',
        title: 'Note',
        content: 'Body',
        category: 'General',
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

  const realFirebaseUser = {
    uid: 'firebase_uid_copy_test_999',
    displayName: 'Test Student',
    email: 'student@example.com',
    isAnonymous: false,
    providerData: [{ providerId: 'google.com' }],
  } as unknown as User;

  const container = document.getElementById('root')!;
  const root: Root = createRoot(container);

  // Controllable virtual clock for setTimeout / clearTimeout
  let fakeNow = 0;
  let nextTimerId = 1000;
  const activeTimers = new Map<number, { runAt: number; cb: () => void }>();
  let clearedTimerCount = 0;

  (globalThis as any).setTimeout = (fn: (...args: any[]) => void, ms = 0, ...args: any[]) => {
    const id = nextTimerId++;
    activeTimers.set(id, {
      runAt: fakeNow + Number(ms || 0),
      cb: () => fn(...args),
    });
    return id as any;
  };
  (globalThis as any).clearTimeout = (id: any) => {
    if (typeof id === 'number' && activeTimers.delete(id)) {
      clearedTimerCount += 1;
    }
  };

  const advanceClockTo = async (targetMs: number) => {
    while (true) {
      let nextEntry: [number, { runAt: number; cb: () => void }] | null = null;
      for (const entry of activeTimers.entries()) {
        if (entry[1].runAt <= targetMs && (!nextEntry || entry[1].runAt < nextEntry[1].runAt)) {
          nextEntry = entry;
        }
      }
      if (!nextEntry) break;
      const [id, timer] = nextEntry;
      activeTimers.delete(id);
      fakeNow = timer.runAt;
      await act(async () => {
        timer.cb();
      });
    }
    fakeNow = targetMs;
  };

  try {
    await act(async () => {
      root.render(
        React.createElement(SettingsView, {
          currentUser: realFirebaseUser,
          isCloudSynced: true,
          appData: sampleAppData,
          onLogin: () => {},
          onLogout: () => {},
          onRestoreData: () => {},
          onResetData: () => {},
        })
      );
    });

    // 1. Failed clipboard copy -> no uncaught error/rejection, shows "Couldn't copy"
    Object.defineProperty(dom.window.navigator, 'clipboard', {
      value: {
        writeText: () => Promise.reject(new Error('Permission denied')),
      },
      configurable: true,
      writable: true,
    });
    (dom.window.document as any).execCommand = () => false;

    const uidBtn = Array.from(container.querySelectorAll('button')).find((b) =>
      (b.textContent || '').includes('firebase_u...')
    ) as HTMLButtonElement | undefined;
    assert(Boolean(uidBtn), 'Real Firebase user UID copy button is rendered');

    await act(async () => {
      uidBtn!.click();
      await Promise.resolve();
      await Promise.resolve();
    });

    const failStatus = container.querySelector('[role="status"][aria-live="polite"]');
    assert(
      Boolean(failStatus && (failStatus.textContent || '').includes("Couldn't copy")) &&
        !(uidBtn!.textContent || '').includes('Copied!') &&
        unhandledRejections === 0,
      'Failed clipboard shows "Couldn\'t copy" in aria-live="polite" status with zero unhandled rejections'
    );

    // Clear that status before testing rapid sequential statuses
    await advanceClockTo(4000);
    assert(
      container.querySelector('[role="status"]') === null,
      'Failure status clears cleanly after its timeout'
    );

    // 2. Successful clipboard copy -> copies UID and shows Copied!
    let copiedText = '';
    Object.defineProperty(dom.window.navigator, 'clipboard', {
      value: {
        writeText: async (text: string) => {
          copiedText = text;
        },
      },
      configurable: true,
      writable: true,
    });

    await act(async () => {
      uidBtn!.click();
      await Promise.resolve();
      await Promise.resolve();
    });
    assert(
      copiedText === realFirebaseUser.uid && (uidBtn!.textContent || '').includes('Copied!'),
      'Successful clipboard copy copies full UID via safe copyText helper and updates label'
    );

    // 3. Two quick status messages: second is NOT cleared early by first timer
    const clearedBeforeSecond = clearedTimerCount;
    const btn24h = document.getElementById('pref-time-format-24h') as HTMLButtonElement;
    const exportJsonBtn = findButtonByText(container, 'Export JSON Backup');
    assert(Boolean(btn24h && exportJsonBtn), '24-Hour and Export JSON Backup buttons are rendered');

    // First status at t = 4000 (duration 2500ms -> would expire at t = 6500)
    await act(async () => {
      btn24h.click();
    });
    const firstStatus = container.querySelector('[role="status"][aria-live="polite"]');
    assert(
      Boolean(firstStatus && (firstStatus.textContent || '').includes('Time format updated to 24-Hour')),
      'First status ("Time format updated to 24-Hour") is visible immediately'
    );

    // Advance 1500ms to t = 5500, then trigger second status (duration 3500ms -> expires at t = 9000)
    await advanceClockTo(5500);
    await act(async () => {
      exportJsonBtn!.click();
    });

    const exportStatus = container.querySelector('[role="status"][aria-live="polite"]');
    assert(
      clearedTimerCount > clearedBeforeSecond &&
        Boolean(
          exportStatus &&
            (exportStatus.textContent || '').includes(
              'Backup downloaded (2 tasks, 1 habit, 1 note, 0 transactions, 0 exams, 0 daily logs)'
            )
        ),
      'Export JSON Backup clears previous status timer and announces aria-live="polite" counts summary'
    );

    // Advance past t = 6500 (when the first 2500ms timer would have fired) to t = 6600
    await advanceClockTo(6600);
    const stillVisibleStatus = container.querySelector('[role="status"][aria-live="polite"]');
    assert(
      Boolean(
        stillVisibleStatus &&
          (stillVisibleStatus.textContent || '').includes('Backup downloaded (2 tasks, 1 habit, 1 note')
      ),
      'Second status is NOT cleared early when first timer duration elapses'
    );

    // Advance past t = 9000 (when second 3500ms timer expires)
    await advanceClockTo(9100);
    assert(
      container.querySelector('[role="status"]') === null,
      'Second status clears normally after its full duration'
    );

    assert(unhandledRejections === 0, 'Zero unhandled promise rejections across all tests');

    await act(async () => {
      root.unmount();
    });
  } finally {
    globalThis.setTimeout = origSetTimeout;
    globalThis.clearTimeout = origClearTimeout;
    process.off('unhandledRejection', onUnhandled);
    if (origClipboardDesc) {
      Object.defineProperty(dom.window.navigator, 'clipboard', origClipboardDesc);
    }
    (dom.window.document as any).execCommand = origExecCommand;
  }

  console.log('--- All Settings Clipboard & Status Timer Tests Passed! ---');
}

await runSettingsClipboardAndStatusTests();
