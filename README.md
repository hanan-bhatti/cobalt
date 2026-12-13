<div align="center">

  <img src="assets/banner.png" alt="Cobalt Hero Banner" width="100%" />

  <br/><br/>

  <p align="center">
    <a href="https://github.com/hanan-bhatti/cobalt/releases/latest"><img src="https://img.shields.io/github/v/release/hanan-bhatti/cobalt?style=flat-square&color=00796B&label=Release" alt="Latest Release" /></a>
    <a href="https://f-droid.org/en/packages/com.hanan_bhatti.cobalt/"><img src="https://img.shields.io/badge/F--Droid-v2.4.0-1976D2?style=flat-square&logo=f-droid&logoColor=white" alt="F-Droid" /></a>
    <a href="https://github.com/hanan-bhatti/cobalt"><img src="https://img.shields.io/badge/Android-7.0%2B-3DDC84?style=flat-square&logo=android&logoColor=white" alt="Platform" /></a>
    <a href="https://github.com/hanan-bhatti/cobalt"><img src="https://img.shields.io/badge/Kotlin-2.4-7F52FF?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin" /></a>
    <a href="https://github.com/hanan-bhatti/cobalt"><img src="https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white" alt="Compose" /></a>
    <a href="https://github.com/hanan-bhatti/cobalt"><img src="https://img.shields.io/badge/AI-Bring%20Your%20Own%20Key-8E75C2?style=flat-square&logoColor=white" alt="Bring Your Own AI Key" /></a>
    <a href="LICENSE"><img src="https://img.shields.io/badge/License-AGPL%20v3.0-526070?style=flat-square&logo=gnu&logoColor=white" alt="License" /></a>
    <a href="https://github.com/hanan-bhatti/cobalt/stargazers"><img src="https://img.shields.io/github/stars/hanan-bhatti/cobalt?style=flat-square&color=FFB300&logo=github" alt="Stars" /></a>
  </p>

  <p align="center">
    <b>An offline-first personal archive and capture app for Android.</b><br/>
    Includes the floating <b>Cobalt SideDock</b>, AI Vision OCR, Markdown notes with @mentions, encrypted backups, and local-first privacy.
  </p>

  <p align="center">
    <a href="https://f-droid.org/en/packages/com.hanan_bhatti.cobalt/"><img src="https://img.shields.io/badge/Get%20it%20on-F--Droid-1976D2?style=for-the-badge&logo=f-droid&logoColor=white" height="38" alt="Get it on F-Droid" /></a>&nbsp;&nbsp;&nbsp;&nbsp;<a href="https://github.com/hanan-bhatti/cobalt/releases/latest"><img src="https://img.shields.io/badge/Download-GitHub%20APK-24292e?style=for-the-badge&logo=github&logoColor=white" height="38" alt="Download on GitHub" /></a>
  </p>

</div>

---

## 📖 Table of Contents

