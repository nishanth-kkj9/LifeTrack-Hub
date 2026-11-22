import { JSDOM } from 'jsdom';
import React, { act } from 'react';
import { createRoot, Root } from 'react-dom/client';
import type { User } from 'firebase/auth';
import {
  deleteCloudUserData,
  EMPTY_USER_DATA,
  LOCAL_STORAGE_KEY,
  LEGACY_STORAGE_KEY,
} from '../src/lib/firebase.ts';

const dom = new JSDOM(
  '<!DOCTYPE html><html><head><title>Settings Delete Account Test</title></head><body><div id="root"></div></body></html>',
  {
    url: 'http://localhost:3000',
    pretendToBeVisual: true,
  }
);

Object.defineProperty(globalThis, 'window', { value: dom.window, writable: true, configurable: true });
Object.defineProperty(globalThis, 'document', { value: dom.window.document, writable: true, configurable: true });
Object.defineProperty(globalThis, 'navigator', { value: dom.window.navigator, writable: true, configurable: true });
Object.defineProperty(globalThis, 'HTMLElement', { value: dom.window.HTMLElement, writable: true, configurable: true });
Object.defineProperty(globalThis, 'HTMLInputElement', { value: dom.window.HTMLInputElement, writable: true, configurable: true });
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

function setInputValue(input: HTMLInputElement, value: string) {
  const nativeSetter = Object.getOwnPropertyDescriptor(
    dom.window.HTMLInputElement.prototype,
    'value'
  )!.set!;
  nativeSetter.call(input, value);
  const tracker = (input as any)._valueTracker;
  if (tracker) tracker.setValue('__prev__');
  input.dispatchEvent(new dom.window.Event('input', { bubbles: true }));
  input.dispatchEvent(new dom.window.Event('change', { bubbles: true }));

  const reactPropsKey = Object.keys(input).find((k) => k.startsWith('__reactProps$'));
  if (reactPropsKey) {
    const props = (input as any)[reactPropsKey];
    if (props?.onChange) {
      props.onChange({
        target: input,
        currentTarget: input,
        preventDefault: () => {},
        stopPropagation: () => {},
      });
    }
  }
}

