# Library Upgrade & Animation/Performance Plan (2026-11-29)

Tracking document for upgrading project dependencies one library at a time, followed by a dedicated pass to modernize animations, blur effects, and runtime performance.

---

## 1. Upgrade Progress

### Completed
- [x] **Jetpack Compose BOM (`androidx.compose:compose-bom`)**: `2024.09.00` → **`2026.09.00`**
  - **File:** [gradle/libs.versions.toml](gradle/libs.versions.toml#L12)
  - **Core versions unlocked:** Compose UI / Animation / Foundation / Runtime `1.12.x` (aligned with `material3 = "1.5.0"` and installed `android-37.0` SDK; `2026.11.01` requires `compileSdk 37.1+`).
  - **Verification:** `./gradlew compileReleaseKotlin :app:processReleaseResources` — **BUILD SUCCESSFUL** (2m 20s).
  - **New compiler warnings to note:**
    - `BasicTextField(value, onValueChange, ...)` and `VisualTransformation` / `PasswordVisualTransformation` are deprecated in favor of `BasicTextField(state: TextFieldState, ...)` / `OutputTransformation` / `BasicSecureTextField` (seen in `OcrCaptureActivity.kt`, `CodeHighlighter.kt`, `FolderBottomSheet.kt`, `GlobalExpandingFab.kt`, `InlineNewFolderCreator.kt`, `NoteActionsBottomSheet.kt`, `SideDockContent.kt`, `AiModelsSettingsScreen.kt`, `BackupSettingsScreen.kt`, `CaptureScreen.kt`, `ContinuousNoteEditor.kt`, `HomePullSearchBar.kt`, `MarkdownUtils.kt`, `MovieApiKeyScreen.kt`, `ScreeningTasteComponents.kt`, `SearchScreen.kt`).
    - Existing `@ExperimentalHazeApi` warnings in [CobaltBlurConfig.kt](app/src/main/kotlin/com/example/ui/components/CobaltBlurConfig.kt#L104) (will be addressed with Haze 2.1.0).

- [x] **Haze (`dev.chrisbanes.haze`)**: `1.7.2` → **`2.1.0`**
  - **Files:** [gradle/libs.versions.toml](gradle/libs.versions.toml), [app/build.gradle.kts](app/build.gradle.kts), [CobaltBlurConfig.kt](app/src/main/kotlin/com/example/ui/components/CobaltBlurConfig.kt)
  - **Changes:** Split into `haze` + `haze-blur` `2.1.0`; migrated `hazeEffect` / `HazeStyle` / `HazeTint` / `HazeInputScale` to `hazeBlur(input = HazeInput.Sources(...), ...)` / `HazeBlurStyle` / `HazeColorEffect.tint(...)` / `HazePerformanceMode`.
  - **Verification:** `./gradlew compileReleaseKotlin` — **BUILD SUCCESSFUL** (3m 23s). Cleared all `@ExperimentalHazeApi` warnings in `CobaltBlurConfig.kt`.

- [x] **Activity Compose (`androidx.activity:activity-compose`)**: `1.10.1` → **`1.13.0`**
- [x] **Lifecycle (`androidx.lifecycle:*`)**: `2.8.7` → **`2.11.1`**
- [x] **Navigation Compose (`androidx.navigation:navigation-compose`)**: `2.8.9` → **`2.10.2`**
- [x] **WorkManager (`androidx.work:work-runtime-ktx`)**: `2.10.5` → **`2.12.0`**
- [x] **Media3 (`androidx.media3:*`)**: `1.5.0` → **`1.11.1`**
- [x] **Room (`androidx.room:*`)**: `2.7.0` → **`2.8.5`**
- [x] **Coil (`io.coil-kt` → `io.coil-kt.coil3`)**: `2.7.0` → **`3.6.3`** (migrated `coil.*` → `coil3.*`, added `coil-network-okhttp`, updated `SingletonImageLoader.Factory` in `CobaltApplication.kt`, `result.image` / `toBitmap()` in `FolioRows.kt`, `ScreeningArtworkCache.kt`, `CobaltViewModel.kt`, `ImageShareCard.kt`, `LinkShareCard.kt`, and `Transformation()` in `MediaHubScreen.kt`)
- [x] **OkHttp (`com.squareup.okhttp3:*`)**: `4.10.0` → **`5.5.1`** (`okhttp`, `logging-interceptor`, `mockwebserver`, `okhttp-tls`)
- [x] **Retrofit & Moshi Converter (`com.squareup.retrofit2:*`)**: `2.12.0` → **`3.0.0`**
- [x] **AndroidX Browser (`androidx.browser:browser`)**: `1.8.0` → **`1.10.0`**
- [x] **jsoup (`org.jsoup:jsoup`)**: `1.17.2` → **`1.24.1`**
- [x] **CommonMark (`org.commonmark:commonmark*`)**: `0.21.0` → **`0.33.0`**
- [x] **Roborazzi (`io.github.takahirom.roborazzi:*`)**: `1.59.0` → **`1.79.0`**
  - **Verification:** `./gradlew compileReleaseKotlin` — **BUILD SUCCESSFUL** (2m 23s).
- [x] **Blur & Liquid Glass Settings Overhaul** (`haze-blur` + `haze-glass` `2.1.0`)
  - **Files:** [CobaltBlurConfig.kt](app/src/main/kotlin/com/example/ui/components/CobaltBlurConfig.kt), [SettingsRepository.kt](app/src/main/kotlin/com/example/data/repository/SettingsRepository.kt), [CobaltViewModel.kt](app/src/main/kotlin/com/example/ui/viewmodel/CobaltViewModel.kt), [BlurSettingsScreen.kt](app/src/main/kotlin/com/example/ui/screens/BlurSettingsScreen.kt), [settings_strings.xml](app/src/main/res/values/settings_strings.xml)
  - **Added:** Surface style (`Frosted blur` vs `Liquid glass`), `Glass refraction` slider, `Performance mode` (`Performance` / `Balanced` / `Quality`), `Progressive edge blur` toggle, `Connected liquid morph` (`hazeGlassContainer`) toggle, and `Dialog & sheet backdrop blur` toggle, with 6 linear Iconsax icons.
  - **Verification:** `./gradlew compileReleaseKotlin :app:processReleaseResources` — **BUILD SUCCESSFUL** (2m 20s).

---

## 2. Post-Upgrade Animation, Blur & Performance Plan

Once the library upgrades above are verified, we will plan and implement improvements across these areas:

1. **Blur & Glass Effects Overhaul (Haze 2.1.0 + Compose 1.13)**
   - Migrate [CobaltBlurConfig.kt](app/src/main/kotlin/com/example/ui/components/CobaltBlurConfig.kt) and blur consumers to Haze 2.1.0 (`haze-blur`, `haze-glass`, `HazeSampling.Adaptive` / `HazePerformanceMode` for 15–37% faster CPU frame times, and `hazeGlassContainer` for connected glass surfaces).
   - Evaluate native Compose 1.13 progressive blur (`BlurRadiusSpec`) and built-in `Dialog`/`Popup` blur properties for modal overlays and [BlurSettingsScreen.kt](app/src/main/kotlin/com/example/ui/screens/BlurSettingsScreen.kt).

2. **Shared Element & Navigation Transitions (Compose 1.13)**
   - Audit `SharedTransitionLayout` usage in [MainActivity.kt](app/src/main/kotlin/com/example/MainActivity.kt), [ScreenWrapper.kt](app/src/main/kotlin/com/example/ui/components/ScreenWrapper.kt), [HomeScreen.kt](app/src/main/kotlin/com/example/ui/screens/HomeScreen.kt), [FoldersScreen.kt](app/src/main/kotlin/com/example/ui/screens/FoldersScreen.kt), [MediaHubScreen.kt](app/src/main/kotlin/com/example/ui/screens/MediaHubScreen.kt), and [MediaDetailScreen.kt](app/src/main/kotlin/com/example/ui/screens/MediaDetailScreen.kt).
   - Introduce `DeferredTransition` + `permitTransformDuringDeferredTransition` for gesture-driven sheets, swipeable banners ([AppFeedbackBanner.kt](app/src/main/kotlin/com/example/ui/components/AppFeedbackBanner.kt)), and smooth velocity handoff.

3. **Micro-Interactions & Shape Morphing**
   - Upgrade press/expand/toggle interactions in [GlobalExpandingFab.kt](app/src/main/kotlin/com/example/ui/components/GlobalExpandingFab.kt), [CustomBottomBar.kt](app/src/main/kotlin/com/example/ui/components/CustomBottomBar.kt), [ExpressiveSwitch.kt](app/src/main/kotlin/com/example/ui/components/ExpressiveSwitch.kt), and [PressEffects.kt](app/src/main/kotlin/com/example/ui/components/PressEffects.kt) using `PolygonShape` / `MorphPolygonShape` and `MeshGradientPainter` where appropriate.

4. **UI & Text Performance Cleanup**
   - Leverage Compose 1.13 `Modifier.visible()` (skipping draw phase without relayout) and `Modifier.onVisibilityChanged()`.
   - Optionally migrate deprecated `BasicTextField(value, onValueChange)` / `VisualTransformation` usages to `TextFieldState` / `OutputTransformation` for smoother typing and reduced recomposition overhead.
