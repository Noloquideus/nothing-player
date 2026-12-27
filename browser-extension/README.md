# Nothing Player — Browser Companion

The shared React + TypeScript UI is a companion to the Windows application, not a standalone audio engine. Chrome and Firefox use the same UI and versioned request protocol. Only `nativeMessaging` permission is required; no host permissions, content scripts, cookies, microphone or browsing history are requested. The recognition shortcut opens the desktop Recognize screen, where the user explicitly starts listening.

## Install on Windows

1. Install or extract Nothing Player v0.10.52 or later. Open the actual desktop app and choose **Settings → Enable browser connection**. It registers two per-user native messaging manifests for the bundled `nothing_browser_host.exe`. If the app is moved or upgraded and the browser cannot connect, choose **Repair browser registration** in Settings.
2. Download and extract `nothing-player-<version>-chrome.zip` or `nothing-player-<version>-firefox.zip` from GitHub Releases. Verify the SHA-256 file if desired.
3. Chrome: visit `chrome://extensions` and enable developer mode; choose **Load unpacked**, selecting the directory containing `manifest.json`. The bundled public manifest key provides a stable extension ID for local installations.
4. Firefox: visit `about:debugging#/runtime/this-firefox`, click **Load Temporary Add-on** and select `manifest.json` in the extracted directory. Temporary add-ons are removed by Firefox on restart. The unsigned ZIP is for development; permanent distribution requires signing by Mozilla. Chrome Web Store publication is also not included in this release.
5. Pin/open the extension. Keep the desktop app running; enable notification-area mode if desired. Disable browser connection in Windows Settings to stop remote commands and remove the current endpoint. Registration files may remain but cannot communicate while the bridge is disabled or app is closed.

## Architecture

```text
Chrome/Firefox toolbar popup (nativeMessaging only)
  -> bundled Rust stdio host (browser length-prefixed native messages)
  -> authenticated 127.0.0.1 temporary port (bounded binary frames)
  -> running Compose Desktop / playback / local library
```

The app creates a random session secret in the current user's local application data and binds a random port on loopback only. No HTTP listener or public network endpoint is provided. Registration is restricted to the two extension IDs. Commands and responses are bounded; the app validates action names, positions, preset names and track IDs. The extension sees bounded track metadata, small cover previews, current/next lyric lines and queue IDs, never source paths or credentials. A lost connection does not replay playback commands. There is no cloud service, no site access and no telemetry. The app remains the sole source of truth for playback.

## Development and packaging

From `browser-extension/`:

```sh
npm ci
npm test
npm run build
```

The build outputs `dist/chrome` and `dist/firefox`. `EXTENSION_VERSION` overrides the numeric version, e.g. CI sets it from the release tag. From the repository root, run `python scripts/package-browser-extensions.py --version 0.10.52 --output browser-extension/build/ci` to generate both ZIPs and SHA-256 files. CI publishes both only after the release's Android and Windows builds succeed.

`npm run screenshots` renders the actual React UI with synthetic metadata in headless Chromium (on Windows it defaults to installed Chrome; set `CHROME_TEST_EXECUTABLE` as needed). Set `FIREFOX_TEST_EXECUTABLE` to a Playwright-compatible Firefox executable to also render its player view. Screenshots are saved to the root `docs/screenshots/` and contain no user data. `CHROMIUM_TEST_EXECUTABLE` with `node scripts/chrome-smoke.mjs` verifies the production extension in an isolated Chromium profile. The screenshot fixture is not included in either release package.
