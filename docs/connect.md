# Connect (local network)

Connect is a user-started, peer-to-peer room for Android and Windows. It does not need an account, internet access, VPN, relay, or access to browser data. Share only local audio and associated assets you have the right to share.

## Usage

1. Open **Discover → Connect** on Android or **Connect** in the Windows sidebar.
2. Connect all devices to one Wi-Fi network. Alternatively, Android can create a local-only hotspot (grant Nearby Wi-Fi permission, connect guests to its SSID, then select the hotspot IP). On Windows, **Open Windows mobile hotspot** opens the OS settings; availability/offline behavior depends on adapter and Windows configuration.
3. On the host, select its private IPv4 address and **Create room**. Enable **Allow library file transfers** only if you intend to share your available local library with paired devices.
4. On another device, use the invitation: copy/paste the code, scan the displayed QR with the Android camera, or read a QR image. Discovery shows nearby room addresses but never reveals a secret or authorizes joining. If UDP broadcast is blocked, the invitation still works on a reachable local network.
5. Turn on **Listen with host**; the usual host player controls play, pause, seek and track transitions. Guest volume and signed delay correction are independent. If you play your local library on a guest, Connect listening is disabled.
6. To copy files, select tracks in the shared catalog, or **Select all**, then **Receive** and confirm. Existing tracks are skipped by content hash, never overwritten/deleted/restored. Audio, title, artist, available cover/lyrics/LRC and valid Audio DNA are included; Windows also keeps album metadata. Playlists, account credentials, preferences and listening history are not transferred.
7. End the host room to revoke the invitation; disconnect a participant to block its current peer ID. A person who still holds the invitation could join with a new peer ID, so end and recreate the room to rotate the secret.

## Architecture / limits

- Shared Kotlin JVM code in `core/network/.../connect`; TLS 1.2/1.3, a newly generated certificate per room with exact SHA-256 pin in the invite and a separate random 256-bit bearer invitation validated inside TLS. No plaintext audio or bearer on the wire, no forwarded ports, no external IP destinations, no hardcoded secret. Private IPv4 only. Invitation remains in memory and expires on room close (certificate validity 24h).
- UDP discovery uses a tiny request/response containing only a port. A discovered address is untrusted until certificate pin and bearer are verified. No auto-join. Bind the TLS host only to the selected interface. Windows may show a firewall prompt; allow only private networks. Do not disable the firewall. Client isolation on guest Wi-Fi can prevent connections.
- Persistent encrypted control channel polls media timeline every 100 ms while listening; it estimates one-way delay from round trip and uses monotonic elapsed time (not wall clock). On Android, the host samples Media3 position at approximately 65 ms. Guests seek when drift is large and gently correct drift at small offsets; output-specific hardware latency needs manual calibration.
- The guest buffers a complete verified compressed local file before decoding in temporary storage, then joins at the current host position. Predictable next tracks are prefetched. Unexpected selections and slow Wi-Fi may require a brief buffer. This is **best-effort multi-room sync**, not guaranteed sample-accurate playback, and does not forward the host's DSP, crossfade overlap, or online/DRM/radio playback. Android uses a separate Media3 output; Windows uses a separate WASAPI output. No automatic permanent import during listening. A foreground connected-device notification allows Android sessions to remain visible in the background; ending the activity or session releases resources.
- File downloads are bounded to 512 MiB/track, 64 KiB chunks, SHA-256 verification before import, catalog pages of 256 (up to 10,000 entries). At most 12 active peer identities and six concurrent file transfers; slow/failed transfers fail closed. No archive extraction, no peer-provided destination paths. Duplicate checks repeat before committing.
- The test matrix covers invalid invitation/pin, unauthorized file id, checksum, monotonic timeline and delay compensation, two guests, pause/track switch, explicit import, revocation and cleanup. The desktop smoke tests isolated actual audio/lyrics/DNA import and duplicate detection, and silent WASAPI playback/seek if an output device is available. The Android instrumentation test verifies TLS on the actual Android runtime when run.
- Physical Android↔Windows synchronization, different Wi-Fi access points and Bluetooth acoustic latency still require two-device testing. No claim of verified sample accuracy.

## Verification

`gradlew.bat -PcoreOnly=true :core:network:test`

`gradlew.bat -PdesktopOnly=true :desktop:test :desktop:desktopSmoke`

`gradlew.bat :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest`

On a dedicated test Android device: run the Connect instrumented test. For a real-room test, use an original/self-owned or silent audio file, two devices on the same local network, and compare play/pause, seek, track change, late joins, duplicate import, invite revocation, and network loss. Check the signed delay adjustment with both outputs in the same room.
