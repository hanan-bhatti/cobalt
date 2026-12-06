# Cobalt Product Roadmap

This roadmap tracks upcoming releases using a **Now / Next / Later** structure, compiled from user crash reports, experience surveys, and open GitHub issues (`hanan-bhatti/cobalt`).

---

## Now — Current Major Release *(Version TBD)*

### Remaining Work
- [ ] **Support saving multiple items together in a single save** — E.g., attaching an image to a saved website link *(Don C Armstrong, Dec 1, 2026 — awaiting workflow preference)*
- [ ] **Follow up on navigation/UX & speed/stability feedback** — Open replies to SimJuillian Tolero and hottochara

### Completed in This Cycle
- [x] **Fix `SQLiteDatabaseLockedException` (`SQLITE_BUSY`) on startup** — True singleton `AppDatabase.getDatabase` + stepped `PRAGMA busy_timeout = 5000`
- [x] **Redesign SideDock capture suite** — Sleek Iconsax-style icons, frosted glass capture pill, scrollable circular screenshot batch pill, Mic/Device Audio options + 3-2-1 countdown, Android 10+ playback audio muxing, and viewport-clamped draggable audio pill
- [x] **Multi-GB video & large image reliability** — Upfront storage check, 64 KB streaming copy, instant `renameTo()` move, smoothed MB/s progress bar, image grid morphing `LoadingIndicator` skeletons, `DetailScreen` *"Save to Cobalt"* rescue button, and plain-language error cards
- [x] **Fix keyboard obscuring text boxes** — Audited all inputs and added missing `.imePadding()` to `FeedbackScreen`, `SupportScreen`, `SurveyBottomSheet`, `NoteActionsBottomSheet`, and `MediaSearchBottomSheet`
- [x] **Upgrade title editing UX** — Switched `CaptureTitleSection` to `TextFieldState` + `SingleLine` for smooth horizontal cursor scrolling, auto-select-all on first focus across all capture types, and 1-tap clear
- [x] **Verified already shipped:** `jt1.undo` enum crash, duplicate link warning toast, additional AI providers (OpenAI, OpenRouter, Groq, Custom), Turkish (`tr`) localization (`#30`), Backup & Restore (`#27`), and Note Image Galleries (`#25`)

---

## Next — Following Release

- [ ] **#29 — `[Feature]: Optional Contextual Data for Notes`** *(GitHub Issue #29)*
- [ ] **#31 — `[Feature]: Print Feature for Existing Notes`** *(GitHub Issue #31)*
- [ ] **#32 — `[Feature]: TikTok-style vertical swipe feed within folders`** *(GitHub Issue #32)*
- [ ] **Export an entire folder as an `.md` file** *(mr. A Survey, Nov 18, 2026)*
  - **Scope:** Single-file Markdown export for backing up links/notes and syncing to desktop.
- [ ] **Add setting to disable Movies & TV (Hub features)** *(mr. A Survey, Nov 16, 2026)*
  - **Scope:** Preference toggle to hide the Media Hub bottom navigation tab, SideDock Hub shortcut, and related Movies & TV / Trakt settings for users who want a pure notes & links archive.

---

## Later — Backlog / Under Consideration

- Additional folder organization & desktop sync workflows based on user feedback.
