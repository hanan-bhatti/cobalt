# Cobalt performance benchmarks

The minified measurement APK uses `com.hanan_bhatti.cobalt.bench` and the debug signing key. Android gives it a separate app sandbox. Use a physical Android 13+ device for the full workflow. Turn off battery saver and confirm the phone has cooled before each run.

## Build and seed

```sh
export ANDROID_SERIAL=<physical-device-serial>
./gradlew :app:assembleBenchmark :macrobenchmark:assembleBenchmark
adb install -r app/build/outputs/apk/benchmark/app-benchmark.apk
adb shell am start -W -n com.hanan_bhatti.cobalt.bench/com.hanan_bhatti.cobalt.MainActivity \
  --ez bench_seed true --ez bench_haze true --es bench_animation AUTO
adb logcat -d -s COBALT_BENCH
```

Wait for `fixture_ready`. The fixture uses 500 captures, 20 folders, 100 Screening entries, and a 5 MiB Markdown note. Images use generated artwork. Audio and video reuse short, local Android test clips; neither clip is packaged in release. Repeating the seed intent reuses a matching fixture. For an empty benchmark sandbox, uninstall the benchmark package before reinstalling it.

`bench_haze` changes the benchmark sandbox's blur override. `bench_animation` accepts `AUTO`, `QUALITY`, `BATTERY_SAVER`, and `ULTRA_LIGHT`. The high refresh-rate switch is under Performance → Experimental and is enabled by default. The app logs both the active refresh rate and physical mode when the display changes.

```sh
adb shell settings get global low_power
adb shell dumpsys thermalservice
adb logcat -s COBALT_BENCH COBALT_JANK
```

## Regenerate the baseline profile

Follow [Android's Baseline Profile guidance](https://developer.android.com/topic/performance/baselineprofiles/create-baselineprofile): exercise critical user journeys instead of trying to precompile every screen. Cobalt records cold launch separately from browsing, capture, and playback. Only the cold launch journey emits Startup Profile rules; the commands here package only the merged Baseline Profile.

| Journey | What it exercises |
|---|---|
| `coldLaunch` | Launch to the populated Home feed. Seeding happens before collection. |
| `browseAndScroll` | Home, Folders, folder detail, Media Hub and its movie filter, and Search to note detail. |
| `noteCaptureAndSettings` | Large Markdown viewer and editor, radial FAB tap and Quick Note sheet, and Settings to Appearance. |
| `savedContentAndPlayback` | Link preview, fullscreen image, local video and audio playback, code, and Screening movie and TV detail. |

The Home, Folders, Media Hub, and Markdown scrolls use both slow drags and fast flings in both directions. Each gesture must reveal different fixture content. Account setup, network-dependent content, and destructive operations are intentionally excluded. Side Dock remains a separate manual check.

Run one pass per journey to check automation before a full collection:

```sh
./gradlew :baselineprofile:connectedNonMinifiedBenchmarkAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.cobaltProfileSmoke=true
```

Do not package `smoke-*` profiles. In a full collection, AndroidX repeats each journey while the rules stabilize (three stable observations, up to 15 passes per journey). The producer uses an unminified APK to collect original class names. Reinstall the minified benchmark APK before measuring. Package only the four named `cobalt-*` Baseline Profiles as one text file under `app/src/benchmark/`.

```sh
./gradlew :baselineprofile:collectNonMinifiedBenchmarkBaselineProfile
profile_dir=baselineprofile/build/intermediates/baselineprofiles/nonMinifiedBenchmark
find "$profile_dir" -type f -name 'cobalt-*-baseline-prof-*.txt' -exec cat {} + |
  LC_ALL=C sort -u > /tmp/cobalt-baseline-prof.txt
test -s /tmp/cobalt-baseline-prof.txt &&
  cp /tmp/cobalt-baseline-prof.txt app/src/benchmark/baseline-prof.txt
./gradlew :app:assembleBenchmark
```

Verify the APK contains `assets/dexopt/baseline.prof` and that the compiled profile is below Android's 1.5 MB limit. A generated profile does not establish a frame-rate improvement; use Macrobenchmark to check that.

## Measure and read results

```sh
./gradlew :macrobenchmark:connectedBenchmarkAndroidTest
find macrobenchmark/build/outputs -type f \( -name '*benchmarkData.json' -o -name '*.perfetto-trace' \)
```

Each journey runs eight iterations per compilation mode. The partial compilation case requires a packaged profile so a missing profile fails the run. Home fling and radial FAB include Haze-on and Haze-off cases. For Side Dock, enable it in the benchmark sandbox, open and dismiss the handle by hand, and inspect the `side_dock` JankStats entries.

Use `frameDurationCpuMs` P50, P90, and P99 from the Macrobenchmark JSON for CPU frame timing. Also inspect `frameOverrunMs` against the system's actual frame deadlines and the startup timing metrics for cold and warm launch. For janky-frame percentage, open each trace in Perfetto and count app frame timeline rows that report jank over all app frame timeline rows in the measurement interval. Aggregate frame counts across iterations before forming a percentage. Report the effective display rate along with the results because a lower rate changes the system frame deadline.

## Compiler and release checks

```sh
./gradlew :app:compileBenchmarkKotlin -Pcobalt.composeReports=true
find app/build/compose_reports -type f
./gradlew :app:assembleRelease
./gradlew :app:dependencies --configuration releaseRuntimeClasspath
```

Inspect the release APK's manifest and DEX for the benchmark provider, profileable flag, fixture classes, and JankStats. The generated app profile and experiment remain confined to the benchmark APK. The consumer plugin is configured to require manual generation.
