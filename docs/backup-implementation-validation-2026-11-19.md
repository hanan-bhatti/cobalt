# Backup and restore implementation

Branch: `feature/encrypted-backup-restore`. Implementation and targeted validation completed on 2026-11-20. Browser bookmark transfer is preserved.

## Delivered behavior

- A dedicated Backup & restore settings page with an overview card first, save locations next, backup options and advanced settings below, and a separate restore group. The overview shows library, selected and pending counts, progress, retry and an item-level attention report. Selection sheets show content and folder counts; restore review keeps its action reachable at large text sizes. Schedule and selection controls use pills, with a shared Material chip shape throughout Cobalt. Rounded cards and linear Iconsax icons follow the existing settings vocabulary.
- Device folders through Android’s persisted document-tree access; HTTPS Nextcloud Login Flow v2 and generic WebDAV app-password access. Multiple Nextcloud repository folders can be chosen for restore. No hosted storage service or Google account is required.
- Per-destination controls for content types, included/excluded folders, unfiled and archived content, attachments, saved Undo/Redo history, recoverable drafts, Trash and portable preference groups. Explicit exclusions win across multiple folder memberships.
- WorkManager scheduled complete backups while charging or above a user-selected battery threshold. Unique recent-change work is coalesced, retries on errors, and also runs while the app is active. Automatic backup can be paused. Unmetered-only cloud transfers are optional.
- Transactional database journal snapshots and shared-note root pins protect queued saved bodies through later edits, deletion and collection. A full backup acknowledges the journal only after publishing an authenticated checkpoint. Local attachments use versioned filenames to avoid overwriting pending revisions.
- Encrypted immutable content-defined chunks, roughly 256 KiB average and at most 1 MiB each. SHA-256 verifies chunks and full streams. Repository-keyed HMAC identifiers avoid exposing plaintext hashes. Compression precedes encryption. Every transferred object is read back; an existing damaged object can be repaired from its source.
- Individual authenticated recovery records can be restored before a complete scheduled backup exists. They follow the same selection policy. Drafts are staged locally before cloud IO and return as separate notes; section drafts preserve the edited section only. An active editor that cannot be leased must be closed or drafts excluded.
- Current and previous complete restore points share their content. Collection verifies remaining points and reads all known references before cleanup. Unused objects have a two-day grace period and a bounded deletion budget. Shared folders with multiple phone branches conservatively retain unused objects.
- AES-256-GCM, a fresh random nonce per encrypted file, authenticated repository/path identities, fixed bounded scrypt parameters (N=32768, r=8, p=3) for password wrapping. Exactly 64 random base64url characters form an independent recovery key. Passwords require 15–128 Unicode code points after NFC normalization, reject controls and common/repeating passwords, and use an offline SecLists blocklist with its MIT license.
- The phone remembers the repository key and destination credentials through the existing Android Keystore-backed credential store. Restore credentials are separate and temporary. Recovery keys/passwords are hidden from screenshots while their forms are open and are not saved in navigation state.
- Restore stages and verifies all selected data before adding live items, checks space, validates selected histories/preferences/learning, keeps differing existing items, remaps IDs, persists retry markers, restores empty folders and rebuilds note search prefixes. Publication is cancellable between complete items. Trash gets a fresh retention window. Credentials, API keys, URI grants, widget placements and provider sessions are excluded.

## Validation

All **53 host tests** and **22 emulator test executions** passed with the final validation build. The two deliberately force-stopped instrumentation phases are recorded separately; they are not included in the passing execution count. Release assembly, lint vital and R8 completed successfully. This is targeted implementation validation, not independent security review.

### Corrected failures and counts

- Expired share thumbnails and generated previews are no longer required backup assets. Original media is copied once. A missing body, original attachment or history produces an item-level issue while the remaining selected items continue. Verified older content can be retained and identified in the report. Available content remains restorable, the previous complete snapshot is retained, and failed saved revisions stay queued for retry.
- Library, type, folder, unfiled and archived counts exclude drafts and Trash. Those are separate choices. Journal revisions, removal records and file chunks are not additional library items; an item selected by several destinations is counted once in the overview. Transfer progress reports processed, saved and attention counts separately.
- Revoked access, disconnected folders and failed document-provider queries produce actionable errors rather than appearing to be an empty repository. Storage failures preserve the preceding valid restore point and allow retry.
- Document-tree storage reads directory metadata in one query instead of repeatedly querying each `DocumentFile`. The 500-file regression verifies listing sizes, timestamps and payloads with at most four document queries and two child-directory queries. Content authentication and readback verification remain in place.

### Completed checks

Evidence is saved under [build/backup-validation/20261120](../build/backup-validation/20261120/).

| Check | Result | Evidence |
|---|---|---|
| Host suites | 53 passed; zero failures, errors or skipped tests across eight suites | [host-results](../build/backup-validation/20261120/host-results/), [host-build.log](../build/backup-validation/20261120/host-build.log) |
| Device reliability and UI | 12 passed: seven reliability scenarios, one storage integration test and four UI tests | [device-reliability-ui.log](../build/backup-validation/20261120/device-reliability-ui.log) |
| Narrow layout and large text | Four additional UI executions passed at 320 dp and 200% text | [ui-320dp-200pct.log](../build/backup-validation/20261120/ui-320dp-200pct.log) |
| Lifecycle stages | Six passed: create 500, persisted grant, revoked grant, copying retry, publication retry and fresh restore | `lifecycle-create-500.log`, `lifecycle-persisted-grant.log`, `lifecycle-revoked-grant.log`, `lifecycle-retry_service.log`, `lifecycle-retry_manifest.log`, `lifecycle-fresh-restore-500.log` |
| Release packaging | Assembly, lint vital and R8 passed; APK Signature Scheme v2 verified | [release-build.log](../build/backup-validation/20261120/release-build.log), [artifact-verification.log](../build/backup-validation/20261120/artifact-verification.log) |

