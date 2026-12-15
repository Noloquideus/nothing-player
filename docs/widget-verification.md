# Home screen widget verification

Figma reference: https://www.figma.com/design/TyixV8ETJYw70K5UvTR7I8?node-id=1-3

- Add control, Audio DNA and vinyl widgets on a real Nothing launcher. Resize the first two from 2×2 to 4×2 and back.
- Verify album art covers the entire control widget, including corners. Check long titles and missing art.
- Check play/pause, previous/next with activity visible, backgrounded and after process recreation. Confirm empty library does not crash.
- Analyze a local track and verify BPM/key/LUFS/energy and real waveform. Check unanalyzed and remote tracks display unknown metrics.
- Check vinyl center artwork, paused overlay and tap-to-toggle. The angle is sampled during widget updates; continuous rotation and circular drag are not supported by RemoteViews.
- Inspect adb logcat for RemoteViews inflation, WidgetAction and MediaSession failures. Test with multiple widget instances and launcher grid sizes.

This change uses only RemoteViews-compatible layouts and small rendered bitmap layers. Actual launcher dimensions may differ from the Figma reference. No device verification is claimed until these checks pass.
