import fs from 'fs';
import path from 'path';
import type { AddressInfo } from 'net';
import { getLocalDateString } from '../src/lib/dateUtils.ts';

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
      // try next path
    }
  }
  throw new Error('Could not locate playwright-core for settings view browser test.');
}

function assert(condition: boolean, message: string) {
  if (!condition) {
    console.error(`✗ FAIL: ${message}`);
    throw new Error(`Assertion failed: ${message}`);
  }
  console.log(`  ✓ ${message}`);
}

async function runSettingsViewBrowserTests() {
  console.log('--- Starting Headless Chromium Settings View End-to-End Tests ---');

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
    const todayStr = getLocalDateString();
    const now = Date.now();

    const seededAppData = {
      tasks: [
        {
          id: 'seed-task-keep',
          title: 'Keep Existing Task',
          category: 'study',
          priority: 'medium',
          dueDate: todayStr,
          completed: false,
          subtasks: [],
          createdAt: now,
        },
      ],
      transactions: [],
      recurringTransactions: [],
      budget: { monthlyBudget: 5000, savingsGoal: 1000 },
      exams: [],
      habits: [],
      notes: [],
      dailyMetrics: [],
      version: 1,
      lastUpdated: now,
    };

    const pageErrors: string[] = [];

    // --- Part 1: Desktop 1280px (preferences persist after reload, stubbed Notification, import errors & Cancel, overflow) ---
    const context1280 = await browser.newContext({ viewport: { width: 1280, height: 800 } });
    await context1280.addInitScript(`
      (() => {
        const initialData = ${JSON.stringify(JSON.stringify(seededAppData))};
        if (!localStorage.getItem('lifetrack_app_data_v1')) {
          localStorage.setItem('lifetrack_app_data_v1', initialData);
        }
        const StubNotification = function () {};
        StubNotification.permission = 'default';
        StubNotification.requestPermission = async () => {
          StubNotification.permission = 'granted';
          return 'granted';
        };
        Object.defineProperty(window, 'Notification', {
          value: StubNotification,
          configurable: true,
          writable: true,
        });
      })();
    `);

    const page = await context1280.newPage();
    page.on('pageerror', (err: Error) => pageErrors.push(err.message));

    await page.goto(baseUrl, { waitUntil: 'domcontentloaded' });
    await page.waitForSelector('#tab-nav-settings', { state: 'visible', timeout: 10000 });
    await page.click('#tab-nav-settings');
    await page.waitForSelector('#settings-view', { state: 'visible', timeout: 10000 });

    // 1a. 1280px overflow check
    const overflow1280 = await page.evaluate(() => ({
      scrollWidth: document.documentElement.scrollWidth,
      innerWidth: window.innerWidth,
    }));
    assert(
      overflow1280.scrollWidth <= overflow1280.innerWidth,
      `1280px Settings has zero horizontal overflow (${overflow1280.scrollWidth} <= ${overflow1280.innerWidth})`
    );

    // 1b. Switch Time Format -> 24-Hour and Week Start -> Monday, then reload and verify persistence
    await page.click('#pref-time-format-24h');
    await page.click('#pref-week-start-mon');

    const beforeReloadState = await page.evaluate(() => ({
      t24: document.getElementById('pref-time-format-24h')?.getAttribute('aria-pressed'),
      wMon: document.getElementById('pref-week-start-mon')?.getAttribute('aria-pressed'),
    }));
    assert(
      beforeReloadState.t24 === 'true' && beforeReloadState.wMon === 'true',
      'Time format 24-Hour and Week start Monday become active before reload'
    );

    await page.reload({ waitUntil: 'domcontentloaded' });
    await page.waitForSelector('#tab-nav-settings', { state: 'visible', timeout: 10000 });
    await page.click('#tab-nav-settings');
    await page.waitForSelector('#settings-view', { state: 'visible', timeout: 10000 });

    const afterReloadState = await page.evaluate(() => ({
      t12: document.getElementById('pref-time-format-12h')?.getAttribute('aria-pressed'),
      t24: document.getElementById('pref-time-format-24h')?.getAttribute('aria-pressed'),
      wSun: document.getElementById('pref-week-start-sun')?.getAttribute('aria-pressed'),
      wMon: document.getElementById('pref-week-start-mon')?.getAttribute('aria-pressed'),
    }));
    assert(
      afterReloadState.t24 === 'true' &&
        afterReloadState.t12 === 'false' &&
        afterReloadState.wMon === 'true' &&
        afterReloadState.wSun === 'false',
      'Time format (24-Hour) and Week start (Monday) preferences persist after page reload'
    );

    // 1c. Reminders toggle with stubbed Notification
    const permBefore = await page.textContent('#pref-notifications-permission');
    assert(
      permBefore?.trim() === 'Not asked yet',
      `Initial stubbed Notification permission shows "Not asked yet" (got "${permBefore?.trim()}")`
    );

    await page.click('#pref-task-reminders-toggle');
    await page.waitForFunction(
      () => document.getElementById('pref-task-reminders-toggle')?.getAttribute('aria-checked') === 'true'
    );
    const permAfterGrant = await page.textContent('#pref-notifications-permission');
    assert(
      permAfterGrant?.trim() === 'Allowed',
      `Enabling task reminders with stubbed Notification sets aria-checked="true" and updates label to "Allowed" (got "${permAfterGrant?.trim()}")`
    );

    await page.click('#pref-task-reminders-toggle');
    const toggleAfterDisable = await page.getAttribute('#pref-task-reminders-toggle', 'aria-checked');
    assert(
      toggleAfterDisable === 'false',
      'Clicking task reminders toggle again disables reminders cleanly (aria-checked="false")'
    );

    // 1d. Import with an invalid JSON file shows friendly error in role="status"
    const fileInputSelector = '#settings-view input[type="file"][accept=".json"]';
    await page.setInputFiles(fileInputSelector, {
      name: 'corrupt.json',
      mimeType: 'application/json',
      buffer: Buffer.from('{bad json'),
    });
    await page.waitForSelector('#settings-view [role="status"]', { state: 'visible', timeout: 5000 });
    const invalidFileStatus = await page.textContent('#settings-view [role="status"]');
    const dialogAfterInvalid = await page.locator('[role="alertdialog"]').count();
    assert(
      Boolean(invalidFileStatus?.includes("That file isn't valid JSON")) && dialogAfterInvalid === 0,
      `Importing invalid JSON file displays friendly error "${invalidFileStatus?.trim()}" and opens no dialog`
    );

    // 1e. Import valid backup -> restore dialog -> Cancel changes nothing
    const validBackupPayload = {
      tasks: [
        {
          id: 'backup-task-1',
          title: 'Imported Task Should Not Apply',
          category: 'work',
          priority: 'high',
          dueDate: todayStr,
          completed: false,
          subtasks: [],
          createdAt: now,
        },
        {
          id: 'backup-task-2',
          title: 'Second Backup Task',
          category: 'study',
          priority: 'low',
          dueDate: todayStr,
          completed: false,
          subtasks: [],
          createdAt: now,
        },
      ],
      habits: [],
      notes: [],
      transactions: [],
      exams: [],
      dailyMetrics: [],
    };

    const storageBeforeCancel = await page.evaluate(() => localStorage.getItem('lifetrack_app_data_v1'));
    await page.setInputFiles(fileInputSelector, {
      name: 'valid_backup.json',
      mimeType: 'application/json',
      buffer: Buffer.from(JSON.stringify(validBackupPayload)),
    });
    await page.waitForSelector('[role="alertdialog"]', { state: 'visible', timeout: 5000 });

    const dialogText = await page.textContent('[role="alertdialog"]');
    assert(
      Boolean(
        dialogText?.includes('Replace your current data with this backup?') &&
          dialogText?.includes('2 tasks') &&
          dialogText?.includes('You currently have 1 task')
      ),
      'Valid backup opens restore alertdialog showing incoming and current item counts'
    );

    await page.click('[role="alertdialog"] button:has-text("Cancel")');
    await page.waitForSelector('[role="alertdialog"]', { state: 'detached', timeout: 5000 });

    const storageAfterCancel = await page.evaluate(() => localStorage.getItem('lifetrack_app_data_v1'));
    assert(
      storageAfterCancel === storageBeforeCancel &&
        Boolean(storageAfterCancel?.includes('Keep Existing Task')) &&
        !storageAfterCancel?.includes('Imported Task Should Not Apply'),
      'Clicking Cancel on restore dialog closes it and leaves existing app data untouched'
    );

    await context1280.close();

    // --- Part 2: Mobile 360px overflow check ---
    const context360 = await browser.newContext({ viewport: { width: 360, height: 800 } });
    const page360 = await context360.newPage();
    page360.on('pageerror', (err: Error) => pageErrors.push(err.message));

    await page360.goto(baseUrl, { waitUntil: 'domcontentloaded' });
    await page360.waitForSelector('#mobile-nav-more', { state: 'visible', timeout: 10000 });
    await page360.click('#mobile-nav-more');
    await page360.waitForSelector('#mobile-more-disclosure', { state: 'visible', timeout: 10000 });
    await page360.click('#mobile-more-disclosure button:has-text("Settings & Cloud Sync")');
    await page360.waitForSelector('#settings-view', { state: 'visible', timeout: 10000 });

    const overflow360 = await page360.evaluate(() => ({
      scrollWidth: document.documentElement.scrollWidth,
      innerWidth: window.innerWidth,
    }));
    assert(
      overflow360.scrollWidth <= overflow360.innerWidth,
      `360px Settings has zero horizontal overflow (${overflow360.scrollWidth} <= ${overflow360.innerWidth})`
    );

    await context360.close();

    assert(pageErrors.length === 0, `Zero uncaught page errors across all viewports (got ${pageErrors.length})`);
    console.log('--- All Headless Chromium Settings View End-to-End Tests Passed! ---');
  } finally {
    await browser.close();
    await new Promise<void>((resolve) => server.close(() => resolve()));
    process.env.NODE_ENV = prevNodeEnv;
  }
}

await runSettingsViewBrowserTests();
