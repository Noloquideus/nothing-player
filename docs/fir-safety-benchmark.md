# Long FIR and Smart Gain verification

Measured on a Nothing Phone (4a) Pro (A069P, Android 17), debug build, 23 December 2026. All inputs were generated locally for the tests. No user media was modified.

## FIR comparison

`FirPerformanceComparisonTest` compares the original overlap-save implementation from e65afee with the partitioned implementation, using identical 32,768 coefficients, stereo PCM, 256-frame callbacks and 140 warm-up callbacks, then 96 timed callbacks. At 48 kHz one callback corresponds to 5.333 ms of audio.

| Implementation | mean (ms) | median (ms) | p95 (ms) | maximum (ms) |
| --- | ---: | ---: | ---: | ---: |
| Legacy | 8.469 | 8.448 | 8.539 | 9.268 |
| Partitioned | 0.470 | 0.316 | 1.321 | 1.355 |

Mean improvement ≈18.0×. Maximum absolute PCM difference in this fixture: 0.0 (Float resolution). The new maximum FFT is 4,096 points instead of 65,536 for this callback size; the direct head avoids added block latency.

`ImportedFirRealtimeIntegrationTest` additionally resamples a distinct stereo 16,384-tap IR from 24 to 48 kHz (32,768 runtime taps), runs the real engine including its complete finite tail, and compares selected frames with direct convolution. It measured median 0.349 ms, p95 1.338 ms, maximum 1.417 ms over 256 callbacks. One-time prepare including IR resampling measured 562.815 ms and is not included in callback times. Timings are device/load-dependent observations, not guaranteed realtime deadlines under all workloads.

## Smart Gain

`SmartGainTransitionAndroidTest` passed the real app DSP synthetic PCM test: a stronger EQ/preamp request between gain and DSP must wait for protection; then the new setting can install. Peak amplitude observed in this test was 0.38082 (< full scale). This is a regression test of one scenario, not a guarantee of no clipping across all material, transients, operating-system AudioFX, hardware or crossfade mixes. The UI distinguishes the calculated reserve from live app PCM peak/headroom/clipping.

310 JVM tests and four targeted Android tests passed; the device tests included DSP Battle's existing real-engine A/B regression.
