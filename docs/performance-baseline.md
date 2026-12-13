# Performance baseline

This project keeps performance diagnostics local to the device. No frame or
playback data is uploaded.

## Reproducible run

Use a release build on the target phone, keep the same refresh rate and repeat
the run at a stable temperature:

```powershell
.\scripts\measure-performance.ps1
```

The script records five cold starts with `am start -W` and a frame summary from
`dumpsys gfxinfo`. For a deeper trace, record the same scenario in Android
Studio Profiler or Perfetto. The scenario is: launch Library, open search,
type a query, scroll the library, open Now Playing and seek once.

`PerformanceMonitor` uses AndroidX JankStats in-memory. It is enabled only
while the activity is visible and is reset with the process; it is not persisted
and does not require telemetry consent.

The library UI uses Room Paging (50-row pages, 10-row prefetch), stable URI
keys, a 250 ms cancellable search debounce, and a bounded artwork bitmap cache.
The baseline profile is kept intentionally small in `app/src/main/baseline-prof.txt`.

The project intentionally does not include a 10,000-track stress scenario or
automated benchmark tests. Compare the output before and after changes on the
same device/build conditions.