async function runDeleteAccountTests() {
  console.log('--- Starting Delete Account & Cloud Data Tests ---');

  // --- 1. Unit tests for deleteCloudUserData(uid) with mocked Firestore & Auth ---
  const targetUid = 'uid_owner_123';
  const authUserMock = { uid: targetUid, email: 'owner@example.com' } as unknown as User;
  const operationLog: string[] = [];

  await deleteCloudUserData(targetUid, {
    getAuthUser: () => authUserMock,
    getCollectionRef: (uid, sub) => `users/${uid}/${sub}`,
    getUserDocRef: (uid) => `users/${uid}`,
    getDocs: (async (colPath: string) => {
      operationLog.push(`list:${colPath}`);
      if (colPath === `users/${targetUid}/habits`) {
        return { docs: [{ ref: `${colPath}/h-1` }, { ref: `${colPath}/h-2` }] };
      }
      if (colPath === `users/${targetUid}/metrics`) {
        return { docs: [{ ref: `${colPath}/2026-11-22` }] };
      }
      if (colPath === `users/${targetUid}/syncState`) {
        return { docs: [{ ref: `${colPath}/device-1` }] };
      }
      return { docs: [] };
    }) as any,
    deleteDoc: (async (docPath: string) => {
      operationLog.push(`deleteDoc:${docPath}`);
    }) as any,
    deleteAuthUser: async (u) => {
      operationLog.push(`deleteAuth:${u.uid}`);
    },
  });

  const expectedOrder = [
    `list:users/${targetUid}/habits`,
    `deleteDoc:users/${targetUid}/habits/h-1`,
    `deleteDoc:users/${targetUid}/habits/h-2`,
    `list:users/${targetUid}/metrics`,
    `deleteDoc:users/${targetUid}/metrics/2026-11-22`,
    `list:users/${targetUid}/syncState`,
    `deleteDoc:users/${targetUid}/syncState/device-1`,
    `deleteDoc:users/${targetUid}`,
    `deleteAuth:${targetUid}`,
  ];
  assert(
    JSON.stringify(operationLog) === JSON.stringify(expectedOrder),
    'deleteCloudUserData deletes subcollection docs + users/{uid} before deleting the Auth user (and skips deltas)'
  );

  // auth/requires-recent-login handling
  let reauthCaught: any = null;
  try {
    await deleteCloudUserData(targetUid, {
      getAuthUser: () => authUserMock,
      getCollectionRef: (uid, sub) => `users/${uid}/${sub}`,
      getUserDocRef: (uid) => `users/${uid}`,
      getDocs: (async () => ({ docs: [] })) as any,
      deleteDoc: (async () => {}) as any,
      deleteAuthUser: async () => {
        const err = new Error('Requires recent login') as Error & { code?: string };
        err.code = 'auth/requires-recent-login';
        throw err;
      },
    });
  } catch (err) {
    reauthCaught = err;
  }
  assert(
    reauthCaught !== null &&
      reauthCaught.code === 'auth/requires-recent-login' &&
      String(reauthCaught.message).toLowerCase().includes('sign in again'),
    `deleteCloudUserData handles auth/requires-recent-login by asking user to sign in again (got "${reauthCaught?.message}")`
  );

  // Owner mismatch guard
  let mismatchCalledDelete = false;
  let mismatchErr: any = null;
  try {
    await deleteCloudUserData('other_uid', {
      getAuthUser: () => authUserMock,
      deleteDoc: (async () => {
        mismatchCalledDelete = true;
      }) as any,
      deleteAuthUser: async () => {
        mismatchCalledDelete = true;
      },
    });
  } catch (err) {
    mismatchErr = err;
  }
  assert(
    mismatchErr !== null && !mismatchCalledDelete,
    'deleteCloudUserData rejects mismatched UID without issuing any Firestore or Auth deletions'
  );

  // --- 2. SettingsView UI tests for Danger Zone button visibility & typed "DELETE" dialog ---
  (dom.window.URL as any).createObjectURL = () => 'blob:delete-acct-backup';
  (dom.window.URL as any).revokeObjectURL = () => {};
  (globalThis as any).URL = dom.window.URL;
  dom.window.HTMLAnchorElement.prototype.click = () => {};

  const { SettingsView } = await import('../src/components/views/SettingsView.tsx');
  const container = document.getElementById('root')!;
  const root: Root = createRoot(container);

  // 2a. Signed-out & local user do NOT see "Delete my account and cloud data"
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
  assert(
    findButtonByText(container, 'Delete my account and cloud data') === undefined,
    'Signed-out user does not see "Delete my account and cloud data" button'
  );

  const localUser = {
    uid: 'local_device_profile',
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
    findButtonByText(container, 'Delete my account and cloud data') === undefined,
    'Local profile does not see "Delete my account and cloud data" button'
  );

  // 2b. Real Firebase user sees button, opens typed DELETE dialog, handles reauth error & success
  dom.window.localStorage.setItem(LOCAL_STORAGE_KEY, JSON.stringify(EMPTY_USER_DATA));
  dom.window.localStorage.setItem(LEGACY_STORAGE_KEY, '{"legacy":true}');
  dom.window.localStorage.setItem('lifetrack_local_user', '{"uid":"old"}');

  let shouldFailReauth = true;
  let deletedUids: string[] = [];

  await act(async () => {
    root.render(
      React.createElement(SettingsView, {
        currentUser: {
          uid: targetUid,
          displayName: 'Cloud Owner',
          email: 'owner@example.com',
          isAnonymous: false,
          providerData: [{ providerId: 'google.com' }],
        } as unknown as User,
        isCloudSynced: true,
        appData: EMPTY_USER_DATA,
        onLogin: () => {},
        onLogout: () => {},
        onRestoreData: () => {},
        onResetData: () => {},
        onDeleteCloudAccount: async (uid: string) => {
          if (shouldFailReauth) {
            const err = new Error('Requires recent login') as Error & { code?: string };
            err.code = 'auth/requires-recent-login';
            throw err;
          }
          deletedUids.push(uid);
        },
      })
    );
  });

  const deleteAcctBtn = findButtonByText(container, 'Delete my account and cloud data');
  assert(Boolean(deleteAcctBtn), 'Real Firebase user sees "Delete my account and cloud data" in Danger Zone');

  await act(async () => {
    deleteAcctBtn!.click();
  });

  const dialog = container.querySelector('[role="alertdialog"]');
  const typedInput = document.getElementById('settings-confirm-typed-input') as HTMLInputElement | null;
  const confirmDeleteBtn = dialog
    ? findButtonByText(dialog, 'Delete account and cloud data')
    : undefined;
  const downloadBackupBtn = dialog ? findButtonByText(dialog, 'Download backup first') : undefined;
  const cancelBtn = dialog ? findButtonByText(dialog, 'Cancel') : undefined;

  assert(
    Boolean(dialog && typedInput && confirmDeleteBtn && downloadBackupBtn && cancelBtn) &&
      document.activeElement === cancelBtn &&
      confirmDeleteBtn!.disabled === true,
    'Delete account dialog focuses Cancel, offers Download backup first, and disables confirm until DELETE is typed'
  );

  // Typing wrong text keeps confirm disabled
  await act(async () => {
    setInputValue(typedInput!, 'delete');
  });
  assert(
    confirmDeleteBtn!.disabled === true,
    'Typing lowercase "delete" keeps confirm button disabled'
  );

  // Typing "DELETE" enables confirm
  await act(async () => {
    setInputValue(typedInput!, 'DELETE');
  });
  assert(confirmDeleteBtn!.disabled === false, 'Typing "DELETE" enables confirm button');

  // Re-auth error does NOT clear local data and asks user to sign in again
  await act(async () => {
    confirmDeleteBtn!.click();
    await Promise.resolve();
    await Promise.resolve();
  });

  const alertMsg = container.querySelector('[role="alert"]')?.textContent || '';
  assert(
    alertMsg.toLowerCase().includes('sign in again') &&
      dom.window.localStorage.getItem(LOCAL_STORAGE_KEY) !== null &&
      container.querySelector('[role="alertdialog"]') !== null,
    'auth/requires-recent-login shows re-auth guidance and preserves local data'
  );

  // Success deletes cloud account and clears local data
  shouldFailReauth = false;
  await act(async () => {
    confirmDeleteBtn!.click();
    await Promise.resolve();
    await Promise.resolve();
  });

  assert(
    deletedUids.length === 1 &&
      deletedUids[0] === targetUid &&
      container.querySelector('[role="alertdialog"]') === null &&
      dom.window.localStorage.getItem(LOCAL_STORAGE_KEY) === null &&
      dom.window.localStorage.getItem(LEGACY_STORAGE_KEY) === null &&
      dom.window.localStorage.getItem('lifetrack_local_user') === null,
    'Successful account deletion calls deleteCloudAccount(uid), closes dialog, and clears localStorage data'
  );

  await act(async () => {
    root.unmount();
  });

  console.log('--- All Delete Account & Cloud Data Tests Passed! ---');
}

await runDeleteAccountTests();
