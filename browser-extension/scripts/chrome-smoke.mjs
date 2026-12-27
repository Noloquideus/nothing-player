import { chromium } from "playwright";
import { mkdtemp } from "node:fs/promises";
import { tmpdir } from "node:os";
import { resolve, join } from "node:path";
const root = resolve(import.meta.dirname, "..");
const path = resolve(root, "dist", "chrome");
const profile = await mkdtemp(join(tmpdir(), "nothing-chrome-qa-"));
const executablePath = process.env.CHROMIUM_TEST_EXECUTABLE;
if (!executablePath) throw Error("Provide isolated Chromium test executable");
const context = await chromium.launchPersistentContext(profile, {
  headless: true,
  executablePath,
  args: [`--disable-extensions-except=${path}`, `--load-extension=${path}`],
  viewport: { width: 390, height: 594 },
});
try {
  const page = await context.newPage();
  await page.goto(
    "chrome-extension://khahelejgnlfaphaohghjiobpfjgkamk/popup.html",
  );
  await page.getByText("NOTHING PLAYER", { exact: true }).waitFor();
  await page.getByText("OFFLINE", { exact: true }).waitFor();
  console.log(
    "Production Chrome extension loads in an isolated Chromium profile.",
  );
} finally {
  await context.close();
}
