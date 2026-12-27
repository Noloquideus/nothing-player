import { build } from "esbuild";
import { mkdir, writeFile, readFile, copyFile } from "node:fs/promises";
import { resolve } from "node:path";
const root = resolve(import.meta.dirname, "..");
const version =
  process.env.EXTENSION_VERSION ??
  JSON.parse(await readFile(resolve(root, "package.json"), "utf8")).version;
if (
  !/^(0|[1-9]\d*)\.(0|[1-9]\d*)\.(0|[1-9]\d*)$/.test(version) ||
  version.split(".").some((n) => Number(n) > 65535)
)
  throw Error("Invalid extension version");
const CHROME_KEY =
  "MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEAvaCFrexID3HF4U+/Mj2nDBZJoTJGoXYbXq5sY9zc6SHvYaGitxlZQL/coJuRxB6JGc9mduKf+jxCgxQLK4zA0hbJCE1xAeTeTcaEfM6ZZobS33VgdvM+9JPKJ/qCziLQDdmAfBi/Fyf2nHQ+KK7lZ4Phd0Z8YUeyT79lAo5B5GAskZU+luChIEKuD52lxYGARzS9nvnl5pSSyg0R53CKpvWJ5OgCq7jvHhFsMW7wW0d0XAx1OJRNkTIj+DWkUB6DJi0fqmiWAZw7DabGURP1JVe8PRn7nuzD9Ce+d3o5a2On0sLI5Z9CJ435HqOwJv/AYn2ru7MtWhLNcNaLPMma7QIDAQAB";
const preview = process.argv.includes("--preview");
for (const target of preview ? ["preview"] : ["chrome", "firefox"]) {
  const dir = resolve(root, "dist", target);
  await mkdir(dir, { recursive: true });
  await build({
    entryPoints: [resolve(root, "src", preview ? "preview.tsx" : "index.tsx")],
    bundle: true,
    format: "iife",
    platform: "browser",
    target: ["chrome120", "firefox121"],
    minify: !preview,
    outfile: resolve(dir, "popup.js"),
    legalComments: "eof",
  });
  await writeFile(
    resolve(dir, "popup.html"),
    '<!DOCTYPE html><html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1"><title>Nothing Player</title><link rel="stylesheet" href="popup.css"></head><body><div id="root"></div><script src="popup.js"></script></body></html>',
  );
  if (!preview) {
    const manifest = {
      manifest_version: 3,
      name: "Nothing Player — Desktop Companion",
      short_name: "Nothing Player",
      version,
      description:
        "Control your local Nothing Player for Windows: play, queue, search, lyrics and sound presets.",
      permissions: ["nativeMessaging"],
      action: {
        default_popup: "popup.html",
        default_title: "Nothing Player",
        default_icon: {
          16: "icon16.png",
          32: "icon32.png",
          48: "icon48.png",
          128: "icon128.png",
        },
      },
      icons: {
        16: "icon16.png",
        32: "icon32.png",
        48: "icon48.png",
        128: "icon128.png",
      },
      content_security_policy: {
        extension_pages:
          "script-src 'self'; object-src 'none'; connect-src 'none'",
      },
      ...(target === "chrome"
        ? { key: CHROME_KEY }
        : {
            browser_specific_settings: {
              gecko: {
                id: "nothing-player@noloquideus.dev",
                strict_min_version: "121.0",
                data_collection_permissions: { required: ["none"] },
              },
            },
          }),
    };
    await writeFile(
      resolve(dir, "manifest.json"),
      JSON.stringify(manifest, null, 2) + "\n",
    );
    for (const size of [16, 32, 48, 128])
      await copyFile(
        resolve(root, "assets", `icon${size}.png`),
        resolve(dir, `icon${size}.png`),
      );
  }
  console.log(`Built ${target} ${version}`);
}
