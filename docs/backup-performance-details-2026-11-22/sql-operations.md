# SQL operation ledger — traced full backup

Installed release, 505 selected items. This lists SQLiteConnection API operations, including prepares. Durations below one millisecond are logged as 0 ms. These are not physical storage read/write counts. SQL string literals and bound argument values are omitted. Trigger instructions are not individually traced by this API log.

## 1. cobalt_db — prepare

Count: 1622; total: 81 ms; min/median/p95/max: 0/0.0/0/4 ms; rounded-zero durations: 1546.

```sql
SELECT owner,hash,root,bytes,preview,created,staged FROM note_roots WHERE owner=? AND hash=?
```

## 2. cobalt_db — executeForCursorWindow

Count: 1622; total: 1214 ms; min/median/p95/max: 0/0.0/2/64 ms; rounded-zero durations: 898.

```sql
SELECT owner,hash,root,bytes,preview,created,staged FROM note_roots WHERE owner=? AND hash=?
```

## 3. cobalt_db — execute

Count: 965; total: 515 ms; min/median/p95/max: 0/0/1/37 ms; rounded-zero durations: 721.

```sql
COMMIT;
```

## 4. cobalt_db — prepare

Count: 721; total: 60 ms; min/median/p95/max: 0/0/1/11 ms; rounded-zero durations: 674.

```sql
SELECT id,`left`,`right`,chunk,`offset`,length,bytes,height,digest FROM note_nodes WHERE id=?
```

## 5. cobalt_db — executeForCursorWindow

Count: 721; total: 293 ms; min/median/p95/max: 0/0/2/13 ms; rounded-zero durations: 526.

```sql
SELECT id,`left`,`right`,chunk,`offset`,length,bytes,height,digest FROM note_nodes WHERE id=?
```

## 6. cobalt_db — prepare

Count: 667; total: 21 ms; min/median/p95/max: 0/0/0/2 ms; rounded-zero durations: 647.

```sql
SELECT digest FROM note_chunks WHERE id=?
```

## 7. cobalt_db — executeForCursorWindow

Count: 667; total: 325 ms; min/median/p95/max: 0/0/1/25 ms; rounded-zero durations: 450.

```sql
SELECT digest FROM note_chunks WHERE id=?
```

## 8. cobalt_db — prepare

Count: 646; total: 30 ms; min/median/p95/max: 0/0.0/0/2 ms; rounded-zero durations: 617.

```sql
SELECT historyState FROM backup_item_versions WHERE sequence=?
```

## 9. cobalt_db — executeForCursorWindow

Count: 646; total: 454 ms; min/median/p95/max: 0/0.0/2/51 ms; rounded-zero durations: 380.

```sql
SELECT historyState FROM backup_item_versions WHERE sequence=?
```

## 10. cobalt_db — execute

Count: 626; total: 394 ms; min/median/p95/max: 0/0.0/2/23 ms; rounded-zero durations: 375.

```sql
BEGIN IMMEDIATE;
```

## 11. cobalt_db — executeForLastInsertedRowId

Count: 378; total: 99 ms; min/median/p95/max: 0/0.0/1/4 ms; rounded-zero durations: 292.

```sql
INSERT OR REPLACE INTO backup_verified_chunks(destination,id,hash,bytes,packed,proof) VALUES(?,?,?,?,?,?)
```

## 12. cobalt_db — execute

Count: 339; total: 135 ms; min/median/p95/max: 0/0/1/9 ms; rounded-zero durations: 231.

```sql
BEGIN EXCLUSIVE;
```

## 13. cobalt_db — prepare

Count: 332; total: 2 ms; min/median/p95/max: 0/0.0/0/1 ms; rounded-zero durations: 330.

```sql
SELECT length(data) FROM note_chunks WHERE id=?
```

## 14. cobalt_db — executeForCursorWindow

Count: 332; total: 97 ms; min/median/p95/max: 0/0.0/1/9 ms; rounded-zero durations: 263.

```sql
SELECT length(data) FROM note_chunks WHERE id=?
```

## 15. cobalt_db — prepare

Count: 332; total: 19 ms; min/median/p95/max: 0/0.0/0/5 ms; rounded-zero durations: 319.

```sql
SELECT digest,data FROM note_chunks WHERE id=?
```

## 16. cobalt_db — executeForCursorWindow

Count: 332; total: 265 ms; min/median/p95/max: 0/0.0/2/32 ms; rounded-zero durations: 178.

```sql
SELECT digest,data FROM note_chunks WHERE id=?
```

## 17. cobalt_db — prepare

Count: 325; total: 11 ms; min/median/p95/max: 0/0/0/3 ms; rounded-zero durations: 317.

```sql
UPDATE saved_items SET bodyMissing = ? WHERE id = ? AND bodyMissing != ?
```

## 18. cobalt_db — execute

Count: 325; total: 110 ms; min/median/p95/max: 0/0/1/14 ms; rounded-zero durations: 234.

```sql
UPDATE saved_items SET bodyMissing = ? WHERE id = ? AND bodyMissing != ?
```

## 19. cobalt_db — prepare

Count: 325; total: 32 ms; min/median/p95/max: 0/0/1/4 ms; rounded-zero durations: 296.

```sql
PRAGMA synchronous=EXTRA
```

## 20. cobalt_db — executeForChangedRowCount

Count: 325; total: 75 ms; min/median/p95/max: 0/0/1/7 ms; rounded-zero durations: 271.

```sql
PRAGMA synchronous=EXTRA
```

## 21. cobalt_db — prepare

Count: 325; total: 32 ms; min/median/p95/max: 0/0/1/2 ms; rounded-zero durations: 294.

```sql
PRAGMA synchronous
```

## 22. cobalt_db — executeForCursorWindow

Count: 325; total: 57 ms; min/median/p95/max: 0/0/1/7 ms; rounded-zero durations: 279.

```sql
PRAGMA synchronous
```

## 23. cobalt_db — prepare

Count: 325; total: 10 ms; min/median/p95/max: 0/0/0/2 ms; rounded-zero durations: 318.

```sql
UPDATE note_roots SET staged=0 WHERE owner=? AND hash=?
```

## 24. cobalt_db — executeForChangedRowCount

Count: 325; total: 117 ms; min/median/p95/max: 0/0/1/25 ms; rounded-zero durations: 246.

```sql
UPDATE note_roots SET staged=0 WHERE owner=? AND hash=?
```

## 25. cobalt_db — prepare

Count: 301; total: 32 ms; min/median/p95/max: 0/0/0/25 ms; rounded-zero durations: 293.

```sql
SELECT * FROM room_table_modification_log WHERE invalidated = 1
```

## 26. cobalt_db — executeForCursorWindow

Count: 301; total: 99 ms; min/median/p95/max: 0/0/1/18 ms; rounded-zero durations: 250.

```sql
SELECT * FROM room_table_modification_log WHERE invalidated = 1
```

## 27. cobalt_db — prepare

Count: 12; total: 1 ms; min/median/p95/max: 0/0.0/1/1 ms; rounded-zero durations: 11.

```sql
INSERT OR REPLACE INTO backup_verified_chunks(destination,id,hash,bytes,packed,proof) VALUES(?,?,?,?,?,?)
```

## 28. androidx.work.workdb — execute

Count: 10; total: 12 ms; min/median/p95/max: 0/1.0/7/7 ms; rounded-zero durations: 4.

```sql
BEGIN IMMEDIATE;
```

## 29. androidx.work.workdb — execute

Count: 10; total: 9 ms; min/median/p95/max: 0/0.5/5/5 ms; rounded-zero durations: 5.

```sql
COMMIT;
```

## 30. androidx.work.workdb — prepare

Count: 4; total: 0 ms; min/median/p95/max: 0/0.0/0/0 ms; rounded-zero durations: 4.

```sql
SELECT * FROM room_table_modification_log WHERE invalidated = 1
```

## 31. androidx.work.workdb — executeForCursorWindow

Count: 4; total: 0 ms; min/median/p95/max: 0/0.0/0/0 ms; rounded-zero durations: 4.

```sql
SELECT * FROM room_table_modification_log WHERE invalidated = 1
```

## 32. cobalt_db — prepare

