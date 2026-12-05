# Zephyr pre-release device QA

CI green means the code compiles, unit tests pass, and the app launches on the emulator
matrix. It does **not** prove real-device audio quality, Bluetooth behavior, background
download reliability, or frame smoothness.

## Automated checks

- Unit tests and Android lint: `.github/workflows/build.yml`
- Install-and-launch smoke test: `.github/workflows/android-smoke.yml` on API 29, 35 and 36
- Signed release build and GitHub Release publication: `.github/workflows/release.yml`
  after a version tag is pushed. It requires the four signing secrets documented in
  `docs/releasing.md`.

## Real-device matrix

Run on at least one physical device for each Android generation available to the release
tester. Prioritize API 29 (Android 10), API 34 (Android 14), API 35 (Android 15), and
API 36 (Android 16). Record device model, OS build, app version, and result for every case.

### Install and compatibility

- Fresh install; grant and deny audio/notification permissions; verify the app explains
  denied permissions and remains usable where possible.
- Upgrade over the previous Zephyr build; confirm playlists, settings, and kept songs remain.
- Scan local music, browse albums/folders, and play local files.
- Exercise app background/foreground, screen lock, process recreation, and reboot.

### Playback and Bluetooth

- Start/pause/seek/skip; queue several tracks; test crossfade and Automix separately.
- Connect/disconnect Bluetooth before and during playback; test audio focus interruptions
  and reconnect after range loss.
- Check codec/sample-rate telemetry against Android's reported active device configuration;
  do not infer unsupported codec or bitrate values.
- Test wired output and a USB DAC where available; verify bit-perfect claims only when the
  output path confirms them.

### Downloads and offline resume

- Keep one track and a multi-track queue; verify progress, completion, and offline playback.
- Disable network during a download, restore it, and confirm the download completes.
- Kill the app process (not force-stop) during a download, relaunch, and check whether the
  persisted Media3 download resumes.
- Reboot with queued downloads and inspect whether the service restarts and work resumes.
- On Android 15/16, observe dataSync foreground-service timeout behavior. Confirm the UI
  accurately reports queued/paused work and that a later app/service start resumes it.
- Check low-storage and failed-download behavior; ensure a failed item can be retried.

### Performance and stability

- Measure cold/warm launch and scrolling on low-, mid-, and high-tier hardware.
- Scroll Listen, Library, playlists, and Now Playing while artwork loads.
- Check seek/progress animation, mini-player gestures, screen transitions, and long playback.
- Capture frame timing/jank traces before changing cache windows or animation behavior.
- Run a 30-minute playback session with screen off and repeated track changes; inspect logs
  for crashes, leaks, audio interruptions, and notification problems.

## Release gate

Do not call the app fully release-ready until:

1. CI unit tests, lint, and API 29/35/36 emulator smoke tests pass.
2. Physical-device QA has no unresolved crash, playback, Bluetooth, or data-loss blocker.
3. Download interruption/resume behavior is documented for Android 15/16.
4. Performance is measured on representative hardware; no unsupported "extra smooth" claim.
5. The signed APK verifies, its certificate matches the established Zephyr signing key,
   the version code increases, and an install-over-previous-version test succeeds.
