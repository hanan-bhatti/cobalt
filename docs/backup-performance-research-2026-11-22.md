# Backup performance investigation — 22 November 2026

Status: the measurements below describe the earlier release. Subsequent code changes are recorded at the end of this report. Those changes have received source review only, with execution deferred under the code-only instruction. The requested order is **fix unnecessary work first; parallelism is optional**.

## Evidence and scope

The installed emulator release is Cobalt 2.3.0, version code 20, installed on 22 November at 12:34:18 device time. Its APK SHA-256 is `d32c4b6e400bebe174b76a7087bfa6372a7d1fcdbd21b75fa48e1cbe7b8fffce`. It exactly matches `app/build/outputs/apk/release/app-release.apk`. Git HEAD is `c3f8bbb09b10660842e1c77e297e02c67771e874`, but the workspace has unrelated uncommitted changes; the APK hash identifies the tested binary more precisely than HEAD.

Raw evidence and disposable measurement tools are in `build/backup-validation/20261122-emulator/`. This ignored build directory includes the copied installed APK, the matching-release reflection harness, core results, database inventory, workflow progress and local SQL logs. SQL logs can include bound values and must stay local; the report should use normalized statement shapes and aggregates.

The original 21 November phone benchmark remains a different measurement: 261 real fixtures / 2 GiB, OPPO CPH2891, full encrypted SAF backup in 26 min 2 s with a substantial sampling gap. Emulator microbenchmarks are not a replacement for that result or proof of a five-minute complete-backup target.

## Completed repository measurements

These invoke the actual installed release's minified BackupRepository, encryption, compression, content-defined chunking and authenticated restore. They use a disposable, counted file backend with write + fsync + rename. They do not include SAF, source export, journal SQL, item receipts, checkpoint publication, history, UI, or cloud transport unless stated. Sources are deterministic, mostly incompressible synthetic byte streams, generated during timing. A separate source-generation baseline was not measured.

| Workload | Source bytes | Upload incl. immediate read-back | CPU during upload | Storage writes | Storage reads during upload | Storage write/sync time | Storage read time | Separate authenticated restore | Restore reads |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| 1,250 unique 1 KiB payloads | 1,280,000 | 3.648 s | 2.723 s | 1,250 | 1,250 | 2.638 s | 0.092 s | 0.265 s | 1,250 |
| Same, plus synthetic metadata file per payload | 1,280,000 payload bytes | 5.627 s | 4.392 s | 2,500 | 2,500 | 3.537 s | 0.201 s | 0.194 s | 1,250 |
| Eight 256 MiB payloads | 2,147,483,648 | 100.473 s | 93.066 s | 968 | 968 | 34.751 s | 2.891 s | 44.835 s | 968 |

The 2 GiB case wrote 2,147,512,688 encrypted bytes, a 29,040-byte overhead (30 bytes per stored chunk). Its upload source throughput was about 20.38 MiB/s, and authenticated restore to a discard sink about 45.68 MiB/s. Restore still decrypts and checks content, but does not fsync restored files or publish live items. Endpoint sampled PSS was 57,376 KiB; this is not peak PSS.

The metadata case uses `writePrivate()` on synthetic JSON, not a complete `writeRecord()` or checkpoint. It therefore omits the extra record-level read and HEAD/existence operation of a normal new receipt. Its byte totals are in `core-results.json`.

These results suggest that operation count matters for small objects. They do not quantify Nextcloud latency or prove that packing will produce a particular speedup. CPU time overlaps storage time and must not be added to wall time.

## Findings in Cobalt's owning source

