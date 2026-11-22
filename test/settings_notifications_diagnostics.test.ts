import { JSDOM } from 'jsdom';
import React, { act } from 'react';
import { createRoot, Root } from 'react-dom/client';
import type { User } from 'firebase/auth';
import { EMPTY_USER_DATA, firebaseConfig } from '../src/lib/firebase.ts';

const dom = new JSDOM(
  '<!DOCTYPE html><html><head><title>Settings Notifications & Diagnostics Test</title></head><body><div id="root"></div></body></html>',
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
    (btn) => (btn.textContent || '').trim().includes(text)
  ) as HTMLButtonElement | undefined;
}

async function runSettingsNotificationsAndDiagnosticsTests() {
  console.log('--- Starting Settings Notifications & Diagnostics Tests ---');

  const origGlobalNotification = (globalThis as any).Notification;
  const origWindowNotification = (dom.window as any).Notification;

  (dom.window.URL as any).createObjectURL = () => 'blob:settings-diag-backup';
  (dom.window.URL as any).revokeObjectURL = () => {};
  (globalThis as any).URL = dom.window.URL;
  dom.window.HTMLAnchorElement.prototype.click = () => {};

  const { SettingsView } = await import('../src/components/views/SettingsView.tsx');
  const container = document.getElementById('root')!;

  const setStubNotification = (permission: NotificationPermission | null) => {
    if (permission === null) {
      delete (globalThis as any).Notification;
      delete (dom.window as any).Notification;
      return;
    }
    const stub = {
      permission,
      requestPermission: async () => permission,
    };
    (globalThis as any).Notification = stub;
    (dom.window as any).Notification = stub;
  };

  try {
    // 1. Notifications permission labels for granted / denied / default / unsupported
    const cases: Array<{ perm: NotificationPermission | null; expected: string }> = [
      { perm: 'granted', expected: 'Allowed' },
      { perm: 'denied', expected: 'Blocked in browser settings' },
      { perm: 'default', expected: 'Not asked yet' },
      { perm: null, expected: 'Not supported' },
    ];

    for (const c of cases) {
      dom.window.localStorage.clear();
      setStubNotification(c.perm);
      const root: Root = createRoot(container);
      await act(async () => {
        root.render(
          React.createElement(SettingsView, {
            currentUser: null,
            isCloudSynced: false,
            appData: EMPTY_USER_DATA,
            onLogin: () => {},
            onLogout: () => {},
            onRestoreData: () => {},
            onResetData: () => {},
          })
        );
      });

      const permBadge = document.getElementById('pref-notifications-permission');
      const fullText = container.textContent || '';
      assert(
        Boolean(permBadge && (permBadge.textContent || '').trim() === c.expected) &&
          fullText.includes('Notifications') &&
          fullText.toLowerCase().includes('task and habit reminders'),
        `Notification.permission=${String(c.perm)} renders "${c.expected}" and explains task + habit reminders`
      );

      // Verify existing Task reminders switch still works when permission is granted
      if (c.perm === 'granted') {
        const toggleBtn = document.getElementById('pref-task-reminders-toggle') as HTMLButtonElement;
        assert(toggleBtn.getAttribute('aria-checked') === 'false', 'Task reminders toggle starts unchecked');
        await act(async () => {
          toggleBtn.click();
        });
        assert(
          toggleBtn.getAttribute('aria-checked') === 'true',
          'Task reminders switch still toggles on when Notification.permission is granted'
        );
      }

      await act(async () => {
        root.unmount();
      });
    }

    // 2. Diagnostics: config values, Platform Targets removed, Last backup "Never" -> date, Last cloud sync
    dom.window.localStorage.clear();
    setStubNotification('granted');

    const root: Root = createRoot(container);
    await act(async () => {
      root.render(
        React.createElement(SettingsView, {
          currentUser: null,
          isCloudSynced: false,
          appData: EMPTY_USER_DATA,
          onLogin: () => {},
          onLogout: () => {},
          onRestoreData: () => {},
          onResetData: () => {},
        })
      );
    });

    const diagToggle = findButtonByText(container, 'Advanced & Diagnostics');
    assert(Boolean(diagToggle), 'Advanced & Diagnostics button is rendered');
    await act(async () => {
      diagToggle!.click();
    });

    const diagTextBefore = container.textContent || '';
    const lastBackupBefore = document.getElementById('diagnostics-last-backup');
    assert(
      diagTextBefore.includes(firebaseConfig.firestoreDatabaseId) &&
        diagTextBefore.includes(firebaseConfig.projectId) &&
        !diagTextBefore.includes('Platform Targets') &&
        !diagTextBefore.includes('Desktop KMP') &&
        Boolean(lastBackupBefore && (lastBackupBefore.textContent || '').trim() === 'Never') &&
        document.getElementById('diagnostics-last-cloud-sync') === null,
      'Diagnostics reads config IDs, omits Platform Targets & Last cloud sync when signed out, and shows Last backup "Never"'
    );

    // Click Export JSON Backup -> stores ISO date in 'lifetrack_last_backup_at' and updates Last backup row
    const exportBtn = findButtonByText(container, 'Export JSON Backup');
    assert(Boolean(exportBtn), 'Export JSON Backup button is rendered');
    await act(async () => {
      exportBtn!.click();
    });

    const storedBackupIso = dom.window.localStorage.getItem('lifetrack_last_backup_at');
    const lastBackupAfter = document.getElementById('diagnostics-last-backup');
    const parsedBackupDate = storedBackupIso ? new Date(storedBackupIso) : null;
    assert(
      Boolean(storedBackupIso && parsedBackupDate && !Number.isNaN(parsedBackupDate.getTime())) &&
        Boolean(lastBackupAfter && (lastBackupAfter.textContent || '').trim() !== 'Never') &&
        Boolean(lastBackupAfter && (lastBackupAfter.textContent || '').includes(String(parsedBackupDate!.getFullYear()))),
      `Export JSON Backup saves ISO timestamp in lifetrack_last_backup_at ("${storedBackupIso}") and displays date ("${lastBackupAfter?.textContent}")`
    );

    // Real Firebase user shows Last cloud sync; local user hides it
    const realFirebaseUser = {
      uid: 'firebase_real_diag_123',
      displayName: 'Firebase User',
      email: 'firebase@example.com',
      isAnonymous: false,
      providerData: [{ providerId: 'google.com' }],
    } as unknown as User;

    const syncedAt = new Date('2026-11-22T15:30:00.000Z').getTime();
    await act(async () => {
      root.render(
        React.createElement(SettingsView, {
          currentUser: realFirebaseUser,
          isCloudSynced: true,
          appData: { ...EMPTY_USER_DATA, lastUpdated: syncedAt },
          onLogin: () => {},
          onLogout: () => {},
          onRestoreData: () => {},
          onResetData: () => {},
        })
      );
    });

    const cloudSyncEl = document.getElementById('diagnostics-last-cloud-sync');
    assert(
      Boolean(cloudSyncEl && (cloudSyncEl.textContent || '').includes('2026')),
      `Real Firebase user shows Last cloud sync date ("${cloudSyncEl?.textContent}")`
    );

    const localUser = {
      uid: 'local_device_1',
      displayName: 'Local User',
      email: 'local@device.invalid',
      isAnonymous: true,
      providerData: [{ providerId: 'local' }],
    } as unknown as User;

    await act(async () => {
      root.render(
        React.createElement(SettingsView, {
          currentUser: localUser,
          isCloudSynced: false,
          appData: EMPTY_USER_DATA,
          onLogin: () => {},
          onLogout: () => {},
          onRestoreData: () => {},
          onResetData: () => {},
        })
      );
    });

    assert(
      document.getElementById('diagnostics-last-cloud-sync') === null,
      'Local user hides Last cloud sync row in Diagnostics'
    );

    await act(async () => {
      root.unmount();
    });
  } finally {
    if (origGlobalNotification === undefined) {
      delete (globalThis as any).Notification;
    } else {
      (globalThis as any).Notification = origGlobalNotification;
    }
    if (origWindowNotification === undefined) {
      delete (dom.window as any).Notification;
    } else {
      (dom.window as any).Notification = origWindowNotification;
    }
  }

  console.log('--- All Settings Notifications & Diagnostics Tests Passed! ---');
}

await runSettingsNotificationsAndDiagnosticsTests();
