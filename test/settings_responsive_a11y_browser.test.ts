import fs from 'fs';
import path from 'path';
import type { AddressInfo } from 'net';
import { createGoogleUserProfile } from '../src/lib/firebase.ts';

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
  throw new Error('Could not locate playwright-core for settings responsive & a11y browser test.');
}

function assert(condition: boolean, message: string) {
  if (!condition) {
    console.error(`✗ FAIL: ${message}`);
    throw new Error(`Assertion failed: ${message}`);
  }
  console.log(`  ✓ ${message}`);
}

async function runSettingsResponsiveA11yTests() {
  console.log('--- Starting Headless Chromium Settings 360px Responsive & A11y Tests ---');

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

    // Scenario A: 360px signed-out (covers Preview domain setup guide button + segmented controls + all buttons)
    const context = await browser.newContext({ viewport: { width: 360, height: 800 } });
    const page = await context.newPage();
    const pageErrors: string[] = [];
    page.on('pageerror', (err: Error) => pageErrors.push(err.message));

    await page.goto(baseUrl, { waitUntil: 'domcontentloaded' });
    await page.waitForSelector('#mobile-nav-more', { state: 'visible', timeout: 10000 });
    await page.click('#mobile-nav-more');
    await page.waitForSelector('#mobile-more-disclosure', { state: 'visible', timeout: 10000 });
    await page.click('#mobile-more-disclosure button:has-text("Settings & Cloud Sync")');
    await page.waitForSelector('#settings-view', { state: 'visible', timeout: 10000 });

    const initialReport = await page.evaluate(() => {
      const view = document.getElementById('settings-view')!;
      const docEl = document.documentElement;

      const timeGroup = view.querySelector('[role="group"][aria-label="Time format"]');
      const weekGroup = view.querySelector('[role="group"][aria-label="Week start"]');
      const btn12 = document.getElementById('pref-time-format-12h');
      const btn24 = document.getElementById('pref-time-format-24h');
      const btnSun = document.getElementById('pref-week-start-sun');
      const btnMon = document.getElementById('pref-week-start-mon');

      const previewBtn = Array.from(view.querySelectorAll('button')).find((b) =>
        (b.textContent || '').includes('Preview domain setup guide')
      );

      const r12 = document.createRange();
      if (btn12) r12.selectNodeContents(btn12);
      const r24 = document.createRange();
      if (btn24) r24.selectNodeContents(btn24);

      const pillSpan = Array.from(view.querySelectorAll('span')).find(
        (s) => s.children.length === 0 && (s.textContent || '').trim() === 'Local Storage Only'
      );
      const rPill = document.createRange();
      if (pillSpan) rPill.selectNodeContents(pillSpan);

      const smallTargets: Array<{ label: string; height: number }> = [];
      view.querySelectorAll('button, a').forEach((el) => {
        const rect = el.getBoundingClientRect();
        if (rect.width === 0 && rect.height === 0) return;
        if (rect.height < 40) {
          smallTargets.push({
            label: (el.textContent || el.getAttribute('aria-label') || el.id || 'unknown').trim(),
            height: Math.round(rect.height * 100) / 100,
          });
        }
      });

      return {
        scrollWidth: docEl.scrollWidth,
        clientWidth: docEl.clientWidth,
        hasTimeGroupWithButtons: Boolean(
          timeGroup && btn12 && btn24 && timeGroup.contains(btn12) && timeGroup.contains(btn24)
        ),
        hasWeekGroupWithButtons: Boolean(
          weekGroup && btnSun && btnMon && weekGroup.contains(btnSun) && weekGroup.contains(btnMon)
        ),
        ariaPressed12Before: btn12?.getAttribute('aria-pressed'),
        ariaPressed24Before: btn24?.getAttribute('aria-pressed'),
        previewTag: previewBtn?.tagName || null,
        previewHeight: previewBtn ? previewBtn.getBoundingClientRect().height : 0,
        lines12: btn12 ? r12.getClientRects().length : -1,
        lines24: btn24 ? r24.getClientRects().length : -1,
        linesPill: pillSpan ? rPill.getClientRects().length : -1,
        smallTargets,
      };
    });

    assert(
      initialReport.scrollWidth <= initialReport.clientWidth,
      `360px Settings has no horizontal overflow (${initialReport.scrollWidth} <= ${initialReport.clientWidth})`
    );
    assert(
      initialReport.hasTimeGroupWithButtons && initialReport.hasWeekGroupWithButtons,
      'Time format and Week start segmented controls are wrapped in role="group" with aria-label'
    );
    assert(
      initialReport.ariaPressed12Before === 'true' && initialReport.ariaPressed24Before === 'false',
      `Initial aria-pressed on 12-Hour="true", 24-Hour="false" (got ${initialReport.ariaPressed12Before}/${initialReport.ariaPressed24Before})`
    );
    assert(
      initialReport.previewTag === 'BUTTON' && initialReport.previewHeight >= 40,
      `Preview domain setup guide is a <button> with height >= 40px (got ${initialReport.previewTag}, ${initialReport.previewHeight}px)`
    );
    assert(
      initialReport.lines12 === 1 && initialReport.lines24 === 1 && initialReport.linesPill === 1,
      `12-Hour, 24-Hour, and Local Storage Only do not wrap (rects: 12h=${initialReport.lines12}, 24h=${initialReport.lines24}, pill=${initialReport.linesPill})`
    );
    assert(
      initialReport.smallTargets.length === 0,
      `All Settings buttons and links at 360px have height >= 40px (violations: ${JSON.stringify(initialReport.smallTargets)})`
    );

    // Click 24-Hour and verify aria-pressed flips cleanly
    await page.click('#pref-time-format-24h');
    const after24 = await page.evaluate(() => ({
      ariaPressed12After: document.getElementById('pref-time-format-12h')?.getAttribute('aria-pressed'),
      ariaPressed24After: document.getElementById('pref-time-format-24h')?.getAttribute('aria-pressed'),
      scrollWidth: document.documentElement.scrollWidth,
      clientWidth: document.documentElement.clientWidth,
    }));

    assert(
      after24.ariaPressed12After === 'false' && after24.ariaPressed24After === 'true',
      `After clicking 24-Hour, aria-pressed is 12-Hour="false", 24-Hour="true" (got ${after24.ariaPressed12After}/${after24.ariaPressed24After})`
    );
    assert(
      after24.scrollWidth <= after24.clientWidth,
      `360px Settings still has no horizontal overflow after clicking 24-Hour (${after24.scrollWidth} <= ${after24.clientWidth})`
    );

    // Expand Advanced & Diagnostics and check button heights + overflow
    await page.evaluate(() => {
      const diagBtn = Array.from(document.querySelectorAll('#settings-view button')).find((b) =>
        (b.textContent || '').includes('Advanced & Diagnostics')
      ) as HTMLButtonElement | undefined;
      diagBtn?.click();
    });
    const afterDiag = await page.evaluate(() => ({
      scrollWidth: document.documentElement.scrollWidth,
      clientWidth: document.documentElement.clientWidth,
    }));
    assert(
      afterDiag.scrollWidth <= afterDiag.clientWidth,
      `360px Settings with Diagnostics open has no horizontal overflow (${afterDiag.scrollWidth} <= ${afterDiag.clientWidth})`
    );
    assert(pageErrors.length === 0, `Zero uncaught page errors (got ${pageErrors.length})`);
    await context.close();

    // Scenario B: 360px with seeded lifetrack_local_user (account card + Local Storage Only pill)
    const localContext = await browser.newContext({ viewport: { width: 360, height: 800 } });
    const localProfile = createGoogleUserProfile('local@device.invalid', 'Local User');
    await localContext.addInitScript(
      ({ profile }) => {
        localStorage.setItem('lifetrack_local_user', JSON.stringify(profile));
      },
      { profile: localProfile }
    );
    const localPage = await localContext.newPage();
    const localErrors: string[] = [];
    localPage.on('pageerror', (err: Error) => localErrors.push(err.message));

    await localPage.goto(baseUrl, { waitUntil: 'domcontentloaded' });
    await localPage.waitForSelector('#mobile-nav-more', { state: 'visible', timeout: 10000 });
    await localPage.click('#mobile-nav-more');
    await localPage.waitForSelector('#mobile-more-disclosure', { state: 'visible', timeout: 10000 });
    await localPage.click('#mobile-more-disclosure button:has-text("Settings & Cloud Sync")');
    await localPage.waitForSelector('#settings-view', { state: 'visible', timeout: 10000 });

    const localReport = await localPage.evaluate(() => {
      const view = document.getElementById('settings-view')!;
      const smallTargets: Array<{ label: string; height: number }> = [];
      view.querySelectorAll('button, a').forEach((el) => {
        const rect = el.getBoundingClientRect();
        if (rect.width === 0 && rect.height === 0) return;
        if (rect.height < 40) {
          smallTargets.push({
            label: (el.textContent || el.getAttribute('aria-label') || el.id || 'unknown').trim(),
            height: Math.round(rect.height * 100) / 100,
          });
        }
      });
      return {
        scrollWidth: document.documentElement.scrollWidth,
        clientWidth: document.documentElement.clientWidth,
        smallTargets,
      };
    });

    assert(
      localReport.scrollWidth <= localReport.clientWidth,
      `360px local-user Settings has no horizontal overflow (${localReport.scrollWidth} <= ${localReport.clientWidth})`
    );
    assert(
      localReport.smallTargets.length === 0,
      `360px local-user Settings buttons all >= 40px (violations: ${JSON.stringify(localReport.smallTargets)})`
    );
    assert(localErrors.length === 0, `Zero uncaught page errors for local-user 360px (got ${localErrors.length})`);
    await localContext.close();

    console.log('--- All Headless Chromium Settings 360px Responsive & A11y Tests Passed! ---');
  } finally {
    await browser.close();
    await new Promise<void>((resolve) => server.close(() => resolve()));
    process.env.NODE_ENV = prevNodeEnv;
  }
}

await runSettingsResponsiveA11yTests();
