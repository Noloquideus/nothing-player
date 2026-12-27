import { chromium, firefox } from "playwright";
import { mkdir, access, readdir } from "node:fs/promises";
import { resolve, join } from "node:path";
import { pathToFileURL } from "node:url";
import assert from "node:assert/strict";
const root = resolve(import.meta.dirname, "..");
const target = resolve(root, "..", "docs", "screenshots");
await mkdir(target, { recursive: true });
const url = pathToFileURL(resolve(root, "dist", "preview", "popup.html")).href;
const chromePath =
  process.env.CHROME_TEST_EXECUTABLE ||
  (process.platform === "win32"
    ? "C:\\Program Files\\Google\\Chrome\\Application\\chrome.exe"
    : undefined);
const browser = await chromium.launch({
  headless: true,
  ...(chromePath ? { executablePath: chromePath } : {}),
});
try {
  const page = await browser.newPage({
    viewport: { width: 390, height: 594 },
    deviceScaleFactor: 2,
    reducedMotion: "reduce",
  });
  for (const tab of ["player", "library", "queue", "sound"]) {
    await page.goto(url + `?tab=${tab}`);
    await page.getByText("LINKED", { exact: true }).waitFor();
    if (tab === "library")
      await page.getByText("Neon Observatory", { exact: true }).waitFor();
    await page.screenshot({
      path: join(target, `browser-${tab}.png`),
      fullPage: true,
      animations: "disabled",
    });
  }
  await page.goto(url);
  await page.getByRole("button", { name: "Pause", exact: true }).click();
  await page.getByRole("button", { name: "Play", exact: true }).waitFor();
  await page.getByRole("button", { name: "Next", exact: true }).click();
  await page.getByRole("heading", { name: "Static Bloom" }).waitFor();
  await page.getByRole("button", { name: "Library", exact: true }).click();
  await page.getByRole("textbox", { name: "Search library" }).fill("redshift");
  await page.getByText("Redshift", { exact: true }).waitFor();
  assert.equal(await page.locator(".track-row").count(), 1);
  await page.getByRole("button", { name: "Sound", exact: true }).click();
  await page.getByRole("button", { name: "Night Drive" }).click();
  await page.getByText("Loaded Night Drive", { exact: false }).waitFor();
  await page.goto(url + "?offline");
  await page.getByRole("button", { name: /reconnect/i }).waitFor();
  await page.screenshot({
    path: join(target, "browser-offline.png"),
    fullPage: true,
    animations: "disabled",
  });
  console.log(
    "Chrome fixture: all five states rendered; play, next, search, DSP and offline controls verified.",
  );
} finally {
  await browser.close();
}
if (process.env.FIREFOX_TEST_EXECUTABLE) {
  const ff = await firefox.launch({
    headless: true,
    executablePath: process.env.FIREFOX_TEST_EXECUTABLE,
  });
  try {
    const p = await ff.newPage({
      viewport: { width: 390, height: 594 },
      deviceScaleFactor: 2,
      reducedMotion: "reduce",
    });
    await p.goto(url);
    await p.getByText("LINKED", { exact: true }).waitFor();
    await p.screenshot({
      path: join(target, "browser-firefox-player.png"),
      fullPage: true,
      animations: "disabled",
    });
    console.log("Firefox fixture rendered.");
  } finally {
    await ff.close();
  }
}