Count: 3; total: 0 ms; min/median/p95/max: 0/0/0/0 ms; rounded-zero durations: 3.

```sql
SELECT 1 FROM sqlite_master WHERE type=? AND name=?
```

## 33. cobalt_db — executeForCursorWindow

Count: 3; total: 2 ms; min/median/p95/max: 0/1/1/1 ms; rounded-zero durations: 1.

```sql
SELECT 1 FROM sqlite_master WHERE type=? AND name=?
```

## 34. cobalt_db — prepare

Count: 3; total: 0 ms; min/median/p95/max: 0/0/0/0 ms; rounded-zero durations: 3.

```sql
PRAGMA table_info(saved_items)
```

## 35. cobalt_db — executeForCursorWindow

Count: 3; total: 2 ms; min/median/p95/max: 0/1/1/1 ms; rounded-zero durations: 1.

```sql
PRAGMA table_info(saved_items)
```

## 36. androidx.work.workdb — executeForChangedRowCount

Count: 2; total: 5 ms; min/median/p95/max: 0/2.5/5/5 ms; rounded-zero durations: 1.

```sql
DELETE FROM SystemIdInfo where work_spec_id=?
```

## 37. androidx.work.workdb — prepare

Count: 2; total: 0 ms; min/median/p95/max: 0/0.0/0/0 ms; rounded-zero durations: 2.

```sql
SELECT * FROM workspec WHERE state=0 AND schedule_requested_at=-1 AND LENGTH(content_uri_triggers)<>0 ORDER BY last_enqueue_time
```

## 38. androidx.work.workdb — executeForCursorWindow

Count: 2; total: 2 ms; min/median/p95/max: 0/1.0/2/2 ms; rounded-zero durations: 1.

```sql
SELECT * FROM workspec WHERE state=0 AND schedule_requested_at=-1 AND LENGTH(content_uri_triggers)<>0 ORDER BY last_enqueue_time
```

## 39. androidx.work.workdb — prepare

Count: 2; total: 0 ms; min/median/p95/max: 0/0.0/0/0 ms; rounded-zero durations: 2.

```sql
SELECT * FROM workspec WHERE state=0 AND schedule_requested_at=-1 ORDER BY last_enqueue_time LIMIT (SELECT MAX(?-COUNT(*), 0) FROM workspec WHERE schedule_requested_at<>-1 AND LENGTH(content_uri_triggers)=0 AND state NOT IN (2, 3, 5))
```

## 40. androidx.work.workdb — executeForCursorWindow

Count: 2; total: 0 ms; min/median/p95/max: 0/0.0/0/0 ms; rounded-zero durations: 2.

```sql
SELECT * FROM workspec WHERE state=0 AND schedule_requested_at=-1 ORDER BY last_enqueue_time LIMIT (SELECT MAX(?-COUNT(*), 0) FROM workspec WHERE schedule_requested_at<>-1 AND LENGTH(content_uri_triggers)=0 AND state NOT IN (2, 3, 5))
```

## 41. androidx.work.workdb — prepare

Count: 2; total: 0 ms; min/median/p95/max: 0/0.0/0/0 ms; rounded-zero durations: 2.

```sql
SELECT * FROM workspec WHERE state=0 ORDER BY last_enqueue_time LIMIT ?
```

## 42. androidx.work.workdb — executeForCursorWindow

Count: 2; total: 4 ms; min/median/p95/max: 2/2.0/2/2 ms; rounded-zero durations: 0.

```sql
SELECT * FROM workspec WHERE state=0 ORDER BY last_enqueue_time LIMIT ?
```

## 43. cobalt_db — prepare

Count: 2; total: 1 ms; min/median/p95/max: 0/0.5/1/1 ms; rounded-zero durations: 1.

```sql
SELECT id, content AS path, thumbnailPath, isDeleted, type FROM saved_items WHERE upper(type) IN (?, ?, ?, ?, ?)
```

## 44. cobalt_db — executeForCursorWindow

Count: 2; total: 4 ms; min/median/p95/max: 1/2.0/3/3 ms; rounded-zero durations: 0.

```sql
SELECT id, content AS path, thumbnailPath, isDeleted, type FROM saved_items WHERE upper(type) IN (?, ?, ?, ?, ?)
```

## 45. cobalt_db — prepare

Count: 2; total: 0 ms; min/median/p95/max: 0/0.0/0/0 ms; rounded-zero durations: 2.

```sql
SELECT content,thumbnailPath FROM backup_item_versions WHERE upper(type) IN (?,?,?)
```

## 46. cobalt_db — executeForCursorWindow

Count: 2; total: 3 ms; min/median/p95/max: 1/1.5/2/2 ms; rounded-zero durations: 0.

```sql
SELECT content,thumbnailPath FROM backup_item_versions WHERE upper(type) IN (?,?,?)
```

## 47. cobalt_db — prepare

Count: 2; total: 0 ms; min/median/p95/max: 0/0.0/0/0 ms; rounded-zero durations: 2.

```sql
SELECT COALESCE(max(sequence),0) FROM backup_events
```

## 48. cobalt_db — executeForCursorWindow

Count: 2; total: 0 ms; min/median/p95/max: 0/0.0/0/0 ms; rounded-zero durations: 2.

```sql
SELECT COALESCE(max(sequence),0) FROM backup_events
```

## 49. cobalt_db — prepare

Count: 2; total: 0 ms; min/median/p95/max: 0/0.0/0/0 ms; rounded-zero durations: 2.

```sql
SELECT sequence FROM backup_events WHERE kind=? AND operation=? AND sequence<=?
```

## 50. cobalt_db — executeForCursorWindow

Count: 2; total: 1 ms; min/median/p95/max: 0/0.5/1/1 ms; rounded-zero durations: 1.

```sql
SELECT sequence FROM backup_events WHERE kind=? AND operation=? AND sequence<=?
```

## 51. cobalt_db — prepare

Count: 2; total: 0 ms; min/median/p95/max: 0/0.0/0/0 ms; rounded-zero durations: 2.

```sql
SELECT id,max(sequence) FROM backup_item_versions WHERE sequence<=? GROUP BY id
```

## 52. cobalt_db — executeForCursorWindow

Count: 2; total: 1 ms; min/median/p95/max: 0/0.5/1/1 ms; rounded-zero durations: 1.

```sql
SELECT id,max(sequence) FROM backup_item_versions WHERE sequence<=? GROUP BY id
```

## 53. cobalt_db — prepare

Count: 2; total: 1 ms; min/median/p95/max: 0/0.5/1/1 ms; rounded-zero durations: 1.

```sql
SELECT `id`,`type`,`title`,CASE WHEN upper(type) IN (?,?) THEN ? ELSE content END AS content,`timestamp`,`foldersJson`,`extractedText`,`thumbnailPath`,`orderIndex`,`isSynced`,`linkTitle`,`linkDescription`,`linkImage`,`isBackedUp`,`sizeBytes`,`isPendingBackup`,`isUnavailable`,`mediaType`,`watchStatus`,`genresJson`,`watchProvidersJson`,`trailerUrl`,`backdropUrl`,`releaseYear`,`rating`,`runtime`,`tagline`,`budget`,`revenue`,`status`,`productionCompaniesJson`,`isArchived`,`updatedAt`,`isDeleted`,`traktId`,`tmdbId`,`imdbId`,`userRating`,`lastWatchedAt`,`showProgressJson`,`bodyLocation`,`contentHash`,`byteLength`,`formatVersion`,`preview`,`bodyMissing`,`inWatchlist`,`mediaFactsJson`,`watchStatusOverride` FROM backup_item_versions WHERE sequence IN (SELECT max(sequence) FROM backup_item_versions WHERE sequence<=? GROUP BY id) ORDER BY sequence
```

## 54. cobalt_db — executeForCursorWindow

Count: 2; total: 9 ms; min/median/p95/max: 4/4.5/5/5 ms; rounded-zero durations: 0.

