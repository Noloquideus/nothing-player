# Nothing Motion System

Motion is a UI policy. It never writes interpolated values back to playback, the
DSP processor, or the Media3 session. Settings live under Settings > Appearance
> Motion and persist locally. Standard uses base timings; Fast and Smooth scale
them. Disabled and Android's disabled animation setting snap to target values.
The artwork, shared-transition and haptic toggles are independent. Studio uses a
15/30/60 FPS visual envelope for its interpolated graphs and meters.

## Device acceptance checklist

Use the debug APK on a disposable library where possible. Do not clear existing
app data or uninstall for a signature mismatch.

- Change between each of the five bottom tabs quickly; the indicator should
  follow the last tap and each tab should retain its scroll position.
- Open Settings > Appearance > Motion; try the styles, return, reopen, and check
  persistence after a cold start. Disable animations in Android as a separate
  case (restore the original system setting afterward).
- With a local track playing, expand the mini-player and return by a short drag
  (snap back), long drag and Back. Confirm the same position keeps advancing and
  playback is uninterrupted. Repeat with Shared transitions off.
- Insert, remove and sort test tracks, reorder a disposable queue, mark a test
  track as favorite and open the artist sheet. Scrolling alone should not cause
  every row to animate. Check artwork placeholders and albums with no art.
- Open Studio, Audio Lab, EQ, Mixer, Acoustic Lab and Audio DNA. Change a setting
  once and confirm that the graph approaches the new display value without
  repeatedly changing the effective DSP setting. Check 15, 30 and 60 FPS.
  The crossfade graph previews the selected gain curves and displays an active
  overlap marker sourced from the applied gain phase. The artist sheet artwork has an entrance transition, not a
  cross-screen shared element.
- Run the existing JankStats / gfxinfo procedure in [performance-baseline.md](performance-baseline.md)
  at 60/90/120 Hz with and without heavy DSP. Keep the same tracks, thermal
  conditions and build type. Record p95/p99 frame times and audio underruns; a
  debug smoke test is not a release benchmark. Add a dedicated Macrobenchmark
  fixture module before claiming reproducible release frame performance.

## Motion Lab

Open Settings > Appearance > Motion > Motion Lab. The catalogue exposes 41 named
motion types, including Navigate, Player, Library, Settings, Identify and Studio.
Filter by name or group; expand one effect. Change the enable switch, timing and
easing; the synthetic preview replays without touching the actual player. Reset
returns just that effect to the global preset. Explicit per-effect durations take
precedence over the global speed; global Disabled and Android reduced motion
remain authoritative. Settings persist locally. Streaming meters use a bounded
rise/fall envelope rather than restarting a full tween on every audio sample;
custom easing modifies its blend without overshoot. Standard platform material
components outside the named UI motion effects retain their native interactions.

Use the reset icon beside a customized animation or Reset animation in its editor
to restore that effect to the global preset. Reset all animations (on either
Motion page) prompts for confirmation, then restores all Motion preferences to
Standard, 30 FPS and original toggles; cancel makes no change. Android
accessibility/power settings, music library and playback settings are untouched.