- [Overview](#-overview)
- [Cobalt distribution](#-cobalt-distribution)
- [Screenshots](#-screenshots)
- [Key Features](#-key-features)
  - [⚡ Cobalt SideDock](#-cobalt-sidedock-100-jetpack-compose)
  - [🔍 Screen OCR & Region Marking](#-screen-ocr--region-marking)
  - [🌐 Chrome Custom Tabs](#-chrome-custom-tabs-integration)
  - [🎙️ AI Voice Memos](#️-ai-voice-memos--markdown-transcription)
  - [🌍 Multi-Language & RTL](#-automatic-rtl--multi-language-support)
  - [🎨 Material 3 Expressive UI](#-material-3-expressive-design)
- [Tech Stack](#-tech-stack)
- [Permissions](#-permissions)
- [Building from Source](#-building-from-source)
- [Star History](#-star-history)
- [License](#-license)

---

## 🌟 Overview

**Cobalt** (`com.hanan_bhatti.cobalt`) is a local-first archive for notes, links, documents, images, videos, voice memos, and media lists.

Swipe from the screen edge to open the **Cobalt SideDock** without leaving your current app—jot down a quick note, take a screenshot or screen recording, capture a voice memo, run region OCR, or search your saved items.

---

## 📦 Cobalt distribution

Cobalt has one Android application, distributed through GitHub and F-Droid.
Notes are local. Optional integrations use your own credentials; see [NETWORK.md](NETWORK.md).

Use **Add → Import text** for Markdown, MDX, TXT and other supported text documents.
You can also send files to Cobalt through Android Share or Open with. MDX is stored
as inert text; it does not execute JavaScript. Large notes use the original detail
screen and a frameless scrolling capture body; native selection currently stays
within the focused text range.
Crash reports are saved locally and shared through an email chooser only on request.


## 📱 Screenshots

<p align="center">
  <img src="assets/screenshots/01-home.png" width="31%" alt="Mixed archive" />
  <img src="assets/screenshots/04-notes.png" width="31%" alt="Markdown notes" />
  <img src="assets/screenshots/07-folders.png" width="31%" alt="Colored folders" />
</p>

<p align="center">
  <img src="assets/screenshots/08-create-folder.png" width="31%" alt="Create a folder" />
  <img src="assets/screenshots/11-media-hub.png" width="31%" alt="Media Hub" />
  <img src="assets/screenshots/13-settings.png" width="31%" alt="Activity and settings" />
</p>

[Explore all 15 screenshots and the connected folder panorama](assets/screenshots/README.md).

---

## 🚀 Key Features

### ⚡ Cobalt SideDock (100% Jetpack Compose)
* **Decoupled Two-Window System**: The idle handle sits at the screen edge in a thin window (`thickness + 16dp`) using minimal resources when resting.
* **GPU-Transformed Transitions**: The dock expands and dismisses using `Modifier.graphicsLayer` transforms rather than resizing the window on every frame, with contrast-checked text over blur.
* **Inline Quick Note & Capture Tools**: Write quick Markdown notes, take screenshots, record your screen or voice, run OCR, or save links without opening the main app.
* **Live Recent Items**: Browse up to 15 recent items with two-line previews directly from the dock.
* **Gesture Controls**: Swipe inward to open, swipe toward the edge to dismiss, or long-press and drag to move the handle vertically.

### 🔍 Screen OCR & Region Marking
* **MediaProjection Screen Snapping**: Captures screen contents cleanly without capturing the capture UI.
* **Interactive Bounding Box**: Crop any region on screen to extract text with your chosen AI provider.
* **Link & Code Parsing**: Detects URLs and code snippets inside extracted text for quick folder sorting.

### 📝 Markdown Notes, Media & Backups
* **Markdown Editor & `@mentions`**: Continuous editing, `@mentions` with backlinks, tables, Find/Replace, recoverable drafts, saved version history, and 30-day Trash recovery.
* **Multi-Image Gallery, Photo Editor & Video Player**: Attach multiple images, edit photos in-app, and play videos in an in-app fullscreen player.
* **Encrypted Backups & Bookmark Transfer**: Export and restore encrypted backups locally or on Nextcloud, and import/export browser HTML bookmarks with folders.
* **Pocket Folio & Screening Widgets**: View recent saves and media picks directly from your home screen.

### 🌐 Chrome Custom Tabs Integration
* **In-App Web Browsing**: Saved links open in themed Chrome Custom Tabs, keeping your existing browser cookies and logins.
* **Bottom Action Bar**: One-tap system share and clipboard copy from the reading view.

### 🎙️ AI Voice Memos & Markdown Transcription
* **Live Waveform Recorder**: Records voice memos locally with a real-time waveform display.
* **Audio Transcription & Editor**: Optional AI speech-to-text with a full-body transcription editor.

### 🌍 Automatic RTL & Multi-Language Support
* **Bidirectional Layouts**: Detects Right-to-Left (RTL) scripts (Urdu, Arabic, Hebrew) and adjusts reading direction, margins, and typography in Markdown views and edit fields.

### 🎨 Lead, Stone & Cobalt + Material 3
* **Cobalt Palette & Kobold Mascot**: Custom Lead, Stone & Cobalt light and dark themes paired with Dynamic Material You accents on Android 12+.
* **Adaptive Surfaces**: Choose between Frosted and Liquid surface styles with device-aware blur and motion scaling.
* **Custom Themed Folders**: Organize items into color-coded folders with custom icons and multi-folder tagging.

---

## 🛠️ Tech Stack

Cobalt is built with modern, battle-tested Android architecture:

```mermaid
graph TD
    A["Jetpack Compose UI (100% Declarative)"] --> B["MVVM ViewModel (StateFlow)"]
    B --> C["CobaltRepository (Single Source of Truth)"]
    C --> D[("SQLite / Room Database (Local Cache)")]
    C --> E["AI Provider Clients (Retrofit / REST)"]
    A --> G["Cobalt SideDock (WindowManager + RenderThread GPU)"]
    A --> H["Media3 / ExoPlayer (Audio Waveforms)"]
```

* **UI Framework**: [Jetpack Compose](https://developer.android.com/jetpack/compose) with Material Design 3 Expressive
* **Language & Coroutines**: [Kotlin 2.4](https://kotlinlang.org/) + Coroutines & StateFlow
* **Database Engine**: [Android Room (SQLite)](https://developer.android.com/training/data-storage/room)
* **Blur & Surface Shaders**: [Haze 2.1.0](https://github.com/chrisbanes/haze)
* **Audio & Video Playback**: [AndroidX Media3 (ExoPlayer)](https://developer.android.com/media/media3)
* **Web Integration**: [AndroidX Browser (Chrome Custom Tabs)](https://developer.android.com/jetpack/androidx/releases/browser)
* **Widgets**: [Jetpack Glance](https://developer.android.com/jetpack/compose/glance)
* **Network & Serializer**: Retrofit 2 + Moshi Kotlin + OkHttp 4

---

## 🔒 Permissions

Cobalt uses only the permissions required to deliver its capture and background features:

| Permission | Type | Reason |
|---|---|---|
| `SYSTEM_ALERT_WINDOW` | Special | Renders the featherweight **Cobalt SideDock** handle over other applications. |
| `FOREGROUND_SERVICE` | Normal | Maintains active OCR region capture and audio transcription services. |
| `FOREGROUND_SERVICE_MEDIA_PROJECTION` | Foreground | Enables screen projection for region-based OCR screenshot selection. |
| `FOREGROUND_SERVICE_SPECIAL_USE` | Foreground | Keeps the Cobalt SideDock handle service responsive in background memory. |
| `RECORD_AUDIO` | Runtime | Captures voice memos for speech-to-text transcription. |
| `INTERNET` | Normal | Connects to your configured AI provider and fetches link preview metadata. |
| `ACCESS_NETWORK_STATE` | Normal | Checks network connectivity to optimize API requests and conserve battery. |
| `POST_NOTIFICATIONS` | Runtime | Displays ongoing status notifications for active screen capture and user-enabled reminders. |
| `RECEIVE_BOOT_COMPLETED` | Normal | Restores the SideDock handle and glance widget updates upon device reboot. |

---

## 🔨 Building from Source

### Prerequisites
* **Java Development Kit (JDK)**: Version 21
* **Android SDK**: Compile SDK `37` / Target SDK `37` (Supports Android 7.0+ API 24)

### 1. Clone Repository
```bash
git clone https://github.com/hanan-bhatti/cobalt.git
cd cobalt
```

### 2. Build Your Desired Flavor

Build the single application with `./gradlew assembleRelease`.
The APK is written to `app/build/outputs/apk/release/`.
Release signing remains configured by the existing environment variables.


## 📈 Star History

<div align="center">

<a href="https://www.star-history.com/?repos=hanan-bhatti%2Fcobalt&type=date&legend=top-left">
 <picture>
   <source media="(prefers-color-scheme: dark)" srcset="https://api.star-history.com/chart?repos=hanan-bhatti/cobalt&type=date&theme=dark&legend=top-left" />
   <source media="(prefers-color-scheme: light)" srcset="https://api.star-history.com/chart?repos=hanan-bhatti/cobalt&type=date&legend=top-left" />
   <img alt="Star History Chart" src="https://api.star-history.com/chart?repos=hanan-bhatti/cobalt&type=date&legend=top-left" width="100%" />
 </picture>
</a>

</div>

---

## 📄 License

Cobalt is free and open-source software released under the terms of the **[GNU Affero General Public License v3.0 (AGPL-3.0)](LICENSE)**.

```
Cobalt - A universal capture and personal knowledge archive
Copyright (C) 2026 Hanan Bhatti
```