```sql
SELECT `id`,`type`,`title`,CASE WHEN upper(type) IN (?,?) THEN ? ELSE content END AS content,`timestamp`,`foldersJson`,`extractedText`,`thumbnailPath`,`orderIndex`,`isSynced`,`linkTitle`,`linkDescription`,`linkImage`,`isBackedUp`,`sizeBytes`,`isPendingBackup`,`isUnavailable`,`mediaType`,`watchStatus`,`genresJson`,`watchProvidersJson`,`trailerUrl`,`backdropUrl`,`releaseYear`,`rating`,`runtime`,`tagline`,`budget`,`revenue`,`status`,`productionCompaniesJson`,`isArchived`,`updatedAt`,`isDeleted`,`traktId`,`tmdbId`,`imdbId`,`userRating`,`lastWatchedAt`,`showProgressJson`,`bodyLocation`,`contentHash`,`byteLength`,`formatVersion`,`preview`,`bodyMissing`,`inWatchlist`,`mediaFactsJson`,`watchStatusOverride` FROM backup_item_versions WHERE sequence IN (SELECT max(sequence) FROM backup_item_versions WHERE sequence<=? GROUP BY id) ORDER BY sequence
```

## 55. androidx.work.workdb — prepare

Count: 1; total: 0 ms; min/median/p95/max: 0/0/0/0 ms; rounded-zero durations: 1.

```sql
SELECT DISTINCT tag FROM worktag WHERE work_spec_id=?
```

## 56. androidx.work.workdb — executeForCursorWindow

Count: 1; total: 0 ms; min/median/p95/max: 0/0/0/0 ms; rounded-zero durations: 1.

```sql
SELECT DISTINCT tag FROM worktag WHERE work_spec_id=?
```

## 57. androidx.work.workdb — prepare

Count: 1; total: 0 ms; min/median/p95/max: 0/0/0/0 ms; rounded-zero durations: 1.

```sql
SELECT * FROM workspec WHERE id=?
```

## 58. androidx.work.workdb — executeForCursorWindow

Count: 1; total: 0 ms; min/median/p95/max: 0/0/0/0 ms; rounded-zero durations: 1.

```sql
SELECT * FROM workspec WHERE id=?
```

## 59. androidx.work.workdb — prepare

Count: 1; total: 0 ms; min/median/p95/max: 0/0/0/0 ms; rounded-zero durations: 1.

```sql
DELETE FROM SystemIdInfo where work_spec_id=?
```

## 60. cobalt_db — prepare

Count: 1; total: 0 ms; min/median/p95/max: 0/0/0/0 ms; rounded-zero durations: 1.

```sql
SELECT p.* FROM link_preview_queue p INNER JOIN saved_items s ON s.id = p.itemId WHERE p.pending = 1 AND s.isDeleted = 0 AND s.content = p.url AND upper(s.type) = ? ORDER BY p.attempts, p.itemId LIMIT ?
```

## 61. cobalt_db — executeForCursorWindow

Count: 1; total: 0 ms; min/median/p95/max: 0/0/0/0 ms; rounded-zero durations: 1.

```sql
SELECT p.* FROM link_preview_queue p INNER JOIN saved_items s ON s.id = p.itemId WHERE p.pending = 1 AND s.isDeleted = 0 AND s.content = p.url AND upper(s.type) = ? ORDER BY p.attempts, p.itemId LIMIT ?
```

## 62. androidx.work.workdb — prepare

Count: 1; total: 0 ms; min/median/p95/max: 0/0/0/0 ms; rounded-zero durations: 1.

```sql
SELECT state FROM workspec WHERE id=?
```

## 63. androidx.work.workdb — executeForCursorWindow

Count: 1; total: 0 ms; min/median/p95/max: 0/0/0/0 ms; rounded-zero durations: 1.

```sql
SELECT state FROM workspec WHERE id=?
```

## 64. androidx.work.workdb — executeForChangedRowCount

Count: 1; total: 0 ms; min/median/p95/max: 0/0/0/0 ms; rounded-zero durations: 1.

```sql
DELETE from WorkProgress where work_spec_id=?
```

## 65. androidx.work.workdb — executeForChangedRowCount

Count: 1; total: 0 ms; min/median/p95/max: 0/0/0/0 ms; rounded-zero durations: 1.

```sql
UPDATE workspec SET state=? WHERE id=?
```

## 66. androidx.work.workdb — executeForChangedRowCount

Count: 1; total: 2 ms; min/median/p95/max: 2/2/2/2 ms; rounded-zero durations: 0.

```sql
UPDATE workspec SET output=? WHERE id=?
```

## 67. androidx.work.workdb — prepare

Count: 1; total: 0 ms; min/median/p95/max: 0/0/0/0 ms; rounded-zero durations: 1.

```sql
SELECT work_spec_id FROM dependency WHERE prerequisite_id=?
```

## 68. androidx.work.workdb — executeForCursorWindow

Count: 1; total: 0 ms; min/median/p95/max: 0/0/0/0 ms; rounded-zero durations: 1.

```sql
SELECT work_spec_id FROM dependency WHERE prerequisite_id=?
```

## 69. androidx.work.workdb — prepare

Count: 1; total: 0 ms; min/median/p95/max: 0/0/0/0 ms; rounded-zero durations: 1.

```sql
UPDATE room_table_modification_log SET invalidated = 0 WHERE invalidated = 1
```

## 70. androidx.work.workdb — execute

Count: 1; total: 0 ms; min/median/p95/max: 0/0/0/0 ms; rounded-zero durations: 1.

```sql
UPDATE room_table_modification_log SET invalidated = 0 WHERE invalidated = 1
```

## 71. androidx.work.workdb — prepare

Count: 1; total: 0 ms; min/median/p95/max: 0/0/0/0 ms; rounded-zero durations: 1.

```sql
SELECT COUNT(*) > 0 FROM workspec WHERE state NOT IN (2, 3, 5) LIMIT 1
```

## 72. androidx.work.workdb — executeForCursorWindow

Count: 1; total: 1 ms; min/median/p95/max: 1/1/1/1 ms; rounded-zero durations: 0.

```sql
SELECT COUNT(*) > 0 FROM workspec WHERE state NOT IN (2, 3, 5) LIMIT 1
```

## 73. cobalt_db — prepare

Count: 1; total: 1 ms; min/median/p95/max: 1/1/1/1 ms; rounded-zero durations: 0.

```sql
CREATE TABLE IF NOT EXISTS backup_verified_chunks (destination TEXT NOT NULL, id TEXT NOT NULL, hash TEXT NOT NULL, bytes INTEGER NOT NULL, packed INTEGER NOT NULL, proof TEXT NOT NULL, PRIMARY KEY(destination,id))
```

## 74. cobalt_db — executeForChangedRowCount

Count: 1; total: 21 ms; min/median/p95/max: 21/21/21/21 ms; rounded-zero durations: 0.

```sql
CREATE TABLE IF NOT EXISTS backup_verified_chunks (destination TEXT NOT NULL, id TEXT NOT NULL, hash TEXT NOT NULL, bytes INTEGER NOT NULL, packed INTEGER NOT NULL, proof TEXT NOT NULL, PRIMARY KEY(destination,id))
```

## 75. cobalt_db — prepare

Count: 1; total: 1 ms; min/median/p95/max: 1/1/1/1 ms; rounded-zero durations: 0.

```sql
SELECT id FROM saved_items WHERE isDeleted = 1
```

## 76. cobalt_db — executeForCursorWindow

Count: 1; total: 2 ms; min/median/p95/max: 2/2/2/2 ms; rounded-zero durations: 0.

```sql
SELECT id FROM saved_items WHERE isDeleted = 1
```

## 77. cobalt_db — prepare

Count: 1; total: 0 ms; min/median/p95/max: 0/0/0/0 ms; rounded-zero durations: 1.

```sql
SELECT itemId FROM trash_entries
```

## 78. cobalt_db — executeForCursorWindow

Count: 1; total: 1 ms; min/median/p95/max: 1/1/1/1 ms; rounded-zero durations: 0.

```sql
SELECT itemId FROM trash_entries
```

## 79. cobalt_db — prepare

Count: 1; total: 0 ms; min/median/p95/max: 0/0/0/0 ms; rounded-zero durations: 1.

```sql
SELECT id, bodyLocation, contentHash, CASE WHEN bodyLocation = ? THEN byteLength ELSE length(CAST(content AS BLOB)) END AS byteLength, preview, formatVersion, updatedAt FROM saved_items WHERE upper(type) NOT IN (?, ?, ?, ?, ?) ORDER BY timestamp
```

