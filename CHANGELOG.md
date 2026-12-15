## [2.4.1] - 2026-12-15

### Fixes
- Fixed a startup crash on launch when updating from 2.3.0 to 2.4.0 caused by initialization order in `SettingsRepository`.

## [2.4.0] - 2026-12-14

### New Identity, Welcome & Discovery
- Updated adaptive, monochrome, and store icons to the Kobold mascot, paired with the Lead, Stone & Cobalt light/dark palette.
- Redesigned the welcome screen with real archive card previews and a sleeping Kobold illustration, and updated the About screen around an interactive Kobold stage.
- Added post-update and onboarding discovery sheets for encrypted backup/restore and browser bookmark import.

### Notes, Mentions & Rich Media
- Added note `@mentions` with inline `@` autocomplete, rich embedded previews, and automatic backlink tracking.
- Added multi-image attachments with drag-to-reorder grids, a fullscreen swipeable gallery, and a built-in photo editor.
- Improved large-note scrolling and paste handling, added a full-body audio transcription editor, and improved capture title editing and keyboard handling.
- Rebuilt the in-app video player with fast scrubbing, origin-based fullscreen transitions, native screen rotation in fullscreen, and stabilized Fit/Fill controls.
- Added streaming support with speed/progress indicators and recovery for large videos and images.

### Folders, Search & Detail View
- Redesigned the Folders directory, layered folder cards, Archive view, and inner folder browser with floating controls.
- Upgraded search with structured filters, query parsing, note body search indexing, debounced matching, and pull-to-search interactions.
- Hid the status bar in Detail view, fixed top floating pills peeking on scroll, and scaled up Editorial mode day headers and the floating scroll date indicator.

### SideDock, Widgets & Backups
- Added screenshot, screen record, and audio capture actions to the SideDock, velocity-tracked swipe-to-open gestures, configurable geometry/motion settings, and contrast-checked text over blur.
- Replaced legacy home-screen widgets with Pocket Folio and Screening, adding taste learning, score breakdowns, daily scheduling, and Trakt movie playback progress.
- Added browser HTML bookmark import/export with nested folder support, durable background link-preview enrichment, and encrypted device & Nextcloud backups with a recovery journal.

### Settings, Performance & Localization
- Added configurable Frosted and Liquid surface styles, adaptive motion and blur scaling based on device capability, and a unified floating scroll pill.
- Reorganized settings screens, added AI provider/model selection and extraction safeguards, updated storage cleanup and reminder scheduling, and expanded translations (including Portuguese and Turkish).
- Hardened database concurrency (`SQLITE_BUSY` retries and singleton handling), backup recovery, duplicate link recovery, and OCR title handling.

## [2.3.0] - 2026-11-11

Cobalt 2.3.0 combines all development since the published v2.2.2 release.
The planned 2.2.3 release was never published; its changes are included here.

### Release highlights

- Write Markdown with continuous editing, Find/Replace, table tools and recoverable drafts.
- Keep saved note history and Undo/Redo; manage local storage, Trash and recovery.
- Track movies, TV, anime and manga with optional Trakt sync and configurable providers.
- Personalize local fonts, smart folders, reminders and styled sharing.
- Use one local Cobalt app without a Cobalt account or retired cloud services.
- Refresh the product website, privacy disclosures and fifteen store screenshots.

Web Companion remains experimental. Its settings and server startup are disabled
in release builds; development can continue through an explicit debug feature flag.

The detailed source changes follow. Historical validation and its limits are in
`docs/version-comparison-v2.2.2-to-current-2026-11-09.md`. Those tests used pre-release
2.2.3 builds and do not constitute validation of the final 2.3.0 APK.

### Distribution and privacy

- Consolidate Foss/Play source flavors into one local Cobalt application. Remove
  the retired Cobalt account, Firebase/cloud deployment and upload/download
  services. Retain optional user-configured Gemini, media and Trakt integrations.
- Give debug builds their own package/data and label. Build one release APK and
  retain its R8 mapping; preserve WorkManager input-merger constructors in R8.
- Disable automatic Android backup/device transfer; restrict shared-file paths
  and redact application logs and throwable details.
- Store configured API/OAuth credentials with Android Keystore-backed AES-GCM.
  This protects credentials; it does not add biometric locking or encrypted notes.

### Notes, editor and reader

- Replace inline Room note bodies with verified, recoverable storage and resumable
  legacy migration. Keep list/search/widget/reminder reads bounded rather than
  loading every complete note into a list row.
- Add immutable 64 KiB text payloads, shared persistent range trees and durable
  saved Undo/Redo in schema 15. Reuse unchanged text across saved generations and
  lazily migrate compatible file bodies after independent SHA verification.
- Commit saved content heads, metadata/search derivatives and navigation together.
  Reject stale metadata epochs; protect staged roots, recovery work and readers.
- Use synchronized SQLite rollback journaling for authoritative shared writes.
  Preserve primary write failures, recover acknowledged drafts and retain saved
  originals when staging/publication fails. Full-document SHA work still scales
  with note size; storage sharing is not an instant-save guarantee or a backup.