1. **The item path is serial.** `BackupEngine.run()` exports an item, verifies it, writes its recovery record and reports progress before the next item. Chunk upload also serially writes and authenticates each chunk. This is confirmed behavior, not a measured attribution of all time to serialization.
2. **Small notes have separate objects and receipts.** A new tiny body normally needs an object PUT and read-back GET. A new recovery receipt uses HEAD, PUT, GET inside `writePrivate()`, then another GET via `readRecord()`. Ignoring setup, history, folders, collisions and checkpoint work, that is approximately six WebDAV calls per new one-body note. At 100 ms per request, 1,250 such notes could spend roughly 750 seconds in serialized round-trip latency alone. This is a model, not a cloud benchmark.
3. **Metadata is read back twice.** `writePrivate()` writes and authenticates/decompresses by calling `readPrivate()`. `writeRecord()` calls `readRecord()` afterward, which reads/authenticates/decompresses again. `writeCheckpoint()` has the same pattern through `readCheckpoint()`. The second call also performs valuable parse/equality validation; preserve that validation while reusing the first authenticated bytes.
4. **Progress persistence is synchronous.** `BackupService` persists progress when the processed item or boundary changes. `BackupSettingsStore.rememberProgress()` uses SharedPreferences `commit()`. This can add one synced preference-file replacement per completed item, alongside periodic progress persistence. Measure it separately from backup object writes before changing its cadence.
5. **The active capture already batches revision metadata.** `BackupJournal.entries()` uses one DAO query for captured revisions and one schema projection for that call. The separate `item(sequence)` helper has a per-item schema lookup, but it is not evidence that capture uses that helper. `pending()` still builds entries rather than doing only an aggregate query. The trace shows repeated history/root lookups; measure their callers and possible per-run reuse instead of proposing an already implemented batch fetch.
6. **Trigger installation repeats DDL.** `BackupJournal.install()` drops and recreates item triggers. A versioned, transactionally installed trigger definition could avoid redundant schema churn, but migrations must still update the trigger when the source schema changes.
7. **Several earlier fixes already exist.** SAF inventories are cached and updated after writes instead of relisting the directory per object. Chunk receipts already batch 32 SQLite inserts in a transaction. Compression probes already skip deflating incompressible large chunks. Large payloads already use larger bounded chunks. Run-scoped verification caches and a distinct unchanged shortcut already exist. Do not propose those as missing features.
8. **Current mutable state is not safe for naive parallel use.** Repository object and verification sets, provider directory/listing maps, receipt buffers, progress callbacks and WebDAV active-call accounting assume the current workflow. Adding coroutines around the existing loop is not a sound first fix.

## What established backup systems do

### Separate logical blocks from physical storage files

Restic stores multiple independently encrypted/authenticated blobs in immutable packs, with an authenticated index/header. Kopia similarly separates content-addressed blocks from physical packs and includes recoverable local indexes. Both reduce small-object overhead without making every logical file one large monolithic archive. Borg 1.x instead uses append-only transactional segments; its commit record distinguishes published from incomplete work. These are related patterns, not interchangeable on-disk formats.

For Cobalt, keep a note's content identity and history references independent from its physical container. Deduplicate at logical-block granularity. Pack only newly needed blocks. An edit to one note should not require uploading every unchanged note again. Do not implement batching as one repeatedly rewritten ZIP of the entire library.