## 80. cobalt_db — executeForCursorWindow

Count: 1; total: 6 ms; min/median/p95/max: 6/6/6/6 ms; rounded-zero durations: 0.

```sql
SELECT id, bodyLocation, contentHash, CASE WHEN bodyLocation = ? THEN byteLength ELSE length(CAST(content AS BLOB)) END AS byteLength, preview, formatVersion, updatedAt FROM saved_items WHERE upper(type) NOT IN (?, ?, ?, ?, ?) ORDER BY timestamp
```

## 81. cobalt_db — prepare

Count: 1; total: 0 ms; min/median/p95/max: 0/0/0/0 ms; rounded-zero durations: 1.

```sql
SELECT owner,hash,root,bytes,preview,created,staged FROM note_roots
```

## 82. cobalt_db — executeForCursorWindow

Count: 1; total: 5 ms; min/median/p95/max: 5/5/5/5 ms; rounded-zero durations: 0.

```sql
SELECT owner,hash,root,bytes,preview,created,staged FROM note_roots
```

## 83. cobalt_db — prepare

Count: 1; total: 0 ms; min/median/p95/max: 0/0/0/0 ms; rounded-zero durations: 1.

```sql
SELECT state FROM note_history_state
```

## 84. cobalt_db — executeForCursorWindow

Count: 1; total: 1 ms; min/median/p95/max: 1/1/1/1 ms; rounded-zero durations: 0.

```sql
SELECT state FROM note_history_state
```

## 85. cobalt_db — prepare

Count: 1; total: 0 ms; min/median/p95/max: 0/0/0/0 ms; rounded-zero durations: 1.

```sql
SELECT DISTINCT contentHash FROM backup_item_versions WHERE contentHash IS NOT NULL
```

## 86. cobalt_db — executeForCursorWindow

Count: 1; total: 3 ms; min/median/p95/max: 3/3/3/3 ms; rounded-zero durations: 0.

```sql
SELECT DISTINCT contentHash FROM backup_item_versions WHERE contentHash IS NOT NULL
```

## 87. cobalt_db — prepare

Count: 1; total: 0 ms; min/median/p95/max: 0/0/0/0 ms; rounded-zero durations: 1.

```sql
PRAGMA freelist_count
```

## 88. cobalt_db — executeForCursorWindow

Count: 1; total: 1 ms; min/median/p95/max: 1/1/1/1 ms; rounded-zero durations: 0.

```sql
PRAGMA freelist_count
```

## 89. cobalt_db — prepare

Count: 1; total: 0 ms; min/median/p95/max: 0/0/0/0 ms; rounded-zero durations: 1.

```sql
PRAGMA page_size
```

## 90. cobalt_db — executeForCursorWindow

Count: 1; total: 0 ms; min/median/p95/max: 0/0/0/0 ms; rounded-zero durations: 1.

```sql
PRAGMA page_size
```

## 91. cobalt_db — prepare

Count: 1; total: 0 ms; min/median/p95/max: 0/0/0/0 ms; rounded-zero durations: 1.

```sql
CREATE TABLE IF NOT EXISTS backup_runtime (id INTEGER PRIMARY KEY, enabled INTEGER NOT NULL)
```

## 92. cobalt_db — executeForChangedRowCount

Count: 1; total: 1 ms; min/median/p95/max: 1/1/1/1 ms; rounded-zero durations: 0.

```sql
CREATE TABLE IF NOT EXISTS backup_runtime (id INTEGER PRIMARY KEY, enabled INTEGER NOT NULL)
```

## 93. cobalt_db — prepare

Count: 1; total: 0 ms; min/median/p95/max: 0/0/0/0 ms; rounded-zero durations: 1.

```sql
INSERT OR IGNORE INTO backup_runtime VALUES(1,0)
```

## 94. cobalt_db — executeForChangedRowCount

Count: 1; total: 1 ms; min/median/p95/max: 1/1/1/1 ms; rounded-zero durations: 0.

```sql
INSERT OR IGNORE INTO backup_runtime VALUES(1,0)
```

## 95. cobalt_db — prepare

Count: 1; total: 0 ms; min/median/p95/max: 0/0/0/0 ms; rounded-zero durations: 1.

```sql
CREATE TABLE IF NOT EXISTS backup_events (sequence INTEGER PRIMARY KEY AUTOINCREMENT, kind TEXT NOT NULL, entityId TEXT NOT NULL)
```

## 96. cobalt_db — executeForChangedRowCount

Count: 1; total: 0 ms; min/median/p95/max: 0/0/0/0 ms; rounded-zero durations: 1.

```sql
CREATE TABLE IF NOT EXISTS backup_events (sequence INTEGER PRIMARY KEY AUTOINCREMENT, kind TEXT NOT NULL, entityId TEXT NOT NULL)
```

## 97. cobalt_db — prepare

Count: 1; total: 0 ms; min/median/p95/max: 0/0/0/0 ms; rounded-zero durations: 1.

```sql
PRAGMA table_info(backup_events)
```

## 98. cobalt_db — executeForCursorWindow

Count: 1; total: 1 ms; min/median/p95/max: 1/1/1/1 ms; rounded-zero durations: 0.

```sql
PRAGMA table_info(backup_events)
```

## 99. cobalt_db — prepare

Count: 1; total: 0 ms; min/median/p95/max: 0/0/0/0 ms; rounded-zero durations: 1.

```sql
CREATE INDEX IF NOT EXISTS backup_events_entity ON backup_events(kind,entityId,sequence)
```

## 100. cobalt_db — executeForChangedRowCount

Count: 1; total: 1 ms; min/median/p95/max: 1/1/1/1 ms; rounded-zero durations: 0.

```sql
CREATE INDEX IF NOT EXISTS backup_events_entity ON backup_events(kind,entityId,sequence)
```

## 101. cobalt_db — prepare

Count: 1; total: 0 ms; min/median/p95/max: 0/0/0/0 ms; rounded-zero durations: 1.

```sql
CREATE TABLE IF NOT EXISTS backup_item_versions AS SELECT CAST(0 AS INTEGER) AS sequence, *, CAST(NULL AS TEXT) AS historyState FROM saved_items WHERE 0
```

## 102. cobalt_db — executeForChangedRowCount

Count: 1; total: 0 ms; min/median/p95/max: 0/0/0/0 ms; rounded-zero durations: 1.

```sql
CREATE TABLE IF NOT EXISTS backup_item_versions AS SELECT CAST(0 AS INTEGER) AS sequence, *, CAST(NULL AS TEXT) AS historyState FROM saved_items WHERE 0
```

## 103. cobalt_db — prepare

Count: 1; total: 0 ms; min/median/p95/max: 0/0/0/0 ms; rounded-zero durations: 1.

```sql
CREATE UNIQUE INDEX IF NOT EXISTS backup_item_version_sequence ON backup_item_versions(sequence)
```

## 104. cobalt_db — executeForChangedRowCount

Count: 1; total: 0 ms; min/median/p95/max: 0/0/0/0 ms; rounded-zero durations: 1.

```sql
CREATE UNIQUE INDEX IF NOT EXISTS backup_item_version_sequence ON backup_item_versions(sequence)
```

## 105. cobalt_db — prepare

Count: 1; total: 0 ms; min/median/p95/max: 0/0/0/0 ms; rounded-zero durations: 1.

```sql
CREATE INDEX IF NOT EXISTS backup_item_version_id ON backup_item_versions(id,sequence)
```

## 106. cobalt_db — executeForChangedRowCount

Count: 1; total: 0 ms; min/median/p95/max: 0/0/0/0 ms; rounded-zero durations: 1.

```sql
CREATE INDEX IF NOT EXISTS backup_item_version_id ON backup_item_versions(id,sequence)
```

## 107. cobalt_db — prepare

Count: 1; total: 0 ms; min/median/p95/max: 0/0/0/0 ms; rounded-zero durations: 1.

```sql
CREATE TABLE IF NOT EXISTS backup_folder_versions AS SELECT CAST(0 AS INTEGER) AS sequence, *, CAST(0 AS INTEGER) AS deleted FROM custom_folders WHERE 0
```