- Add continuous native editing with a bounded disk-backed input window, global
  selection, Undo/Redo, cancellable paste, source styling and recoverable journals.
  Preserve accepted operations under queue pressure and release editor file locks.
- Keep Edit as plain Markdown source and Preview as rendered Markdown. Continue
  lists/checklists on Enter; preserve escaped markers and nested fenced indentation.
- Add Markdown table creation, row/column changes, alignment and next-cell actions.
  Keep fenced code protected, retain table actions and serialize rapid Undo/Redo.
- Add literal Find/Replace, batched replacement and heading navigation with bounded
  result lists and overflow indicators. Keep search focus and highlight matched text.
- Render notes incrementally with bounded parsed-block/page caches and prefetch.
  Preserve long fence/table context, inline code, table alignment and typography;
  support ATX headings, horizontal rules and custom-tab links.
- Update checklist markers without reopening the reader or resetting scroll.
  Refresh detail state after explicit Save and retain/export drafts after failures.
- Keep Quick Note text/selection independent of delayed persistence echoes; fence
  debounced writes so newer typing is not overwritten by stale draft completion.
- Distinguish loading, loading-more and empty-note states in the reader. Expose
  Find in note directly from the toolbar and retain existing note actions.

### Storage, Trash and recovery

- Add Storage with usage categories, history, Trash, unlinked files, recovery and
  cache/database maintenance pages. Distinguish saved data, protected recovery,
  disposable cache and database overhead with explicit accounting.
- Retain deleted items for 30 days, support reviewed restoration/permanent deletion,
  and keep required history/media references protected. Cancel deleted media work
  and retain provider identities so remote synchronization cannot reimport deletes.
- Retain/export/restore eligible saved versions and compact compatible older file
  versions into verified deltas. Shared history counts additional physical storage
  separately from the logical size of a version.
- Protect unsaved writing, current heads, active readers, Trash and unknown retained
  data during cleanup. Add reviewed disposable cleanup with a continuous five-second
  hold, cancellation and stale-review checks; keep advanced cleanup collapsed.
- Add themed skeleton loading, refreshed usage hierarchy, morphing pull-to-refresh
  and expressive confirmation sheets. Reuse existing recovery/settings navigation.
- Show cumulative verified/total note counts with clearer migration instructions.
  Label deletion as Move to Trash or Delete permanently according to the setting.
  Explain eligible cleanup, current-content/draft exclusions and recovery limits
  without absolute safety guarantees; keep the existing storage mechanics.

### Capture, links, folders and Home

- Add six radial capture shortcuts and camera/gallery source sheets. Review incoming
  Android shares before saving; keep document import results/errors visible until
  dismissed. Receive supported text documents with strict decoding and size policy.
- Persist link-preview jobs beyond Capture/Dock lifetimes. Keep manual descriptions
  on automatic retries; explicit Refresh can replace them with race protection.
  Fill missing social metadata without manufacturing unavailable facts.