The requested failure scenarios were exercised as follows:

- **Missing files and continued backup:** an expired `share_media` thumbnail and an unavailable note body were tested together. Three available items were saved, one item was flagged, and progress finished at four processed out of four. A video with an unsupported preview still restored its original bytes and could be restored again without duplication.
- **Consistency during edits:** editing a saved note and collecting shared storage during backup preserved the pinned earlier title and exact Unicode body. The later revision remained pending.
- **Corruption:** damaged content and a torn checkpoint were detected; the older complete checkpoint stayed byte-for-byte unchanged and readable. A corrupted restore was rejected before changing existing items or folders. Retry repaired damaged objects from their sources.
- **Real process interruption:** the harness issued Android force-stop during production copying and again after staging a malformed checkpoint for publication. Both retries verified 500 items, no duplicate objects or live items, and zero pending changes. [Copying harness](../build/backup-validation/20261120/lifecycle-harness.log) and [publication harness](../build/backup-validation/20261120/lifecycle-manifest-harness.log) record the successful retries; `lifecycle-kill_service.log` and `lifecycle-kill_manifest.log` record the intentional process deaths.
- **Fresh-install recovery:** a new installation restored all 500 fixture items: 480 notes, 10 code items, three images, two videos, two recordings, two links and one Screening item. IDs, exact text, original media hashes, archive flags, folder memberships, three folders including an empty folder, note search and selected appearance preferences were verified. Repeating restore added zero items. Interrupted restore was also retried after reopening the database and skipped the eight already committed items.
- **Storage failure:** Android `ENOSPC` was injected at the object and checkpoint write boundaries after writing partial data. Both scenarios reported full storage, retained the prior valid snapshot and passed retry without growing duplicate objects. This verifies write-failure handling; it does not certify hardware power-loss durability.
- **Folder permissions:** the real persisted read/write grant survived an APK update and process restart. Revoking that grant produced an actionable error, retained the previous complete backup and pending edit, and preserved all 500 live fixture items.

Additional host coverage includes password/recovery unlock, nonce/AAD/tamper checks, password rules, deduplication and small edits, early recovery, selection policy changes, retention across phone branches, path/size bounds, keep-both restore, history root validation, portable settings and journal pins through deletion/GC. HTTPS WebDAV tests cover conditional creation, redirects, server errors, bounded listings and XML entity rejection.

The final device checks targeted only `emulator-5554` using the disposable package `com.hanan_bhatti.cobalt.debug.backupvalidation`. The physical phone was untouched. The ordinary debug library retained all **517 items**: its before/after fingerprint of IDs, types and body hashes matched exactly, and SQLite `integrity_check` returned `ok`. Evidence: [before fingerprint](../build/backup-validation/20261119/ordinary-debug-before/fingerprint.json), [after fingerprint](../build/backup-validation/20261120/ordinary-debug-after/fingerprint.json) and the machine-readable [validation-summary.json](../build/backup-validation/20261120/validation-summary.json).

Rendered light/dark, progress, partial-backup, selection, schedule and restore screens are in [ui-phone](../build/backup-validation/20261120/ui-phone/) and [ui-320dp-200pct](../build/backup-validation/20261120/ui-320dp-200pct/). Emulator display settings were restored to 1344 × 2992, density 480 and font scale 1.0 after validation.

### Release artifact

[Cobalt-backup-release.apk](../build/backup-validation/20261120/Cobalt-backup-release.apk)

- Package: `com.hanan_bhatti.cobalt`
- Version: `2.3.0` (version code `20`)
- Size: `10,135,148` bytes
- SHA-256: `d3e4ea9bbdd71e464b4980fbdd389330cc2c1d0c6cbcbcd360aa66677050b177`
- APK Signature Scheme v2 verified.

No commit or push was made. Existing unrelated workspace changes were preserved.

## Practical limits

This is an application-specific versioned format, not a ZIP archive or browser bookmarks file. Manifests are bounded to 16 MiB, snapshots to 50,000 records and individual streamed objects to 100,000 chunks. Cloud directory listings are bounded. All bounds fail explicitly rather than accepting truncated data.

Android and OEM battery restrictions can delay jobs; they cannot guarantee a deadline. A queued copy on a lost phone is not recoverable remotely. Files in a folder on that same phone are not protection against device loss. Document providers and real Nextcloud server variants need provider-specific validation. Cross-device backup discovery is supported; automatic library merging/sync is not.

Previously saved snapshots may contain content later excluded by the user. Disconnecting a destination keeps its files; erasing those existing copies is a separate storage action. This implementation does not yet provide in-place password/recovery-key rotation. Recovery unlock and restoring remembered automatic access are available. Loss of both secrets cannot be repaired by Cobalt.

Power-loss/storage-controller durability, independent cryptographic review, and sustained real-cloud/OEM scheduling are not certified by the automated tests. These limitations must remain visible in release review.