## 108. cobalt_db — executeForChangedRowCount

Count: 1; total: 1 ms; min/median/p95/max: 1/1/1/1 ms; rounded-zero durations: 0.

```sql
CREATE TABLE IF NOT EXISTS backup_folder_versions AS SELECT CAST(0 AS INTEGER) AS sequence, *, CAST(0 AS INTEGER) AS deleted FROM custom_folders WHERE 0
```

## 109. cobalt_db — prepare

Count: 1; total: 0 ms; min/median/p95/max: 0/0/0/0 ms; rounded-zero durations: 1.

```sql
CREATE UNIQUE INDEX IF NOT EXISTS backup_folder_version_sequence ON backup_folder_versions(sequence)
```

## 110. cobalt_db — executeForChangedRowCount

Count: 1; total: 0 ms; min/median/p95/max: 0/0/0/0 ms; rounded-zero durations: 1.

```sql
CREATE UNIQUE INDEX IF NOT EXISTS backup_folder_version_sequence ON backup_folder_versions(sequence)
```

## 111. cobalt_db — prepare

Count: 1; total: 0 ms; min/median/p95/max: 0/0/0/0 ms; rounded-zero durations: 1.

```sql
PRAGMA table_info(custom_folders)
```

## 112. cobalt_db — executeForCursorWindow

Count: 1; total: 1 ms; min/median/p95/max: 1/1/1/1 ms; rounded-zero durations: 0.

```sql
PRAGMA table_info(custom_folders)
```

## 113. cobalt_db — prepare

Count: 1; total: 0 ms; min/median/p95/max: 0/0/0/0 ms; rounded-zero durations: 1.

```sql
DROP TRIGGER IF EXISTS backup_item_insert
```

## 114. cobalt_db — executeForChangedRowCount

Count: 1; total: 1 ms; min/median/p95/max: 1/1/1/1 ms; rounded-zero durations: 0.

```sql
DROP TRIGGER IF EXISTS backup_item_insert
```

## 115. cobalt_db — prepare

Count: 1; total: 0 ms; min/median/p95/max: 0/0/0/0 ms; rounded-zero durations: 1.

```sql
CREATE TRIGGER backup_item_insert AFTER INSERT ON saved_items WHEN (SELECT enabled FROM backup_runtime WHERE id=1)=1 BEGIN INSERT INTO backup_events(kind,entityId,operation) VALUES(?,NEW.id,?); INSERT INTO backup_item_versions VALUES((SELECT max(sequence) FROM backup_events),NEW.`id`,NEW.`type`,NEW.`title`,NEW.`content`,NEW.`timestamp`,NEW.`foldersJson`,NEW.`extractedText`,NEW.`thumbnailPath`,NEW.`orderIndex`,NEW.`isSynced`,NEW.`linkTitle`,NEW.`linkDescription`,NEW.`linkImage`,NEW.`isBackedUp`,NEW.`sizeBytes`,NEW.`isPendingBackup`,NEW.`isUnavailable`,NEW.`mediaType`,NEW.`watchStatus`,NEW.`genresJson`,NEW.`watchProvidersJson`,NEW.`trailerUrl`,NEW.`backdropUrl`,NEW.`releaseYear`,NEW.`rating`,NEW.`runtime`,NEW.`tagline`,NEW.`budget`,NEW.`revenue`,NEW.`status`,NEW.`productionCompaniesJson`,NEW.`isArchived`,NEW.`updatedAt`,NEW.`isDeleted`,NEW.`traktId`,NEW.`tmdbId`,NEW.`imdbId`,NEW.`userRating`,NEW.`lastWatchedAt`,NEW.`showProgressJson`,NEW.`bodyLocation`,NEW.`contentHash`,NEW.`byteLength`,NEW.`formatVersion`,NEW.`preview`,NEW.`bodyMissing`,NEW.`inWatchlist`,NEW.`mediaFactsJson`,NEW.`watchStatusOverride`,(SELECT state FROM note_history_state WHERE noteId=NEW.id)); INSERT OR IGNORE INTO note_roots(owner,hash,root,bytes,preview,created,staged) SELECT ?||(SELECT max(sequence) FROM backup_events),hash,root,bytes,NEW.preview,created,0 FROM note_roots WHERE hash=NEW.contentHash LIMIT 1; INSERT OR IGNORE INTO note_roots(owner,hash,root,bytes,preview,created,staged) SELECT ?||(SELECT max(sequence) FROM backup_events),hash,root,bytes,preview,created,0 FROM note_roots WHERE (SELECT state FROM note_history_state WHERE noteId=NEW.id) IS NOT NULL AND instr((SELECT state FROM note_history_state WHERE noteId=NEW.id),hash)>0 AND owner NOT LIKE ?; END
```

## 116. cobalt_db — executeForChangedRowCount

Count: 1; total: 1 ms; min/median/p95/max: 1/1/1/1 ms; rounded-zero durations: 0.

```sql
CREATE TRIGGER backup_item_insert AFTER INSERT ON saved_items WHEN (SELECT enabled FROM backup_runtime WHERE id=1)=1 BEGIN INSERT INTO backup_events(kind,entityId,operation) VALUES(?,NEW.id,?); INSERT INTO backup_item_versions VALUES((SELECT max(sequence) FROM backup_events),NEW.`id`,NEW.`type`,NEW.`title`,NEW.`content`,NEW.`timestamp`,NEW.`foldersJson`,NEW.`extractedText`,NEW.`thumbnailPath`,NEW.`orderIndex`,NEW.`isSynced`,NEW.`linkTitle`,NEW.`linkDescription`,NEW.`linkImage`,NEW.`isBackedUp`,NEW.`sizeBytes`,NEW.`isPendingBackup`,NEW.`isUnavailable`,NEW.`mediaType`,NEW.`watchStatus`,NEW.`genresJson`,NEW.`watchProvidersJson`,NEW.`trailerUrl`,NEW.`backdropUrl`,NEW.`releaseYear`,NEW.`rating`,NEW.`runtime`,NEW.`tagline`,NEW.`budget`,NEW.`revenue`,NEW.`status`,NEW.`productionCompaniesJson`,NEW.`isArchived`,NEW.`updatedAt`,NEW.`isDeleted`,NEW.`traktId`,NEW.`tmdbId`,NEW.`imdbId`,NEW.`userRating`,NEW.`lastWatchedAt`,NEW.`showProgressJson`,NEW.`bodyLocation`,NEW.`contentHash`,NEW.`byteLength`,NEW.`formatVersion`,NEW.`preview`,NEW.`bodyMissing`,NEW.`inWatchlist`,NEW.`mediaFactsJson`,NEW.`watchStatusOverride`,(SELECT state FROM note_history_state WHERE noteId=NEW.id)); INSERT OR IGNORE INTO note_roots(owner,hash,root,bytes,preview,created,staged) SELECT ?||(SELECT max(sequence) FROM backup_events),hash,root,bytes,NEW.preview,created,0 FROM note_roots WHERE hash=NEW.contentHash LIMIT 1; INSERT OR IGNORE INTO note_roots(owner,hash,root,bytes,preview,created,staged) SELECT ?||(SELECT max(sequence) FROM backup_events),hash,root,bytes,preview,created,0 FROM note_roots WHERE (SELECT state FROM note_history_state WHERE noteId=NEW.id) IS NOT NULL AND instr((SELECT state FROM note_history_state WHERE noteId=NEW.id),hash)>0 AND owner NOT LIKE ?; END
```

## 117. cobalt_db — prepare

Count: 1; total: 0 ms; min/median/p95/max: 0/0/0/0 ms; rounded-zero durations: 1.

```sql
CREATE TRIGGER IF NOT EXISTS backup_folder_insert AFTER INSERT ON custom_folders WHEN (SELECT enabled FROM backup_runtime WHERE id=1)=1 BEGIN INSERT INTO backup_events(kind,entityId) VALUES(?,NEW.name); INSERT INTO backup_folder_versions VALUES((SELECT max(sequence) FROM backup_events),NEW.`name`,NEW.`colorHex`,NEW.`iconName`,NEW.`isPinned`,NEW.`isSynced`,0); END
```

## 118. cobalt_db — executeForChangedRowCount

