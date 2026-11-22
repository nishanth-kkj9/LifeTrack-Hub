import fs from 'fs';
import path from 'path';
import type { AddressInfo } from 'net';
import { JSDOM } from 'jsdom';
import React, { act } from 'react';
import { createRoot, Root } from 'react-dom/client';
import type { User } from 'firebase/auth';
import { createGoogleUserProfile, EMPTY_USER_DATA } from '../src/lib/firebase.ts';

const PLAYWRIGHT_CORE_PATHS = [
  '/usr/local/share/bun-global/node_modules/playwright-core/index.mjs',
  'playwright-core',
];

function findChromiumExecutable(): string | undefined {
  const candidates: string[] = [];
  const msPlaywrightDir = '/ms-playwright';
  if (fs.existsSync(msPlaywrightDir)) {
    for (const entry of fs.readdirSync(msPlaywrightDir)) {
      if (entry.startsWith('chromium_headless_shell-')) {
        candidates.push(
          path.join(msPlaywrightDir, entry, 'chrome-headless-shell-linux64', 'chrome-headless-shell')
        );
      } else if (entry.startsWith('chromium-')) {
        candidates.push(path.join(msPlaywrightDir, entry, 'chrome-linux', 'chrome'));
      }
    }
  }
  candidates.push('/usr/bin/chromium', '/usr/bin/chromium-browser', '/usr/bin/google-chrome');
  return candidates.find((p) => fs.existsSync(p));
}

async function loadPlaywrightCore(): Promise<any> {
  for (const modPath of PLAYWRIGHT_CORE_PATHS) {
    try {
      return await import(modPath);
    } catch {
      // try next
    }
  }
  throw new Error('Could not locate playwright-core for settings local user browser test.');
}

function assert(condition: boolean, message: string) {
  if (!condition) {
    console.error(`✗ FAIL: ${message}`);
    throw new Error(`Assertion failed: ${message}`);
  }
  console.log(`  ✓ ${message}`);
}

async function runBrowserLocalUserTest() {
  console.log('--- Starting Settings Local User Browser & Component Tests ---');

  const distAssetsDir = path.resolve(process.cwd(), 'dist', 'assets');
  if (!fs.existsSync(distAssetsDir)) {
    throw new Error('dist/assets directory does not exist. Run "npm run build" first.');
  }

  const prevNodeEnv = process.env.NODE_ENV;
  process.env.NODE_ENV = 'production';

  const { createAppServer } = await import('../server.ts');
  const server = await createAppServer({ port: 0, host: '127.0.0.1' });

  const { chromium } = await loadPlaywrightCore();
  const executablePath = findChromiumExecutable();
  const browser = await chromium.launch({
    ...(executablePath ? { executablePath } : {}),
    headless: true,
    args: ['--no-sandbox', '--disable-setuid-sandbox'],
  });

  try {
    const addr = server.address() as AddressInfo;
    const baseUrl = `http://127.0.0.1:${addr.port}`;

    const localProfile = createGoogleUserProfile('local@device.invalid', 'Local User');

    const context = await browser.newContext({ viewport: { width: 1280, height: 800 } });
    await context.addInitScript(
      ({ profile }) => {
        localStorage.setItem('lifetrack_local_user', JSON.stringify(profile));
      },
      { profile: localProfile }
    );

    const page = await context.newPage();
    const pageErrors: string[] = [];
    page.on('pageerror', (err: Error) => pageErrors.push(err.message));

    await page.goto(baseUrl, { waitUntil: 'domcontentloaded' });
    await page.waitForSelector('#tab-nav-settings', { timeout: 10000 });
    await page.click('#tab-nav-settings');
    await page.waitForSelector('#settings-view', { timeout: 10000 });

    const settingsInfo = await page.evaluate(() => {
      const view = document.getElementById('settings-view');
      const text = view?.innerText || '';
      const buttonLabels = Array.from(view?.querySelectorAll('button') || []).map((b) =>
        (b.textContent || '').trim()
      );
      return { text, buttonLabels };
    });

    assert(
      !settingsInfo.text.includes('local@device.invalid'),
      'Browser with seeded lifetrack_local_user does not show "local@device.invalid"'
    );
    assert(
      settingsInfo.text.includes('This device only'),
      'Browser with seeded lifetrack_local_user shows "This device only" instead of email'
    );
    assert(
      settingsInfo.text.includes(
        'Your data is saved in this browser only. Sign in with Google to sync across devices.'
      ),
      'Browser with seeded lifetrack_local_user shows local-only section subtitle'
    );
    assert(
      !settingsInfo.text.includes('UID:'),
      'Browser with seeded lifetrack_local_user hides the UID row'
    );
    assert(
      !settingsInfo.buttonLabels.includes('Sync Now'),
      'Browser with seeded lifetrack_local_user has no "Sync Now" button'
    );
    assert(
      !settingsInfo.buttonLabels.includes('Switch Account') &&
        settingsInfo.buttonLabels.includes('Sign in with Google'),
      'Browser with seeded lifetrack_local_user labels Switch Account as "Sign in with Google"'
    );
    assert(pageErrors.length === 0, `Zero uncaught page errors (got ${pageErrors.length})`);

    await context.close();
  } finally {
    await browser.close();
    await new Promise<void>((resolve) => server.close(() => resolve()));
    process.env.NODE_ENV = prevNodeEnv;
  }
}