- Prevent internal cache paths, generated names and content/file URIs from becoming
  user-facing titles. Resolve original file names, sanitize at save/display boundaries
  and repair eligible legacy path titles (issue #21).
- Detect duplicate folders, URLs and movie identities; show inline notices and offer
  applicable Trash recovery rather than silently adding another item.
- Add local smart folder ranking, fuzzy search, organization settings and a 52-week
  capture heatmap. Persist Home filters and refine empty-state guidance.
- Reduce Home card invalidation and scrollbar drag work; skip haze capture when blur
  is disabled. Calculate actual media sizes for size sorting/filtering.
- Keep inline folder controls available above the keyboard (issue #24). Dismiss
  deletion Undo on navigation and show its remaining time with a border.
- Align Saved notes, Draft recovery, Saved history and TV shows navigation labels.

### Media and providers

- Add optional Trakt OAuth PKCE/App Links, account-bound two-way synchronization,
  persistent outbox retries, pending-change review and safe token revocation.
  Guard disconnect/login races and retain unmatched IDs for later retry.
  Silence synchronization notifications and suppress them while Cobalt is active;
  remove its progress banner from the Media Hub.
- Share one movie/TV save path across Capture/Dock; reconcile TMDB/Trakt identities,
  preserve local choices/deletions and import remote progress without replacing notes.
- Consolidate Trakt, TMDB and Jikan into Media & Providers with source enablement and
  priority. Add custom Jikan v4 endpoints, cached anime/manga facts and reading labels
  for manga. Jikan items stay out of Trakt writes (local Jikan request #26).
- Add half-star local ratings, watch/read status, bookmarks, cached season/episode
  paging, progress and next-up details. Present provider/source ratings with supplied
  badges and playback/streaming-provider information when available.
- Add inline YouTube trailer playback, pause on background/offscreen, and retry.
  A missing or blocked trailer is not represented as successful playback.

### Sharing, appearance and help

- Add styled Link, Image, Movie and Note share sheets with floating hero previews,
  connected controls, themes and image/file export. Keep sheet swipes independent
  of vertical drag handling; randomize attribution on sheet launch.
- Provide Document, Minimal and Compact note cards, Markdown file export and bounded
  clipboard copy. Restore horizontally scrolling Markdown tables with edge fades;
  redesign A4 document, memo and quote layouts with typography scaled to the
  template while retaining chosen font families. Downsample oversized image
  sources and bound export dimensions.
- Reduce share-card text sizes and show longer excerpts. Preserve partial Markdown
  fences/table headers and complete rows, mark continuation, and keep Compact
  prose distinct from quotations and code without splitting Unicode characters.
- Add local FOSS fonts and licenses, live text/font previews and per-role typography
  preferences applied to reader, editor, code and Markdown layouts.
- Add adaptive local review reminders, custom delivery time, Gemini usage/daily
  token history and interactive activity charts; show configured model names.
- Add public product/legal/callback pages for Trakt App Links. These pages are a
  website and OAuth callback, not a note-editing web companion.
- Keep the installed version's complete changelog bundled with the app. Load
  published history from GitHub Releases with timestamped offline caching,
  conditional refresh and clear retry errors; preserve opt-in update checks.
- Verify the exact uploaded APK for the selected release before opening a download.
  Show explicit FOSS/Play choices for older releases and label missing APKs clearly.
  Publish releases only after checking the signed APK and uploaded bytes; generate
  website download links from confirmed release assets.
- Expand the open-source library directory.
- Allow consecutive bug reports through Report Another/input reset (issue #23).
  Refresh reporter/version headers and share icons across feedback and survey.
- Redesign the experience survey as two short steps using existing icons and theme
  colors. Leave every answer optional and unselected; use 1–10 reaction and
  recommendation sliders with Clear actions. Open the existing feedback email
  directly with plain-text answers, without requiring local saving or marking an
  email-app launch as successful delivery. Include preview/copy fallback.
- Fix missing storage experimental-API opt-in and replace deprecated bottom-sheet
  and Locale construction APIs.

### Verification and remaining scope

- Add host/device regression coverage for note migration, recovery, publication,
  shared storage, metadata, selection, media identity/sync, sharing and typography.
  Test additions and historical report commits are indexed in the full commit ledger.
- Published v2.2.2 emulator testing reproduced stale reader state after Save,
  exercised exact 100k-character note recovery and saved/opened a 400k-character
  fixture. Performance readings are emulator snapshots, not hardware guarantees.
- Verify a real signed v2.2.2 → current in-place upgrade with 500 mixed legacy
  records. Startup migration and interruption/resume retained all records, 320
  exact note bodies, 70 exact local media files, folders, archived items and the
  configured TMDB key. Detailed evidence and limits are linked in the comparison.
- Verify the subsequent survey/polish revision with 77 targeted tests, including
  slider interaction and light/dark renders. Device checks and email-delivery
  limits are recorded in `docs/app-polish-verification-2026-11-10.md`.
- Complete app backup/restore, encrypted notes, biometric app lock and per-note
  image galleries are outside this release. The experimental Web Companion is
  disabled in release builds and is not a published user feature.
  Media/account/network features, large-file budgets and every supported Android
  version require their own verified results; untested work is not marked passed.

## [2.2.2] - 2026-10-27

### Added
- **GFM Markdown Tables & Strikethrough:**
  - Added `commonmark-ext-gfm-tables` and `commonmark-ext-gfm-strikethrough` dependencies.
  - Horizontally scrollable Markdown tables with distinct headers, alternating row colors, and border strokes in `MarkdownRenderer.kt`.
  - Full support for strikethrough formatting (`~~text~~`).
- **Interactive Markdown Task Lists:**
  - Tasks formatted with `- [ ]` and `- [x]` now render as interactive checkboxes.
  - Tapping a checkbox toggles the task live and persists the updated Markdown string directly to the database.
- **Universal Markdown Accessory Toolbar (`MarkdownAccessoryToolbar`):**
  - Quick-format toolbar with actions for H1, H2, Bold, Italic, Strikethrough, Checklist, Quote, Bullet list, Numbered list, Inline code, Code block, and Links.
  - Pinned Edit / Preview toggle to switch between typing and rendered Markdown on the fly.
  - Pinned above the software keyboard in `CaptureScreen.kt` and inside `GlobalExpandingFab.kt`.
- **Smart Clipboard URL Detection & Quick Paste Chip:**
  - Added `ClipboardUrlHelper.kt` to validate URLs, prepend `https://` if missing, and parse clean domain names.
  - One-tap `ClipboardPasteChip` in both Capture Screen and Side Dock, reading clipboard once per mount to eliminate Android 12+ clipboard toast spam.
- **Dedicated Delete Button in Edit Mode:**
  - Added a minimal 44dp circular delete control in `CaptureScreen.kt` bottom bar (isolated on the left) with `ExpressiveConfirmationDialog` to prevent accidental deletion.
- **Detail Screen Top Bar Deletion:**
  - Streamlined delete icon button directly in `DetailScreen.kt` top bar with confirmation dialog and automatic navigation back to Home.
- **Curated 20-Icon Folder Palette & Unified Styling:**
  - Expanded `FoldersScreen.kt` with a curated 20-icon set (bookmark, idea, checklist, vault, globe, movie, image, archive, lock, tools, etc.) with alias resolution in `getFolderIconRes(...)`.
  - Consistent folder icons and hex theme colors across Home chips, Detail view, Floating Side Dock, and OCR capture.
- **Dynamic Issue Template Version Synchronization:**
  - Added `scripts/sync_issue_versions.py` and Gradle task `syncIssueVersions` wired to `preBuild`, automatically keeping GitHub issue templates and security policy in sync with the current app version.
- **Direct FOSS Markdown Export & Fixed Email Flow:**
  - Added direct `.md` file export via `FileProvider` (`shareOrExportFeedback`) for bug reports and survey responses on FOSS flavor.
  - Updated developer contact email to `hannanbhatti2006@gmail.com` with URL-encoded mailto fallback.
- **Gradient Fading Edge Modifier (`Modifier.horizontalFadingEdges`):**
  - Added `FadingEdges.kt` providing subtle horizontal gradient fade masks for scrollable rows.
- **Custom Vector Drawables:**
  - Added `ic_custom_bookmark`, `ic_custom_checklist`, `ic_custom_idea`, `ic_custom_paste`, `ic_custom_select_all_bold`, `ic_custom_sidedock`, `ic_custom_vault`.

### Changed & Improved
- **Modular Capture Screen Architecture:**
  - Decomposed into dedicated sub-screens: `TextCapturePage`, `AudioCapturePage`, and `LinkCapturePage`.
  - Borderless title input with category-accented cursor.
  - Keyboard Inset Awareness: Hides heavy bottom elements when typing for maximum vertical space.
  - Settled-state pager synchronization (`snapshotFlow { pagerState.settledPage }`) preventing swipe jank.
  - Frosted bottom action bar with blurred Haze effect, cancel on left, and save on right.
- **Audio Recorder & Player Overhaul:**
  - Frosted container with subtle accent border and rounded corners.
  - Real-time waveform visualizer with normalized amplitudes and pulsating recording dot indicator.
  - Monospace font for clear elapsed/total time readout (`00:00 / 00:00`).
  - Action row with Retry Transcript (with live spinner) and Re-record.
  - Added audio safety checks requiring minimum file size (1 KB) and duration.
- **Sleek Half-Height (42dp) Undo Deletion Toast:**
  - Redesigned item deletion toast to a sleek 42dp capsule with 4-second auto-dismiss and horizontal swipe-to-dismiss.
  - Corrected surface container and on-surface colors to naturally adapt to both Light and Dark themes.
- **Multi-Selection Mode (`HomeScreen.kt`):**
  - "Select all" button now functions as a toggle (Select All / Deselect All) with dynamic icon switching.
- **Cloud Undo Preservation:**
  - Soft-deleting items preserves Cloud Storage media so tapping UNDO fully restores cloud-synced items.

### Fixed
- **TMDb Search Retry Above Scrim:**
  - Rendered network timeout feedback banner inside `MediaSearchBottomSheet`, ensuring Retry clicks are directly handled without dismiss scrim interference.
- **Shared Element Transition Glitches:**
  - Introduced `TransitionCoordinator` in `SharedElementHelper.kt` to selectively enable shared bounds only for items in viewport, eliminating layout jumps between Home and Media Hub.
- **Auto-Title Fallback for Untitled Items:**
  - Automatically extracts up to 60 characters from the first non-blank line of content (stripping `#` headers) when title is left empty.
- **Detail Screen Folder Tag Overflow:**
  - Made folder tags horizontally scrollable to prevent UI clipping.
- **Side Dock Header Icon & Detail View Styling:**
  - Replaced generic tool icon with dedicated `ic_custom_sidedock` and unified folder colors.

## [2.2.1] - 2026-10-26

### Fixed & Improved
- **Video Playback:** Resolved YouTube trailer playback configuration errors and added support for playing direct YouTube video URLs in the video player.
- **AI Audio Transcription:** Updated Gemini transcribe API endpoint handling and response schema parsing for seamless voice memos.
- **Page Transitions & Motion:** Enhanced page transitions, card morph animations, and choreographed detail entry for a smoother UI experience.
- **Stability & Fixes:** Minor bug fixes and performance improvements.

## [2.2.0] - 2026-10-24

### Added
- **Material 3 Expressive Settings Hub:** Redesigned Settings into 5 dedicated group categories (Appearance, Intelligence, Floating Dock, Widgets, Help & Support) featuring connected pill shapes, searchable model selectors, and smooth collapsible headers (`CollapsibleCommonTopBar`).
- **Side Dock Physics Studio & In-Dock Reader:** Introduced fluid elastic side dock morph curves with custom stiffness/damping physics controls and a real-time Canvas preview studio. Users can now view, read, and copy item details directly within the floating dock without opening the main application.
- **AI Model Segregation & Custom OCR Prompts:** Independent selection for Gemini Vision vs Audio transcription models with support for Gemini 2.5/2.0/1.5, accompanied by a customizable OCR system prompt and human-friendly error mapping (`GoogleApiErrorMapper`).
- **Humorous OCR Loading States:** Added playful, rotating loading messages (`OcrLoadingMessages`) that entertain users during image text extraction.
- **Dual Bold/Outline Navigation & Motion:** Redesigned bottom navigation bar with custom paired bold/outline vector icons, tab state persistence, and directional AOSP Shared Axis horizontal slide transitions.
- **Inline Folder Creator (`InlineNewFolderCreator`):** Lightweight inline component with built-in preset icon picker for instant folder creation inside Capture, OCR, and Home screen folder assignment dialogs.
- **Full Text Selection in Detail View:** Wrapped Detail Screen content in `SelectionContainer` enabling seamless text highlighting and copying.
- **Bi-Directional Mixed Script Markdown:** Upgraded Markdown renderer with per-paragraph RTL auto-detection (Urdu, Arabic, Hebrew) and modern Compose `LinkAnnotation` clickable links.
- **Cobalt Contributor Recognition:** Awarded a verified "Cobalt Contributor" profile badge upon submitting in-app surveys or bug reports.

### Changed
- Replaced raw file URIs on Folder screen cards with clean titles, descriptions, and media preview thumbnails matching Home cards.
- Unified Folder screen item sharing with `FileProvider` and visual download progress feedback.
- Migrated clipboard operations across the app from deprecated `LocalClipboardManager` to modern Compose `LocalClipboard`.
- Restricted screen blur strictly to the floating dock panel, keeping background screens sharp with a subtle dismiss scrim.
- Replaced duration-based edge panel animation with authentic spring stiffness and damping physics.

### Removed
- Removed simulated in-app diagnostics radar and fake latency benchmarks, replacing them with a fully honest Help Center & FAQ knowledge base.

### Fixed
- **ProGuard R8 Reflection Rules:** Added missing `-keep` rules for Firebase Auth methods used during environment diagnostics in Play builds.
- **Detail Screen Dismiss Flicker:** Cached `displayedItem` during back-press pop animations to prevent blank card flashes on exit.
- **Landscape Dock Bounds:** Coerced handle height dynamically on landscape screens to prevent off-screen overflow.

## [2.1.2] - 2026-10-13

### Added
- **Opt-In Update Checks (FOSS):** Added an opt-in toggle in Settings -> Release & Updates ("Auto-Check for Updates", default OFF) so F-Droid releases do not check GitHub without explicit consent.
- **Radial FAB Tap Support:** Enhanced `GlobalExpandingFab` so a single tap opens and holds the radial menu open, allowing direct item selection alongside the existing swipe/drag gesture.

### Changed
- **Decoupled Home & Search Feeds:** The Home feed now strictly tracks folder selections, while the Search tab manages its query independently and resets on back navigation.
- **FOSS Clean Architecture:** Completely removed cloud sync/upload/download background services and foreground notification requirements from the FOSS build.
- **Jikan Anime API Guidance:** Added a custom `User-Agent` (`Cobalt-AndroidApp/2.1.2`) and updated the empty search state to provide clear guidance if third-party anime servers time out.

### Fixed
- **Persistent Permission Nag:** Removed repetitive "Backup Notifications" dialog prompts when saving captures.

## [2.1.0-beta] - 2026-10-08

### Added
- **Radial Menu FAB:** Completely rewrote `GlobalExpandingFab` with a highly tactile radial menu and floating canvas overlays for Quick Notes and Folder creation.
- **TMDb Rich Media Expansion:** Massively upgraded media hub pulling Runtime, Taglines, Budgets, Revenue, and Production Companies from TMDb.
- **True Native Archiving:** Migrated system-wide archiving to a native `isArchived` boolean field, replacing old string-based folder hacks.
- **FOSS Enhancements:** Dynamic flavor titles ("Cobalt FOSS") with adaptive frameless version tags.
- **File Sharing:** Added a proper Android `FileProvider` to enable secure external media sharing.

### Changed
- Replaced manual swiping on the Capture Screen with a native, fluid `HorizontalPager`.
- Replaced Detail Screen inline image zooming with a dedicated full-screen overlay to fix scroll blocking.
- Upgraded the Room database to Version 6 to support extended media metadata.
- Upgraded brand icons to authentic SVGs for Apple, Crunchyroll, Disney, HBO, Hulu, Netflix, Prime, and YouTube.

### Fixed
- Squashed recursive cloud sync bug in `DataDownloadService` by utilizing `saveItemLocallyOnly()`.
- Fixed home screen archive cards improperly rendering content URIs instead of extracted text for images.
- Removed legacy `ImageMarkingCanvas` that disrupted vertical scrolling gestures.
- Hid FOSS cloud sync icons for non-signed-in users and filtered duplicate streaming providers.

## [2.0.0] - 2026-10-07

### Added
- **Major Rebranding:** Completely rebranded the application from "Second Brain" to "Cobalt" across the entire codebase.
- **Mathematical Vector Icon:** Hand-crafted a pure mathematical geometric vector icon for the new Cobalt branding.
- **FOSS Badge:** Added a sleek, minimalist FOSS badge to the UI for the open-source flavor.
- **Firebase Alignment:** Migrated backend cloud storage and database connectivity to the new `com.hanan_bhatti.cobalt` package name and updated `google-services.json`.

### Changed
- Refactored deep links to `cobalt://`.
- Updated all diagnostic tools, crash reporters, and underlying services (e.g., `CobaltOcrOverlayService`) to reflect the new identity.

## [1.1.0-beta01] - 2026-10-06

### Added
- **Beta Release (v1.1.0-beta01):** Promoted Cobalt to 1.1.0-beta01!
- **Tab Swiping & Auto-Scroll:** Added horizontal swipe gesture in Capture Screen to fluidly switch between item types (OCR, Note, Shows, Link), and added auto-scrolling to the active tab.
- **Save Progress Shimmer:** Added a sleek shimmering progress animation to the Save button on the Capture Screen, perfectly matching the rounded corner styling.
- **Swipe-to-Dismiss Banners:** Redesigned `AppFeedbackBanner` to have a slimmer height and added swipe-to-dismiss gesture for quick clearing.

### Fixed
- **Floating Panel Ergonomic Layout Gap:** Fixed a massive empty gap in the Edge Panel overlay and ensured the "Quick thought..." bar is properly anchored at the bottom edge during high-anchor interactions.
- **OCR Background Link Previews:** Fixed a lifecycle issue where saving a link via the OCR overlay immediately killed the metadata extraction process. Moved preview scraping to an app-level scope to guarantee extraction completes in the background.
- **Gemini Key Validation:** Relaxed the hardcoded "AIza" prefix validation check for Gemini API keys to properly support valid enterprise and specific regional keys.
- **Blank Media Search Timeout:** Fixed a bug causing silent timeout hangs when editing existing items by preventing empty media search queries on screen load.

## [1.0.0] - 2026-08-05

### Added
- **Official Stable Release (v1.0.0):** Promoted Cobalt to official 1.0.0 Stable production release!
- **Dynamic Ergonomic Edge Panel & Landscape Mode:** Built dynamic Fitts's law thumb reachability engine for the Edge Panel. High handle positions (< 50% height) dynamically move Quick Actions (`OCR`, `Note`, `Shows`, `Link`, `Open`) and Quick Note to the bottom of the card directly under the thumb. Added landscape mode dimension scaling (`300dp × 280dp`).
- **FOSS Offline Crash Handler & Email Reporting System (`FossCrashReporter`):** Implemented native uncaught crash interceptor saving device info and full stacktraces to local storage, with an automatic Material 3 `ExpressiveCrashReportDialog` on next launch supporting direct email reports to `hannanbhatti2006@gmail.com`.
- **Unified Local & Cloud Feedback Persistence (`FeedbackSubmissionManager`):** Built unified data persistence manager for bug reports, feature requests, and in-app surveys that writes locally to `context.filesDir/feedback/` and syncs with Firestore when online.
- **Guaranteed Zero Data Loss Architecture:** Guaranteed data preservation across FOSS and Play builds for both Guest and Signed-in users.
- **Real-time Online GitHub Update Checking Engine:** Integrated `AppVersionManager.checkOnlineUpdates()` against GitHub Releases API with automatic startup update notifications and direct download links.
- **Harmonized Material 3 Expressive UI & Theme Consistency:** Cleaned up input field container fill colors, title placeholder single-line bounds, and bottom sheet surface theme colors.

### Fixed
- **`CobaltOcrOverlayService` Range Coercion Crash:** Resolved `IllegalArgumentException: Cannot coerce value to an empty range` when calculating Y positions in landscape or small screen heights by enforcing `maxCenterY.coerceAtLeast(minCenterY)`.
- **Dummy Feedback Submission Fix:** Replaced dummy delay simulations in `FeedbackScreen` and `SurveyBottomSheet` with authentic persistent storage.
- **Title Placeholder Line Wrapping:** Enforced single-line constraints (`maxLines = 1`, `TextOverflow.Ellipsis`) on title text fields.

## [1.0.0-rc02] - 2026-08-04

### Added
- **Second Release Candidate (1.0.0-rc02):** Promoted build to official RC02 channel.
- **F-Droid Build Recipe & Fastlane Synchronization:** Formatted `.yml` metadata file, added commit SHA tracking, and aligned Fastlane changelog files.

## [1.0.0-nightly01] - 2026-07-23

### Added
- **Bleeding-Edge Nightly Build Channel (1.0.0-nightly01):** Promoted build to official Nightly testing channel for unverified experimental feature testing.
- **Android 12+ Tuned Haptic Engine Manager (`HapticManager`):** Implemented high-precision vibration composition primitives for presses, long presses, swipe ticks, and success actions (disabled by default with user toggle).
- **App-wide User-Friendly Error Banners & Network Resilience (`AppFeedbackBanner`):** Built animated top feedback banner with non-infinite network call timeouts (15s hard ceiling) and human-friendly error messages.
- **Gamified In-App Experience Survey Sheet (`SurveyBottomSheet`):** Built 2-step micro-wizard with reaction emojis, feature chips, 1-10 NPS rating scale, and Firestore persistence.
- **Profile Sections Reorganization & Account Deletion Flow:** Restructured Profile settings into 4 distinct containers and added a deep Account Deletion button with confirmation checkbox.

### Fixed
- **Search Panel Movie Icon:** Fixed item icon mapping so movies, TV shows, and anime in the Search panel display movie icons and poster thumbnails instead of document/text icons.
- **Deprecation Warnings Cleanup:** Replaced deprecated `Icons.Default.Send` with `Icons.AutoMirrored.Filled.Send` and replaced deprecated Compose `LocalClipboardManager` with native Android `ClipboardManager`.

## [1.0.0-rc01] - 2026-07-23

### Added
- **First Release Candidate (1.0.0-rc01):** Promoted build to official Release Candidate status ahead of 1.0 STABLE.
- **Dynamic Build Channels & Version Badging:** Added dynamic channel detection (ALPHA, BETA, NIGHTLY, RC, STABLE, DEV) with custom Material 3 Expressive tag colors (`AppVersionBadge`).
- **Release Notes & Updates Hub:** Built `ReleaseNotesBottomSheet` and dedicated Settings subscreen (`ReleaseUpdatesScreen`) with real-time update checking and `CircularWavyProgressIndicator` loading animation.
- **Update Notification Sheet:** Created `UpdateAvailableBottomSheet` to notify users of new version availability with highlights and direct update options.
- **App-wide RTL Text Support:** Implemented automatic Right-to-Left (RTL) text direction detection (`RtlUtils.isRtl()`) for Urdu, Arabic, and Hebrew in Markdown renderers, Rich Text editor, and memory item screens.
- **Unified Material 3 Expressive Dialogs:** Converted generic dialogs to standard `ExpressiveAlertDialog` and `ExpressiveConfirmationDialog` with `28.dp` corner radius and `surfaceContainerHigh` containers.
- **Unified Loading Indicators:** Replaced plain progress bars across `HomeScreen`, `AuthScreen`, `CaptureScreen`, and `GlobalExpandingFab` with `CircularWavyProgressIndicator`.

### Fixed
- **API Key Gemini Model 404 Error:** Automatically re-fetched Gemini model list and validated `selectedModel` upon API key save to prevent 404 errors on initial AI requests.
- **RTL Alignment Mismatch:** Fixed text layout direction for right-to-left scripts in detail views and note editing.

### Added
- **Global Dynamic Light/Dark Theme Color Adaptation:** Implemented HSL-based color transformation (`Color.toThemeColor(isDark)`) across all folders, categories, widgets, OCR overlay, and settings screens to adapt colors for dark mode without losing brand presets.
- **Header Top Inset Cleanups:** Consolidated top bar header spacing immediately below the system status bar across all main screens.

## [0.9.2-beta01] - 2026-07-22

### Added
- **Media Hub Screen:** Built dedicated Media Hub featuring watch status filter chips, category tabs, poster cards, and pull-to-refresh.
- **Auto-Complete Media Search:** Interactive bottom sheet search for real-time movie, TV show, and anime queries.
- **TMDb Media Enrichment:** Automated fetching of streaming watch providers, genres, release years, vote ratings, and trailers for movies, TV, and anime.
- **Anime Auto-Detection:** Built East Asian anime auto-detection algorithms and added genre filter chips to the Hub.
- **OCR Overlay Media Integration:** Direct media searching and single-tap saving directly from inside the OCR overlay panel.
- **Global FAB & Navigation:** Added Media tab to bottom navigation, top bar media action icon, system folder category entry, and a Movies & Anime action to the Global Expanding FAB.
- **Streaming Provider Branding:** Embedded vector icons and theme colors for streaming providers.
- **Data Domain & Storage Extensions:** Updated Room entities, domain models, and repository mappings to store `releaseYear`, `rating`, and media metadata.

### Changed
- **Staggered Grid Layout:** Embedded section headers and filter chips directly into the home screen staggered grid layout.
- **TMDb Settings Organization:** Relocated TMDb API key configuration to a dedicated subscreen inside the App settings section.
- **Widget Category Support:** Updated capture and recent item widgets to support media category items.

### Fixed
- **OCR Tab Save Separation:** Separated save button logic per tab to allow independent saving for links and note items.
- **Instant Local Saving:** Enabled instant DB saves for extracted links prior to background metadata fetching.
- **Widget Sync on Edge Notes:** Triggered instant widget recomposition when saving quick edge notes from the overlay.
- **Firestore Sync Path Formatting:** Resolved Firestore folder document path slashes and fixed early exit bugs in `syncUnsyncedItems`.
-
### Fixed
- **Active State Update Syncing:** Updated `updateSavedItem` to instantly update state metrics inside the active detail view when modifying properties.
- **Dynamic System Category Coloring:** Fixed the edge panel and capture widgets' coloring logic to support dynamic/system theme color schemes.

## [0.9.1-beta02] - 2026-07-21

### Added
- **Edge Panel Animation Studio:** Subpage featuring 5 animation presets, custom duration/scale/easing controls, and live hot-reloading.
- **Dynamic Category Tinting:** QuickCapture action button background tinting using category accent colors with `onUpdate` callbacks.
- **Real-Time Widget Sync:** Updated `WidgetTheme` to mirror app theme and improved real-time `WidgetUpdater` recomposition.

### Changed
- **Synchronous Preference Persistence:** Updated widget preference saving to use `commit()` for immediate synchronous writes.
- **Widget Settings Polish:** Removed redundant theme selector and added a "no-widget" fallback card in profile settings.
- **Subpage UI Layouts:** Added bottom padding across subpages, horizontal scrolling for filter chips, and single-line action buttons.

### Fixed
- **Animation Color Flashing:** Clamped color, alpha, radii, and layout fraction bounds in `expandPanel` and `collapsePanel` to eliminate pink/green extrapolation artifacts.
- **Composable Modernization:** Replaced deprecated `TabRow` with `SecondaryTabRow` in `WidgetSettingsScreen`.
- **Widget Preview Clipping:** Made 2x4 widget previews scrollable within the customizer view.

## [0.9.1-beta01] - 2026-07-21

### Added
- **Widget Customizer Engine:** Production-grade `WidgetSettingsScreen` with live interactive previews, real user archive data rendering, category filtering, opacity controls, and active widget detection.

### Changed
- **Settings UI:** Redesigned the main Settings screen into clean, logical section groups with clear visual badges.
- **Window Animation Geometry:** Corrected collapse corner radii math and tuned morph curve interpolation for the edge panel.
- **Media Availability Logic:** Scoped `isUnavailable` state evaluation strictly to media items (images, videos, audio) to prevent text file false-positives.

### Fixed
- **Oppo/ColorOS Crash:** Replaced reflection-based Moshi JSON parsing in Glance widgets with `org.json` to resolve stuck loading states on custom Android ROMs.
- **Back Gesture Navigation:** Restored the `FLAG_NOT_FOCUSABLE` window flag upon overlay collapse to fix Android system back-swipe gesture blocking.
- **OCR Workflow:** Prevented tab switches during image saves, defaulted to styled Markdown previews, and enabled instant task exit.
- **Metadata Extraction:** Resolved relative `og:image` preview URLs using absolute URL resolution (`absUrl`) and added graceful HTTP error handling.

## [0.9.0-beta02] - 2026-07-20

### Added
- **Glance Widgets:** Dedicated `RecentItemsWidget` and `QuickCaptureWidget` components featuring dynamic color support.
- **Background Data Downloader:** `DataDownloadService` and `DataDownloadManager` for asynchronous background media retrieval.
- **Search Capabilities:** Fuzzy and synonym-aware search ranking utilizing Levenshtein distance scoring.
- **Device Session Management:** Remote session tracking, device type detection, and profile session management.
- **Code Syntax Highlighting:** Custom `CodeHighlighter` utility for real-time Markdown code block styling.
- **Media Processing:** `Coil-Video` support for inline video thumbnail rendering and preservation of audio transcripts during cloud sync.
- **UI Blur Effects:** Performance-gated dynamic background blur (`Haze`) with automatic RAM/OS capability detection.
- **Theming:** Dynamic Material You color extraction on Android 12+ across UI screens and widgets.
- **Telemetry:** Firebase Crashlytics, Firebase Performance monitoring, and privacy-first Analytics with query masking.
- **Battery Management:** `BatteryOptimizationHelper` to request background execution permissions.
- **Repository Standards:** AGPLv3 license headers, issue/PR templates, and updated contributor documentation.

### Changed
- **Quota Calculations:** Updated cloud quota logic to treat text/link items as free, counting only media files against the 512MB limit.
- **Unavailable Media Handling:** Added an `isUnavailable` flag and custom visual placeholders for items deleted from cloud storage.
- **Edge Panel Animation:** Implemented per-frame window layout bounds morphing during edge panel expansion and collapse to prevent visual snapping.

## [0.9.0-beta01] - 2026-07-18

### Added

#### Capture
- Added system share sheet support to instantly capture text, images, videos, and links shared from other applications.
- Added quick capture actions through an expanding floating button to manually type notes, bookmarks, or code snippets.
- Added Android app launcher shortcuts for initiating smart selection scanning and quick note drafts directly from the home screen.
- Added home screen widgets for fast capture access and previewing recently archived items.

#### Floating OCR
- Added a swipeable floating edge-handle panel to invoke capture tools over any running application.
- Added region-marking selection capability to crop specific screen segments for content ingestion.
- Added automated image text extraction using Google Gemini to convert screenshots into digital notes.
- Added fuzzy link extraction to detect shared URLs in captured screenshots and review them before saving.

#### Voice Memos
- Added a voice recording interface with live audio waveform feedback.
- Added automated Gemini audio transcription to convert spoken notes into text.
- Added smart speech-formatting to clean up voice transcriptions and generate titles in markdown format.

#### Organization
- Added custom color-coded folders using design system stickers to group relevant notes.
- Added drag-and-drop gestures to reorder folder positions and rearrange archive lists.
- Added automated media categorization to organize elements by note type.
- Added folder archiving to remove items from the active dashboard without permanent deletion.

#### Privacy & Sync
- Added offline-first storage using a local database to ensure instant app launch and accessibility without network connection.
- Added cloud backup sync to secure database updates and media files on Firebase.
- Added secure, passwordless authentication using Google Sign-In and email login links.
- Added storage diagnostics to compress cached media and export or import database backups.
-