Count: 1; total: 0 ms; min/median/p95/max: 0/0/0/0 ms; rounded-zero durations: 1.

```sql
CREATE TRIGGER IF NOT EXISTS backup_folder_insert AFTER INSERT ON custom_folders WHEN (SELECT enabled FROM backup_runtime WHERE id=1)=1 BEGIN INSERT INTO backup_events(kind,entityId) VALUES(?,NEW.name); INSERT INTO backup_folder_versions VALUES((SELECT max(sequence) FROM backup_events),NEW.`name`,NEW.`colorHex`,NEW.`iconName`,NEW.`isPinned`,NEW.`isSynced`,0); END
```

## 119. cobalt_db — prepare

Count: 1; total: 0 ms; min/median/p95/max: 0/0/0/0 ms; rounded-zero durations: 1.

```sql
DROP TRIGGER IF EXISTS backup_item_update
```

## 120. cobalt_db — executeForChangedRowCount

Count: 1; total: 0 ms; min/median/p95/max: 0/0/0/0 ms; rounded-zero durations: 1.

```sql
DROP TRIGGER IF EXISTS backup_item_update
```

## 121. cobalt_db — prepare

Count: 1; total: 1 ms; min/median/p95/max: 1/1/1/1 ms; rounded-zero durations: 0.

```sql
CREATE TRIGGER backup_item_update AFTER UPDATE ON saved_items WHEN (SELECT enabled FROM backup_runtime WHERE id=1)=1 BEGIN INSERT INTO backup_events(kind,entityId,operation) VALUES(?,NEW.id,?); INSERT INTO backup_item_versions VALUES((SELECT max(sequence) FROM backup_events),NEW.`id`,NEW.`type`,NEW.`title`,NEW.`content`,NEW.`timestamp`,NEW.`foldersJson`,NEW.`extractedText`,NEW.`thumbnailPath`,NEW.`orderIndex`,NEW.`isSynced`,NEW.`linkTitle`,NEW.`linkDescription`,NEW.`linkImage`,NEW.`isBackedUp`,NEW.`sizeBytes`,NEW.`isPendingBackup`,NEW.`isUnavailable`,NEW.`mediaType`,NEW.`watchStatus`,NEW.`genresJson`,NEW.`watchProvidersJson`,NEW.`trailerUrl`,NEW.`backdropUrl`,NEW.`releaseYear`,NEW.`rating`,NEW.`runtime`,NEW.`tagline`,NEW.`budget`,NEW.`revenue`,NEW.`status`,NEW.`productionCompaniesJson`,NEW.`isArchived`,NEW.`updatedAt`,NEW.`isDeleted`,NEW.`traktId`,NEW.`tmdbId`,NEW.`imdbId`,NEW.`userRating`,NEW.`lastWatchedAt`,NEW.`showProgressJson`,NEW.`bodyLocation`,NEW.`contentHash`,NEW.`byteLength`,NEW.`formatVersion`,NEW.`preview`,NEW.`bodyMissing`,NEW.`inWatchlist`,NEW.`mediaFactsJson`,NEW.`watchStatusOverride`,(SELECT state FROM note_history_state WHERE noteId=NEW.id)); INSERT OR IGNORE INTO note_roots(owner,hash,root,bytes,preview,created,staged) SELECT ?||(SELECT max(sequence) FROM backup_events),hash,root,bytes,NEW.preview,created,0 FROM note_roots WHERE hash=NEW.contentHash LIMIT 1; INSERT OR IGNORE INTO note_roots(owner,hash,root,bytes,preview,created,staged) SELECT ?||(SELECT max(sequence) FROM backup_events),hash,root,bytes,preview,created,0 FROM note_roots WHERE (SELECT state FROM note_history_state WHERE noteId=NEW.id) IS NOT NULL AND instr((SELECT state FROM note_history_state WHERE noteId=NEW.id),hash)>0 AND owner NOT LIKE ?; END
```

## 122. cobalt_db — executeForChangedRowCount

Count: 1; total: 1 ms; min/median/p95/max: 1/1/1/1 ms; rounded-zero durations: 0.

```sql
CREATE TRIGGER backup_item_update AFTER UPDATE ON saved_items WHEN (SELECT enabled FROM backup_runtime WHERE id=1)=1 BEGIN INSERT INTO backup_events(kind,entityId,operation) VALUES(?,NEW.id,?); INSERT INTO backup_item_versions VALUES((SELECT max(sequence) FROM backup_events),NEW.`id`,NEW.`type`,NEW.`title`,NEW.`content`,NEW.`timestamp`,NEW.`foldersJson`,NEW.`extractedText`,NEW.`thumbnailPath`,NEW.`orderIndex`,NEW.`isSynced`,NEW.`linkTitle`,NEW.`linkDescription`,NEW.`linkImage`,NEW.`isBackedUp`,NEW.`sizeBytes`,NEW.`isPendingBackup`,NEW.`isUnavailable`,NEW.`mediaType`,NEW.`watchStatus`,NEW.`genresJson`,NEW.`watchProvidersJson`,NEW.`trailerUrl`,NEW.`backdropUrl`,NEW.`releaseYear`,NEW.`rating`,NEW.`runtime`,NEW.`tagline`,NEW.`budget`,NEW.`revenue`,NEW.`status`,NEW.`productionCompaniesJson`,NEW.`isArchived`,NEW.`updatedAt`,NEW.`isDeleted`,NEW.`traktId`,NEW.`tmdbId`,NEW.`imdbId`,NEW.`userRating`,NEW.`lastWatchedAt`,NEW.`showProgressJson`,NEW.`bodyLocation`,NEW.`contentHash`,NEW.`byteLength`,NEW.`formatVersion`,NEW.`preview`,NEW.`bodyMissing`,NEW.`inWatchlist`,NEW.`mediaFactsJson`,NEW.`watchStatusOverride`,(SELECT state FROM note_history_state WHERE noteId=NEW.id)); INSERT OR IGNORE INTO note_roots(owner,hash,root,bytes,preview,created,staged) SELECT ?||(SELECT max(sequence) FROM backup_events),hash,root,bytes,NEW.preview,created,0 FROM note_roots WHERE hash=NEW.contentHash LIMIT 1; INSERT OR IGNORE INTO note_roots(owner,hash,root,bytes,preview,created,staged) SELECT ?||(SELECT max(sequence) FROM backup_events),hash,root,bytes,preview,created,0 FROM note_roots WHERE (SELECT state FROM note_history_state WHERE noteId=NEW.id) IS NOT NULL AND instr((SELECT state FROM note_history_state WHERE noteId=NEW.id),hash)>0 AND owner NOT LIKE ?; END
```

## 123. cobalt_db — prepare

Count: 1; total: 0 ms; min/median/p95/max: 0/0/0/0 ms; rounded-zero durations: 1.

```sql
CREATE TRIGGER IF NOT EXISTS backup_folder_update AFTER UPDATE ON custom_folders WHEN (SELECT enabled FROM backup_runtime WHERE id=1)=1 BEGIN INSERT INTO backup_events(kind,entityId) VALUES(?,NEW.name); INSERT INTO backup_folder_versions VALUES((SELECT max(sequence) FROM backup_events),NEW.`name`,NEW.`colorHex`,NEW.`iconName`,NEW.`isPinned`,NEW.`isSynced`,0); END
```

## 124. cobalt_db — executeForChangedRowCount

Count: 1; total: 0 ms; min/median/p95/max: 0/0/0/0 ms; rounded-zero durations: 1.

```sql
CREATE TRIGGER IF NOT EXISTS backup_folder_update AFTER UPDATE ON custom_folders WHEN (SELECT enabled FROM backup_runtime WHERE id=1)=1 BEGIN INSERT INTO backup_events(kind,entityId) VALUES(?,NEW.name); INSERT INTO backup_folder_versions VALUES((SELECT max(sequence) FROM backup_events),NEW.`name`,NEW.`colorHex`,NEW.`iconName`,NEW.`isPinned`,NEW.`isSynced`,0); END
```

## 125. cobalt_db — prepare

Count: 1; total: 1 ms; min/median/p95/max: 1/1/1/1 ms; rounded-zero durations: 0.