Sources: [Restic repository design](https://restic.readthedocs.io/en/stable/100_references.html), [Kopia architecture](https://kopia.io/docs/advanced/architecture/), [Borg stable data structures](https://borgbackup.readthedocs.io/en/stable/internals/data-structures.html).

### Reduce transport requests before increasing concurrency

Nextcloud documents a multipart bulk upload endpoint specifically for small-file overhead. This could batch existing encrypted objects without changing Cobalt's repository format, if capability testing confirms support and its overwrite/failure semantics meet our needs. It remains provider-specific; generic WebDAV and SAF need their own path. A successful multipart HTTP response is not proof that every individual object succeeded. Parse each result and authenticate stored content according to the existing policy. MD5 required by that transport is not a replacement for AES-GCM authentication or the repository's SHA-256 checks.

Source: [Nextcloud file bulk upload](https://docs.nextcloud.com/server/stable/developer_manual/client_apis/WebDAV/bulkupload.html).

### Treat integrity checks and unchanged backups as different work

Unchanged-file caches and content indexes avoid unnecessary reads during incremental work. An integrity check still needs to inspect stored content under a clearly defined policy. Cobalt already distinguishes these modes. Optimize duplicate verification within an operation; never silently convert Check backup into an existence-only or ETag-only check.

Restic documents the cost of verification, compression and resource limits, including that excessive connection counts can reduce performance. Android documents SQLite query timing logs and the Perfetto database category. Detailed tracing itself adds overhead, so compare an ordinary run with a traced run.

Sources: [Restic tuning parameters](https://restic.readthedocs.io/en/stable/047_tuning_parameters.html), [Android SQLite performance guidance](https://developer.android.com/topic/performance/sqlite-performance-best-practices).

## Proposed work, in order

### 1. Establish complete accounting

Keep separate counters for source reads, backup writes, read-back verification, metadata reads/writes, provider calls, local progress persistence, SQL operations and restore writes. For each operation record count, bytes, total time, min/median/p95/max, failures and retries. Preserve phase timestamps so waiting and active work are distinguishable. Include original bytes, new unique bytes, encrypted bytes and retained repository size as separate numbers.

Capture database and WAL sizes, page count, freelist, table/index allocation, row counts, per-column logical byte totals and journal/receipt growth before and after. A column's byte sum is not its allocated SQLite disk space. A statement count is not a physical disk-read count; a SELECT may hit SQLite's cache and an UPDATE may invoke triggers. Distinguish SQLite API operation traces from logical statements, trigger work, transactions and physical I/O. Report unavailable counters explicitly.

### 2. Remove redundant work without changing repository format

- Return authenticated decoded bytes from the write/read-back helper and use them for record/checkpoint parsing and equality checks. Preserve one genuine stored-content read-back.
- Preserve the existing batched capture. Investigate aggregate pending counts and bounded per-run history/root lookup reuse. Benchmark the whole capture, not just faster isolated SQL.
- Install triggers using an explicit schema/version guard instead of repeated unconditional replacement.
- Coalesce noncritical UI progress saves, while keeping durable object/item receipts, cancellation state and final status reliable. Losing a display tick must not lose backup work.
- Attribute all checksum reads before changing verification. Retain full Check backup semantics.

Gate: same format remains readable; corruption, interrupted writes, duplicate publication and resume behavior remain covered. Compare first backup, unchanged backup and one-note edit on the same workload/backend.

### 3. Batch metadata and small content, still using one worker

First evaluate Nextcloud bulk upload as a transport optimization. Separately prototype portable immutable packs for SAF/generic WebDAV. Start experiments at 256 KiB, 1 MiB and 4 MiB with explicit count and memory bounds; these are candidate values, not selected defaults. Include metadata, because leaving 1,250 recovery files untouched can preserve much of the overhead.

Use authenticated entry IDs, offsets, sizes, limits and a recoverable pack-local index. Make the pack durable and verify its content before publishing receipts/index references. Publish checkpoints last. If a pack is lost before commit, retransmit that bounded pack; reuse committed verified packs. Preserve older repository readers where supported or introduce an explicit format capability/version with old-backup reads. Keep large media chunked separately. Account for compaction, single-note restore amplification, cloud Range support and providers that cannot seek; a phone must not load every pack into RAM just to restore one note.

Gate: one-note edits upload only the new logical blocks; single-item and full restore match hashes; interruption at each pack/index/checkpoint boundary is recoverable; old backups remain readable; malformed indexes cannot force unbounded allocation or out-of-range reads.

### 4. Re-evaluate chunking and compression only from measurements

Measure per-byte rolling hash, SHA-256, AES-GCM, compression probes, source tree traversal and buffer allocation. Compare compressible text and already compressed media separately. Avoid hashing boundaries for every byte before the minimum chunk size if an equivalent algorithm can be proven; changing boundary selection also changes deduplication behavior and requires explicit compatibility analysis. Do not attribute the entire non-storage remainder to encryption: the current synthetic source generator, JIT, GC and other repository work are included.

### 5. Optional bounded overlap

Only after the above, compare one worker against two for genuinely independent work. Separate CPU preparation from provider writes and use one owner for publication/receipts/progress. Add strict bounds for memory, staging disk and in-flight calls. Fall back on rate limiting, heat or memory pressure. Adopt this only if measured improvement justifies added complexity.

## Required comparison matrix

Run serial baseline and each proposed serial improvement on: 1,250 unique 1 KiB notes; 1,250 mixed 1–5 KiB notes; repeated identical bodies; history-heavy notes; mixed 2 GiB media/text; unchanged backup; one-note edit; interrupted/resumed transfer; full integrity check; selected-item and full restore. Measure raw file storage, real SAF, and a disposable WebDAV/Nextcloud repository separately. Run at least three ordinary repetitions per case and report median/range; use a separate traced run for attribution. Keep emulator and physical-phone results separate.

A successful 2 GiB synthetic repository test does not satisfy the complete 2 GiB workflow gate. Cloud performance remains unmeasured until a controlled disposable endpoint is exercised.


## Implementation update

The unreleased repository header and checkpoint format now use version 1. Production backup enables portable packing directly. Existing backups will be recreated as requested.

| Finding | Implemented change |
|---|---|
| One storage object per small note | Immutable compressed packs accept logical chunks up to 256 KiB. Pack bounds are 1 MiB locally and 4 MiB on WebDAV, with earlier flushes when metadata batches fill. |
| One receipt per item | Recovery records batch up to 64 items locally or 256 on WebDAV, bounded by 256 KiB of serialized records. Data is authenticated before the corresponding receipt batch is published. |
| Duplicate metadata reads | Record and checkpoint parsing reuse the authenticated bytes returned by the write helper. |
| Extra existence requests | Standalone recovery records attempt conditional creation directly. Collisions read and authenticate the existing record. Damaged records are repaired from the expected data. |
| Per-item preference commits | Progress persistence uses the periodic worker and durable state transitions. |
| Pending counts load complete records | A narrow query reads sequence and selection metadata from latest eligible revisions. Source invalidations coalesce through a conflated request channel. |
| Repeated history metadata queries | A bounded per-run history cache shares planning and export reads. |
| Repeated trigger replacement | Installation compares the current item-trigger SQL with the required definition before replacing it. |
| Repeated body/history exports | Authenticated payloads are indexed by content hash and reused. Missing or invalid candidates fall back to source export. Unchanged attachment fingerprints also permit reuse. |
| Repeated chunk compression | Known verified encodings can be reused. The chunk scanner skips bytes whose contribution has expired before the earliest permitted boundary. |
| Duplicate reads during integrity checks | An 8 MiB cache shares authenticated chunk and pack data within a check. The cache is cleared between checks, and complete payload hashes are still validated. |
| Cloud setup overhead | WebDAV uses a shared HTTP client and remembers directories established by successful reads/listings. Upload callbacks use larger buffers. |
| Misleading progress | Planning reads actual stored note byte lengths. Source callbacks update progress during large reads, with per-item bounds and a monotonic displayed floor across phases. Drafts are included in item planning. |
| Startup dilutes displayed speed | Rate measurement starts with transfer activity and resets after an idle window. |
| Incomplete repository size | Size accounting includes pack files, root files, and recovery-state metadata. |

Added or updated regression coverage addresses v1 format validation, packed recovery, chunk-boundary preservation, payload reuse and missing-copy fallback, compression-marker content, check-cache lifetime, and startup rate calculation. These tests have been authored but remain unrun. Source whitespace checks pass for the modified backup files.

### Remaining validation and costs

The original timing tables remain the latest measurements. No new APK, emulator run, cloud run, or benchmark was executed during the code-only work. The comparison matrix above remains required to quantify speed, restore correctness, memory use, and interruption recovery.

Tree-backed notes now traverse authenticated tree metadata and reuse backup references for unchanged leaf identities. New or split leaves read their bounded source payloads. Legacy notes without a pinned tree root continue through the streaming chunk scanner. Saved complete generations can also be reused by hash. Initial large-media backups still transfer their new content and perform authenticated read-back. Restoring a single packed note can require reading its containing pack. Batching also means an interrupted uncommitted batch may need to be processed again.

Provider-specific Nextcloud bulk upload, remote range reads, and parallel workers remain optional follow-up designs. This implementation uses portable packing and sequential publication. Tenfold speed and reliability improvements have not been measured.


### Tree-aware incremental export

Backup payload metadata now records each tree leaf identity beside its stored blob reference. The identity covers the source chunk digest, slice offset, and slice length. References are rebuilt from authenticated checkpoints and recovery receipts, so reuse survives repository-reader recreation. They are scoped to the destination repository.

The exporter uses the captured journal root for current note bodies and retained history. Tree traversal authenticates structural metadata and loads source bytes only for pieces without a reusable saved reference. Inserts and deletes preserve the identities of unaffected pieces. A split leaf may read its original backing payload again, bounded by the tree's 64 KiB chunks. Missing saved objects fall back to exporting the corresponding source piece.

The immutable root supplies the complete note hash when some pieces are reused. Full restore and Check reconstruct the complete content and validate that hash. The optimization still traverses tree metadata and does not promise work proportional only to the edit size. The first tree-aware backup needs source reads to establish its mappings.

A regression test now covers first export, an insertion that splits a leaf, reuse through a new repository instance, a bound on bytes consumed by the uploader, and complete restored-content equality. It is authored and unrun.