async function runJsdomUserVariantsTest() {
  const dom = new JSDOM(
    '<!DOCTYPE html><html><head><title>Settings Local vs Firebase User Test</title></head><body><div id="root"></div></body></html>',
    { url: 'http://localhost:3000', pretendToBeVisual: true }
  );

  Object.defineProperty(globalThis, 'window', { value: dom.window, writable: true, configurable: true });
  Object.defineProperty(globalThis, 'document', { value: dom.window.document, writable: true, configurable: true });
  Object.defineProperty(globalThis, 'navigator', { value: dom.window.navigator, writable: true, configurable: true });
  Object.defineProperty(globalThis, 'HTMLElement', { value: dom.window.HTMLElement, writable: true, configurable: true });
  Object.defineProperty(globalThis, 'localStorage', { value: dom.window.localStorage, writable: true, configurable: true });
  (globalThis as any).IS_REACT_ACT_ENVIRONMENT = true;

  const { SettingsView } = await import('../src/components/views/SettingsView.tsx');
  const container = document.getElementById('root')!;
  const root: Root = createRoot(container);

  // 1. User identified by providerData[0].providerId === 'local' even with arbitrary uid
  const providerLocalUser = {
    uid: 'offline_profile_1',
    displayName: 'Offline Student',
    email: 'local@device.invalid',
    isAnonymous: true,
    providerData: [{ providerId: 'local' }],
  } as unknown as User;

  await act(async () => {
    root.render(
      React.createElement(SettingsView, {
        currentUser: providerLocalUser,
        isCloudSynced: false,
        appData: EMPTY_USER_DATA,
        onLogin: () => {},
        onLogout: () => {},
        onRestoreData: () => {},
        onResetData: () => {},
        onForceSync: () => {},
      })
    );
  });

  const providerLocalText = container.textContent || '';
  const providerLocalButtons = Array.from(container.querySelectorAll('button')).map((b) =>
    (b.textContent || '').trim()
  );
  assert(
    providerLocalText.includes('This device only') &&
      !providerLocalText.includes('local@device.invalid') &&
      !providerLocalText.includes('UID:') &&
      !providerLocalButtons.includes('Sync Now') &&
      providerLocalButtons.includes('Sign in with Google') &&
      providerLocalText.includes(
        'Your data is saved in this browser only. Sign in with Google to sync across devices.'
      ),
    'providerData[0].providerId === "local" uses local-only Settings card even when onForceSync is provided'
  );

  // 2. User identified solely by uid.startsWith('local_')
  const prefixLocalUser = {
    uid: 'local_device_profile',
    displayName: 'Local Device',
    email: 'local@device.invalid',
    providerData: [],
  } as unknown as User;

  await act(async () => {
    root.render(
      React.createElement(SettingsView, {
        currentUser: prefixLocalUser,
        isCloudSynced: false,
        appData: EMPTY_USER_DATA,
        onLogin: () => {},
        onLogout: () => {},
        onRestoreData: () => {},
        onResetData: () => {},
        onForceSync: () => {},
      })
    );
  });

  const prefixLocalText = container.textContent || '';
  const prefixLocalButtons = Array.from(container.querySelectorAll('button')).map((b) =>
    (b.textContent || '').trim()
  );
  assert(
    prefixLocalText.includes('This device only') &&
      !prefixLocalText.includes('local@device.invalid') &&
      !prefixLocalText.includes('UID:') &&
      !prefixLocalButtons.includes('Sync Now') &&
      prefixLocalButtons.includes('Sign in with Google'),
    'uid.startsWith("local_") uses local-only Settings card'
  );

  // 3. Real Firebase user keeps original card completely intact
  const realUser = {
    uid: 'firebase_real_uid_777',
    displayName: 'Real Student',
    email: 'realuser@gmail.com',
    isAnonymous: false,
    providerData: [{ providerId: 'google.com' }],
  } as unknown as User;

  await act(async () => {
    root.render(
      React.createElement(SettingsView, {
        currentUser: realUser,
        isCloudSynced: true,
        appData: EMPTY_USER_DATA,
        onLogin: () => {},
        onLogout: () => {},
        onRestoreData: () => {},
        onResetData: () => {},
        onForceSync: () => {},
      })
    );
  });

  const realText = container.textContent || '';
  const realButtons = Array.from(container.querySelectorAll('button')).map((b) =>
    (b.textContent || '').trim()
  );
  assert(
    realText.includes('realuser@gmail.com') &&
      !realText.includes('This device only') &&
      realText.includes('UID:') &&
      realText.includes('firebase_r...') &&
      realButtons.includes('Sync Now') &&
      realButtons.includes('Switch Account') &&
      realText.includes('Sync tasks, habits, transactions, and notes across all your devices in real time.'),
    'Real Firebase user keeps email, UID row, Sync Now, Switch Account, and real-time sync subtitle unchanged'
  );

  await act(async () => {
    root.unmount();
  });

  console.log('--- All Settings Local User Browser & Component Tests Passed! ---');
}

await runBrowserLocalUserTest();
await runJsdomUserVariantsTest();