```sql
DROP TRIGGER IF EXISTS backup_item_delete
```

## 126. cobalt_db — executeForChangedRowCount

Count: 1; total: 0 ms; min/median/p95/max: 0/0/0/0 ms; rounded-zero durations: 1.

```sql
DROP TRIGGER IF EXISTS backup_item_delete
```

## 127. cobalt_db — prepare

Count: 1; total: 1 ms; min/median/p95/max: 1/1/1/1 ms; rounded-zero durations: 0.

```sql
CREATE TRIGGER backup_item_delete AFTER DELETE ON saved_items WHEN (SELECT enabled FROM backup_runtime WHERE id=1)=1 BEGIN INSERT INTO backup_events(kind,entityId,operation) VALUES(?,OLD.id,?); INSERT INTO backup_item_versions VALUES((SELECT max(sequence) FROM backup_events),OLD.`id`,OLD.`type`,OLD.`title`,OLD.`content`,OLD.`timestamp`,OLD.`foldersJson`,OLD.`extractedText`,OLD.`thumbnailPath`,OLD.`orderIndex`,OLD.`isSynced`,OLD.`linkTitle`,OLD.`linkDescription`,OLD.`linkImage`,OLD.`isBackedUp`,OLD.`sizeBytes`,OLD.`isPendingBackup`,OLD.`isUnavailable`,OLD.`mediaType`,OLD.`watchStatus`,OLD.`genresJson`,OLD.`watchProvidersJson`,OLD.`trailerUrl`,OLD.`backdropUrl`,OLD.`releaseYear`,OLD.`rating`,OLD.`runtime`,OLD.`tagline`,OLD.`budget`,OLD.`revenue`,OLD.`status`,OLD.`productionCompaniesJson`,OLD.`isArchived`,OLD.`updatedAt`,1,OLD.`traktId`,OLD.`tmdbId`,OLD.`imdbId`,OLD.`userRating`,OLD.`lastWatchedAt`,OLD.`showProgressJson`,OLD.`bodyLocation`,OLD.`contentHash`,OLD.`byteLength`,OLD.`formatVersion`,OLD.`preview`,OLD.`bodyMissing`,OLD.`inWatchlist`,OLD.`mediaFactsJson`,OLD.`watchStatusOverride`,(SELECT state FROM note_history_state WHERE noteId=OLD.id)); INSERT OR IGNORE INTO note_roots(owner,hash,root,bytes,preview,created,staged) SELECT ?||(SELECT max(sequence) FROM backup_events),hash,root,bytes,OLD.preview,created,0 FROM note_roots WHERE hash=OLD.contentHash LIMIT 1; INSERT OR IGNORE INTO note_roots(owner,hash,root,bytes,preview,created,staged) SELECT ?||(SELECT max(sequence) FROM backup_events),hash,root,bytes,preview,created,0 FROM note_roots WHERE (SELECT state FROM note_history_state WHERE noteId=OLD.id) IS NOT NULL AND instr((SELECT state FROM note_history_state WHERE noteId=OLD.id),hash)>0 AND owner NOT LIKE ?; END
```

## 128. cobalt_db — executeForChangedRowCount

Count: 1; total: 1 ms; min/median/p95/max: 1/1/1/1 ms; rounded-zero durations: 0.

```sql
CREATE TRIGGER backup_item_delete AFTER DELETE ON saved_items WHEN (SELECT enabled FROM backup_runtime WHERE id=1)=1 BEGIN INSERT INTO backup_events(kind,entityId,operation) VALUES(?,OLD.id,?); INSERT INTO backup_item_versions VALUES((SELECT max(sequence) FROM backup_events),OLD.`id`,OLD.`type`,OLD.`title`,OLD.`content`,OLD.`timestamp`,OLD.`foldersJson`,OLD.`extractedText`,OLD.`thumbnailPath`,OLD.`orderIndex`,OLD.`isSynced`,OLD.`linkTitle`,OLD.`linkDescription`,OLD.`linkImage`,OLD.`isBackedUp`,OLD.`sizeBytes`,OLD.`isPendingBackup`,OLD.`isUnavailable`,OLD.`mediaType`,OLD.`watchStatus`,OLD.`genresJson`,OLD.`watchProvidersJson`,OLD.`trailerUrl`,OLD.`backdropUrl`,OLD.`releaseYear`,OLD.`rating`,OLD.`runtime`,OLD.`tagline`,OLD.`budget`,OLD.`revenue`,OLD.`status`,OLD.`productionCompaniesJson`,OLD.`isArchived`,OLD.`updatedAt`,1,OLD.`traktId`,OLD.`tmdbId`,OLD.`imdbId`,OLD.`userRating`,OLD.`lastWatchedAt`,OLD.`showProgressJson`,OLD.`bodyLocation`,OLD.`contentHash`,OLD.`byteLength`,OLD.`formatVersion`,OLD.`preview`,OLD.`bodyMissing`,OLD.`inWatchlist`,OLD.`mediaFactsJson`,OLD.`watchStatusOverride`,(SELECT state FROM note_history_state WHERE noteId=OLD.id)); INSERT OR IGNORE INTO note_roots(owner,hash,root,bytes,preview,created,staged) SELECT ?||(SELECT max(sequence) FROM backup_events),hash,root,bytes,OLD.preview,created,0 FROM note_roots WHERE hash=OLD.contentHash LIMIT 1; INSERT OR IGNORE INTO note_roots(owner,hash,root,bytes,preview,created,staged) SELECT ?||(SELECT max(sequence) FROM backup_events),hash,root,bytes,preview,created,0 FROM note_roots WHERE (SELECT state FROM note_history_state WHERE noteId=OLD.id) IS NOT NULL AND instr((SELECT state FROM note_history_state WHERE noteId=OLD.id),hash)>0 AND owner NOT LIKE ?; END
```

## 129. cobalt_db — prepare

Count: 1; total: 0 ms; min/median/p95/max: 0/0/0/0 ms; rounded-zero durations: 1.

```sql
CREATE TRIGGER IF NOT EXISTS backup_folder_delete AFTER DELETE ON custom_folders WHEN (SELECT enabled FROM backup_runtime WHERE id=1)=1 BEGIN INSERT INTO backup_events(kind,entityId) VALUES(?,OLD.name); INSERT INTO backup_folder_versions VALUES((SELECT max(sequence) FROM backup_events),OLD.`name`,OLD.`colorHex`,OLD.`iconName`,OLD.`isPinned`,OLD.`isSynced`,1); END
```

## 130. cobalt_db — executeForChangedRowCount

Count: 1; total: 0 ms; min/median/p95/max: 0/0/0/0 ms; rounded-zero durations: 1.

```sql
CREATE TRIGGER IF NOT EXISTS backup_folder_delete AFTER DELETE ON custom_folders WHEN (SELECT enabled FROM backup_runtime WHERE id=1)=1 BEGIN INSERT INTO backup_events(kind,entityId) VALUES(?,OLD.name); INSERT INTO backup_folder_versions VALUES((SELECT max(sequence) FROM backup_events),OLD.`name`,OLD.`colorHex`,OLD.`iconName`,OLD.`isPinned`,OLD.`isSynced`,1); END
```

## 131. cobalt_db — prepare

Count: 1; total: 0 ms; min/median/p95/max: 0/0/0/0 ms; rounded-zero durations: 1.

```sql
CREATE TRIGGER IF NOT EXISTS backup_history_insert AFTER INSERT ON note_history_state WHEN (SELECT enabled FROM backup_runtime WHERE id=1)=1 BEGIN UPDATE saved_items SET updatedAt=updatedAt WHERE id=NEW.noteId; END
```

## 132. cobalt_db — executeForChangedRowCount

Count: 1; total: 1 ms; min/median/p95/max: 1/1/1/1 ms; rounded-zero durations: 0.

```sql
CREATE TRIGGER IF NOT EXISTS backup_history_insert AFTER INSERT ON note_history_state WHEN (SELECT enabled FROM backup_runtime WHERE id=1)=1 BEGIN UPDATE saved_items SET updatedAt=updatedAt WHERE id=NEW.noteId; END
```

## 133. cobalt_db — prepare

Count: 1; total: 0 ms; min/median/p95/max: 0/0/0/0 ms; rounded-zero durations: 1.

