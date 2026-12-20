# Upstream Rust audio bridge

This Android `cdylib` directly uses the original Rust crates. Cargo resolves
the following pinned source revisions through `Cargo.lock`:

- SotF DAW (`pierreaubert/sotf-daw`, `7062cd92c5726df3fba79e51da5ed9517d2a77af`):
  `sotf-host`, `sotf-plugin-eq`, `sotf-plugin-gain`, `sotf-plugin-limiter`,
  `sotf-plugin-stereo-imager`, `sotf-plugin-analog-compressor` and
  `sotf-plugin-loudness-compensation`, plus `sotf-plugin-dynamic-eq` for
  Dynamic Bass.
- AutoEQ (`pierreaubert/autoeq`, `c4c74989e7c6b5bf7e9fa9596d1eb6f8c2edfa63`):
  `autoeq-optim`, used to fit ten PEQ filters to imported measured responses.

The Gradle `buildSotfRust` task cross-compiles the library for Android arm64
and packages it into the APK. Playback uses the SotF plugins when SotF is
selected; imported measurement profiles use AutoEQ on a background dispatcher.
The older C++ SotF imitation remains only as a fallback if the Rust library
cannot load. The selected SotF engine's normal processing path uses the
upstream Rust plugins for every current effect control.

Both upstream projects declare `GPL-3.0-or-later`. Their source and license
terms are available at their respective repositories. Distribution of APKs
containing this bridge must follow those terms, including source availability.
