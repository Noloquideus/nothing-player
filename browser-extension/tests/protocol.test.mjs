import assert from "node:assert/strict";
import { test } from "node:test";
import { build } from "esbuild";
import { createHash } from "node:crypto";
import { readFile, mkdtemp } from "node:fs/promises";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { pathToFileURL } from "node:url";
const dir = await mkdtemp(join(tmpdir(), "nothing-protocol-"));
const output = join(dir, "protocol.mjs");
await build({
  entryPoints: ["src/protocol.ts"],
  bundle: true,
  format: "esm",
  platform: "node",
  outfile: output,
});
const p = await import(pathToFileURL(output));
test("native protocol matches the desktop companion", () => {
  assert.equal(p.HOST, "dev.noloquideus.nothingplayer");
  assert.deepEqual(p.envelope({ action: "seek", positionMs: 4200 }), {
    version: 1,
    action: "seek",
    positionMs: 4200,
  });
  assert.deepEqual(p.unwrap({ ok: true, data: { playing: true } }), {
    playing: true,
  });
  assert.throws(
    () => p.unwrap({ ok: false, message: "desktop offline" }),
    /desktop offline/,
  );
  assert.throws(() => p.unwrap({ ok: true }), /Missing/);
  assert.throws(() => p.unwrap(null), /Invalid/);
});
test("cover and color are constrained to safe image data and hex", () => {
  assert.equal(p.safeCover("https://example.com/image.jpg"), null);
  assert.equal(p.safeCover("data:image/svg+xml;base64,YQ=="), null);
  assert.equal(
    p.safeCover("data:image/jpeg;base64,YQ=="),
    "data:image/jpeg;base64,YQ==",
  );
  assert.equal(p.safeAccent("red; background:url(x)"), "#ff2636");
  assert.equal(p.safeAccent("#AABBCC"), "#AABBCC");
  assert.equal(p.formatTime(65001), "1:05");
});
test("stable browser identifiers match native manifests", async () => {
  const script = await readFile("scripts/build.mjs", "utf8");
  const key = script.match(/const CHROME_KEY\s*=\s*["']([^"']+)["']/)[1];
  const id = createHash("sha256")
    .update(Buffer.from(key, "base64"))
    .digest("hex")
    .slice(0, 32)
    .replace(/./g, (x) => String.fromCharCode(97 + parseInt(x, 16)));
  assert.equal(id, p.CHROME_ID);
  assert.ok(script.includes(p.FIREFOX_ID));
  const desktop = await readFile(
    "../desktop/src/main/kotlin/dev/noloquideus/nothingplayer/desktop/BrowserBridge.kt",
    "utf8",
  );
  assert.ok(desktop.includes(p.CHROME_ID));
  assert.ok(desktop.includes(p.FIREFOX_ID));
  assert.ok(desktop.includes(p.HOST));
});