```sql
CREATE TRIGGER IF NOT EXISTS backup_history_update AFTER UPDATE ON note_history_state WHEN (SELECT enabled FROM backup_runtime WHERE id=1)=1 BEGIN UPDATE saved_items SET updatedAt=updatedAt WHERE id=NEW.noteId; END
```

## 134. cobalt_db — executeForChangedRowCount

Count: 1; total: 0 ms; min/median/p95/max: 0/0/0/0 ms; rounded-zero durations: 1.

```sql
CREATE TRIGGER IF NOT EXISTS backup_history_update AFTER UPDATE ON note_history_state WHEN (SELECT enabled FROM backup_runtime WHERE id=1)=1 BEGIN UPDATE saved_items SET updatedAt=updatedAt WHERE id=NEW.noteId; END
```

## 135. cobalt_db — prepare

Count: 1; total: 0 ms; min/median/p95/max: 0/0/0/0 ms; rounded-zero durations: 1.

```sql
CREATE TRIGGER IF NOT EXISTS backup_history_delete AFTER DELETE ON note_history_state WHEN (SELECT enabled FROM backup_runtime WHERE id=1)=1 BEGIN UPDATE saved_items SET updatedAt=updatedAt WHERE id=OLD.noteId; END
```

## 136. cobalt_db — executeForChangedRowCount

Count: 1; total: 1 ms; min/median/p95/max: 1/1/1/1 ms; rounded-zero durations: 0.

```sql
CREATE TRIGGER IF NOT EXISTS backup_history_delete AFTER DELETE ON note_history_state WHEN (SELECT enabled FROM backup_runtime WHERE id=1)=1 BEGIN UPDATE saved_items SET updatedAt=updatedAt WHERE id=OLD.noteId; END
```

## 137. cobalt_db — prepare

Count: 1; total: 0 ms; min/median/p95/max: 0/0/0/0 ms; rounded-zero durations: 1.

```sql
SELECT enabled FROM backup_runtime WHERE id=1
```

## 138. cobalt_db — executeForCursorWindow

Count: 1; total: 0 ms; min/median/p95/max: 0/0/0/0 ms; rounded-zero durations: 1.

```sql
SELECT enabled FROM backup_runtime WHERE id=1
```

## 139. cobalt_db — prepare

Count: 1; total: 1 ms; min/median/p95/max: 1/1/1/1 ms; rounded-zero durations: 0.

```sql
SELECT name,colorHex,iconName,isPinned FROM backup_folder_versions WHERE sequence IN (SELECT max(sequence) FROM backup_folder_versions WHERE sequence<=? GROUP BY name) AND deleted=0
```

## 140. cobalt_db — executeForCursorWindow

Count: 1; total: 2 ms; min/median/p95/max: 2/2/2/2 ms; rounded-zero durations: 0.

```sql
SELECT name,colorHex,iconName,isPinned FROM backup_folder_versions WHERE sequence IN (SELECT max(sequence) FROM backup_folder_versions WHERE sequence<=? GROUP BY name) AND deleted=0
```

## 141. screening_learning.db — execute

Count: 1; total: 1 ms; min/median/p95/max: 1/1/1/1 ms; rounded-zero durations: 0.

```sql
BEGIN IMMEDIATE;
```

## 142. screening_learning.db — prepare

Count: 1; total: 0 ms; min/median/p95/max: 0/0/0/0 ms; rounded-zero durations: 1.

```sql
SELECT k,item_id,data,at FROM signals
```

## 143. screening_learning.db — executeForCursorWindow

Count: 1; total: 1 ms; min/median/p95/max: 1/1/1/1 ms; rounded-zero durations: 0.

```sql
SELECT k,item_id,data,at FROM signals
```

## 144. screening_learning.db — prepare

Count: 1; total: 0 ms; min/median/p95/max: 0/0/0/0 ms; rounded-zero durations: 1.

```sql
SELECT k,kind,at,genres FROM feedback
```

## 145. screening_learning.db — executeForCursorWindow

Count: 1; total: 0 ms; min/median/p95/max: 0/0/0/0 ms; rounded-zero durations: 1.

```sql
SELECT k,kind,at,genres FROM feedback
```

## 146. screening_learning.db — execute

Count: 1; total: 1 ms; min/median/p95/max: 1/1/1/1 ms; rounded-zero durations: 0.

```sql
COMMIT;
```

## 147. cobalt_db — prepare

Count: 1; total: 0 ms; min/median/p95/max: 0/0/0/0 ms; rounded-zero durations: 1.

```sql
SELECT id,hash,bytes,packed,proof FROM backup_verified_chunks WHERE destination=? LIMIT 100000
```

## 148. cobalt_db — executeForCursorWindow

Count: 1; total: 0 ms; min/median/p95/max: 0/0/0/0 ms; rounded-zero durations: 1.

```sql
SELECT id,hash,bytes,packed,proof FROM backup_verified_chunks WHERE destination=? LIMIT 100000
```

## 149. cobalt_db — prepare

Count: 1; total: 1 ms; min/median/p95/max: 1/1/1/1 ms; rounded-zero durations: 0.

```sql
DELETE FROM note_roots WHERE owner IN (SELECT ?||sequence FROM backup_item_versions WHERE sequence<=? AND (sequence NOT IN (SELECT max(sequence) FROM backup_item_versions GROUP BY id) OR (isDeleted=1 AND id NOT IN (SELECT id FROM saved_items))))
```

## 150. cobalt_db — executeForChangedRowCount

Count: 1; total: 2 ms; min/median/p95/max: 2/2/2/2 ms; rounded-zero durations: 0.

```sql
DELETE FROM note_roots WHERE owner IN (SELECT ?||sequence FROM backup_item_versions WHERE sequence<=? AND (sequence NOT IN (SELECT max(sequence) FROM backup_item_versions GROUP BY id) OR (isDeleted=1 AND id NOT IN (SELECT id FROM saved_items))))
```

## 151. cobalt_db — prepare

Count: 1; total: 0 ms; min/median/p95/max: 0/0/0/0 ms; rounded-zero durations: 1.

```sql
DELETE FROM backup_item_versions WHERE sequence<=? AND (sequence NOT IN (SELECT max(sequence) FROM backup_item_versions GROUP BY id) OR (isDeleted=1 AND id NOT IN (SELECT id FROM saved_items)))
```

## 152. cobalt_db — executeForChangedRowCount

Count: 1; total: 1 ms; min/median/p95/max: 1/1/1/1 ms; rounded-zero durations: 0.

```sql
DELETE FROM backup_item_versions WHERE sequence<=? AND (sequence NOT IN (SELECT max(sequence) FROM backup_item_versions GROUP BY id) OR (isDeleted=1 AND id NOT IN (SELECT id FROM saved_items)))
```

## 153. cobalt_db — prepare

Count: 1; total: 1 ms; min/median/p95/max: 1/1/1/1 ms; rounded-zero durations: 0.

```sql
DELETE FROM backup_folder_versions WHERE sequence<=? AND sequence NOT IN (SELECT max(sequence) FROM backup_folder_versions GROUP BY name)
```

## 154. cobalt_db — executeForChangedRowCount

Count: 1; total: 1 ms; min/median/p95/max: 1/1/1/1 ms; rounded-zero durations: 0.

```sql
DELETE FROM backup_folder_versions WHERE sequence<=? AND sequence NOT IN (SELECT max(sequence) FROM backup_folder_versions GROUP BY name)
```

## 155. cobalt_db — prepare

Count: 1; total: 0 ms; min/median/p95/max: 0/0/0/0 ms; rounded-zero durations: 1.

```sql
DELETE FROM backup_events WHERE sequence<=? AND sequence NOT IN (SELECT sequence FROM backup_item_versions UNION SELECT sequence FROM backup_folder_versions)
```

## 156. cobalt_db — executeForChangedRowCount

Count: 1; total: 1 ms; min/median/p95/max: 1/1/1/1 ms; rounded-zero durations: 0.

```sql
DELETE FROM backup_events WHERE sequence<=? AND sequence NOT IN (SELECT sequence FROM backup_item_versions UNION SELECT sequence FROM backup_folder_versions)
```
