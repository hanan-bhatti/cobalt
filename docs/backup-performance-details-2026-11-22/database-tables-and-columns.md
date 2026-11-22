# Database tables, columns, indexes and growth

Read-only snapshots before setup and after both full runs. Growth includes setup, journaling and two backups. Column bytes use LENGTH(CAST(value AS BLOB)); numeric values therefore measure their text representation, not SQLite integer encoding. Logical value bytes and allocated pages are separate. WorkManager was discovered in no_backup afterward and lacks an initial baseline. Inventory query timings are in the JSON; they are not backup-query timings.

## cobalt_db

Database file: 2707456 → 3371008 bytes. WAL: 0 → 0 bytes. SHM after: 0 bytes.

- PRAGMA page_size: [{'page_size': 4096}]
- PRAGMA page_count: [{'page_count': 823}]
- PRAGMA freelist_count: [{'freelist_count': 0}]
- PRAGMA journal_mode: [{'journal_mode': 'delete'}]
- PRAGMA user_version: [{'user_version': 17}]

### Page allocation by table/index

| Object | Pages | Allocated bytes | Payload bytes | Unused bytes |
|---|---:|---:|---:|---:|
| android_metadata | 1 | 4096 | 7 | 4077 |
| backup_events | 8 | 32768 | 24730 | 5490 |
| backup_events_entity | 8 | 32768 | 24474 | 6666 |
| backup_folder_version_sequence | 1 | 4096 | 29 | 4044 |
| backup_folder_versions | 1 | 4096 | 153 | 3915 |
| backup_item_version_id | 8 | 32768 | 21826 | 9329 |
| backup_item_version_sequence | 3 | 12288 | 3293 | 7442 |
| backup_item_versions | 60 | 245760 | 221523 | 20432 |
| backup_runtime | 1 | 4096 | 3 | 4081 |
| backup_verified_chunks | 28 | 114688 | 101666 | 10454 |
| custom_folders | 1 | 4096 | 133 | 3935 |
| index_media_tombstones_groupId | 1 | 4096 | 0 | 4088 |
| index_note_chunks_digest | 5 | 20480 | 12156 | 7272 |
| index_note_nodes_digest | 5 | 20480 | 12785 | 6592 |
| index_saved_items_isArchived | 1 | 4096 | 2469 | 98 |
| index_saved_items_timestamp | 3 | 12288 | 5511 | 5224 |
| index_saved_items_tmdbId | 1 | 4096 | 2477 | 90 |
| index_saved_items_traktId | 1 | 4096 | 2469 | 98 |
| index_saved_items_type | 3 | 12288 | 4578 | 6157 |
| index_saved_items_updatedAt | 3 | 12288 | 5511 | 5224 |
| index_trash_entries_expiresAt | 1 | 4096 | 19 | 4063 |
| link_preview_queue | 1 | 4096 | 102 | 3982 |
| media_tombstones | 1 | 4096 | 0 | 4088 |
| note_chunks | 259 | 1060864 | 911546 | 144805 |
| note_history_state | 1 | 4096 | 1056 | 3007 |
| note_nodes | 6 | 24576 | 16592 | 6283 |
| note_roots | 55 | 225280 | 208280 | 12358 |
| note_search_content | 152 | 622592 | 484652 | 133923 |
| note_search_docsize | 1 | 4096 | 2153 | 429 |
| note_search_segdir | 6 | 24576 | 17301 | 7053 |
| note_search_segments | 50 | 204800 | 152319 | 51575 |
| note_search_stat | 1 | 4096 | 15 | 4069 |
| room_master_table | 1 | 4096 | 35 | 4049 |
| saved_items | 77 | 315392 | 218801 | 92449 |
| sqlite_autoindex_backup_verified_chunks_1 | 17 | 69632 | 51280 | 16640 |
| sqlite_autoindex_custom_folders_1 | 1 | 4096 | 58 | 4015 |
| sqlite_autoindex_link_preview_queue_1 | 1 | 4096 | 40 | 4045 |
| sqlite_autoindex_media_tombstones_1 | 1 | 4096 | 0 | 4088 |
| sqlite_autoindex_note_history_state_1 | 1 | 4096 | 240 | 3830 |
| sqlite_autoindex_note_roots_1 | 22 | 90112 | 70514 | 17056 |
| sqlite_autoindex_note_search_segdir_1 | 1 | 4096 | 182 | 3813 |
| sqlite_autoindex_saved_items_1 | 7 | 28672 | 20495 | 6576 |
| sqlite_autoindex_trakt_episode_cache_1 | 1 | 4096 | 0 | 4088 |
| sqlite_autoindex_trakt_outbox_1 | 1 | 4096 | 0 | 4088 |
| sqlite_autoindex_trakt_playback_cache_1 | 1 | 4096 | 0 | 4088 |
| sqlite_autoindex_trash_entries_1 | 1 | 4096 | 79 | 4003 |
| sqlite_schema | 6 | 24576 | 17027 | 7086 |
| sqlite_sequence | 1 | 4096 | 49 | 4027 |
| trakt_episode_cache | 1 | 4096 | 0 | 4088 |
| trakt_outbox | 1 | 4096 | 0 | 4088 |
| trakt_playback_cache | 1 | 4096 | 0 | 4088 |
| trash_entries | 1 | 4096 | 108 | 3972 |

### android_metadata

Rows: 1 → 1.

| Column | Type | Not null | PK order | Non-null after | Before value bytes | After value bytes | Byte growth | Max bytes | Mean bytes |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|
| locale | TEXT | 0 | 0 | 1 | 5 | 5 | 0 | 5 | 5 |

### saved_items

Rows: 507 → 507.

| Column | Type | Not null | PK order | Non-null after | Before value bytes | After value bytes | Byte growth | Max bytes | Mean bytes |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|
| id | TEXT | 1 | 1 | 507 | 18026 | 18026 | 0 | 36 | 35.55424063116371 |
| type | TEXT | 1 | 0 | 507 | 2109 | 2109 | 0 | 5 | 4.159763313609467 |
| title | TEXT | 1 | 0 | 507 | 9188 | 9188 | 0 | 45 | 18.122287968441814 |
| content | TEXT | 1 | 0 | 507 | 12016 | 12016 | 0 | 329 | 23.700197238658777 |
| timestamp | INTEGER | 1 | 0 | 507 | 6591 | 6591 | 0 | 13 | 13 |
| foldersJson | TEXT | 1 | 0 | 507 | 7736 | 7736 | 0 | 20 | 15.258382642998027 |
| extractedText | TEXT | 0 | 0 | 5 | 917 | 917 | 0 | 312 | 183.4 |
| thumbnailPath | TEXT | 0 | 0 | 81 | 6590 | 6590 | 0 | 96 | 81.35802469135803 |
| orderIndex | REAL | 1 | 0 | 507 | 7605 | 7605 | 0 | 15 | 15 |
| isSynced | INTEGER | 1 | 0 | 507 | 507 | 507 | 0 | 1 | 1 |
| linkTitle | TEXT | 0 | 0 | 101 | 2495 | 2495 | 0 | 25 | 24.702970297029704 |
| linkDescription | TEXT | 0 | 0 | 100 | 5286 | 5286 | 0 | 147 | 52.86 |
| linkImage | TEXT | 0 | 0 | 1 | 50 | 50 | 0 | 50 | 50 |
| isBackedUp | INTEGER | 1 | 0 | 507 | 507 | 507 | 0 | 1 | 1 |
| sizeBytes | INTEGER | 1 | 0 | 507 | 1698 | 1698 | 0 | 6 | 3.3491124260355027 |
| isPendingBackup | INTEGER | 1 | 0 | 507 | 507 | 507 | 0 | 1 | 1 |
| isUnavailable | INTEGER | 1 | 0 | 507 | 507 | 507 | 0 | 1 | 1 |
| mediaType | TEXT | 0 | 0 | 10 | 35 | 35 | 0 | 5 | 3.5 |
| watchStatus | TEXT | 0 | 0 | 10 | 110 | 110 | 0 | 13 | 11 |
| genresJson | TEXT | 1 | 0 | 507 | 1317 | 1317 | 0 | 53 | 2.5976331360946747 |
| watchProvidersJson | TEXT | 1 | 0 | 507 | 10398 | 10398 | 0 | 4168 | 20.50887573964497 |
| trailerUrl | TEXT | 0 | 0 | 4 | 172 | 172 | 0 | 43 | 43 |
| backdropUrl | TEXT | 0 | 0 | 10 | 635 | 635 | 0 | 64 | 63.5 |
| releaseYear | TEXT | 0 | 0 | 10 | 40 | 40 | 0 | 4 | 4 |
| rating | REAL | 0 | 0 | 10 | 46 | 46 | 0 | 5 | 4.6 |
| runtime | INTEGER | 0 | 0 | 5 | 15 | 15 | 0 | 3 | 3 |
| tagline | TEXT | 0 | 0 | 10 | 323 | 323 | 0 | 59 | 32.3 |
| budget | INTEGER | 0 | 0 | 5 | 41 | 41 | 0 | 9 | 8.2 |
| revenue | INTEGER | 0 | 0 | 5 | 45 | 45 | 0 | 9 | 9 |
| status | TEXT | 0 | 0 | 10 | 65 | 65 | 0 | 8 | 6.5 |
| productionCompaniesJson | TEXT | 1 | 0 | 507 | 1895 | 1895 | 0 | 124 | 3.73767258382643 |
| isArchived | INTEGER | 1 | 0 | 507 | 507 | 507 | 0 | 1 | 1 |
| updatedAt | INTEGER | 1 | 0 | 507 | 6591 | 6591 | 0 | 13 | 13 |
| isDeleted | INTEGER | 1 | 0 | 507 | 507 | 507 | 0 | 1 | 1 |
| traktId | INTEGER | 0 | 0 | 0 | None | None | — | None | None |
| tmdbId | INTEGER | 0 | 0 | 4 | 15 | 15 | 0 | 4 | 3.75 |
| imdbId | TEXT | 0 | 0 | 4 | 36 | 36 | 0 | 9 | 9 |
| userRating | INTEGER | 0 | 0 | 1 | 1 | 1 | 0 | 1 | 1 |
| lastWatchedAt | INTEGER | 0 | 0 | 0 | None | None | — | None | None |
| showProgressJson | TEXT | 0 | 0 | 4 | 14684 | 14684 | 0 | 5726 | 3671 |
| bodyLocation | TEXT | 1 | 0 | 507 | 2392 | 2392 | 0 | 6 | 4.717948717948718 |
| contentHash | TEXT | 0 | 0 | 325 | 20800 | 20800 | 0 | 64 | 64 |
| byteLength | INTEGER | 1 | 0 | 507 | 1343 | 1343 | 0 | 6 | 2.648915187376726 |
| formatVersion | INTEGER | 1 | 0 | 507 | 507 | 507 | 0 | 1 | 1 |
| preview | TEXT | 1 | 0 | 507 | 64501 | 64501 | 0 | 207 | 127.22090729783038 |
| bodyMissing | INTEGER | 1 | 0 | 507 | 507 | 507 | 0 | 1 | 1 |
| inWatchlist | INTEGER | 1 | 0 | 507 | 507 | 507 | 0 | 1 | 1 |
| mediaFactsJson | TEXT | 0 | 0 | 0 | None | None | — | None | None |
| watchStatusOverride | TEXT | 0 | 0 | 0 | None | None | — | None | None |

### custom_folders

Rows: 5 → 5.

| Column | Type | Not null | PK order | Non-null after | Before value bytes | After value bytes | Byte growth | Max bytes | Mean bytes |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|
| name | TEXT | 1 | 1 | 5 | 38 | 38 | 0 | 11 | 7.6 |
| colorHex | TEXT | 0 | 0 | 5 | 35 | 35 | 0 | 7 | 7 |
| iconName | TEXT | 0 | 0 | 5 | 30 | 30 | 0 | 9 | 6 |
| isPinned | INTEGER | 1 | 0 | 5 | 5 | 5 | 0 | 1 | 1 |
| isSynced | INTEGER | 1 | 0 | 5 | 5 | 5 | 0 | 1 | 1 |

### room_master_table

Rows: 1 → 1.

| Column | Type | Not null | PK order | Non-null after | Before value bytes | After value bytes | Byte growth | Max bytes | Mean bytes |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|
| id | INTEGER | 0 | 1 | 1 | 2 | 2 | 0 | 2 | 2 |
| identity_hash | TEXT | 0 | 0 | 1 | 32 | 32 | 0 | 32 | 32 |

### note_search

Rows: 325 → 325.

| Column | Type | Not null | PK order | Non-null after | Before value bytes | After value bytes | Byte growth | Max bytes | Mean bytes |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|
| noteId |  | 0 | 0 | 325 | 11700 | 11700 | 0 | 36 | 36 |
| title |  | 0 | 0 | 325 | 5876 | 5876 | 0 | 30 | 18.08 |
| bodyPrefix |  | 0 | 0 | 325 | 465124 | 465124 | 0 | 32768 | 1431.1507692307691 |
| note_search |  | 0 | 0 | 0 | None | None | — | None | None |
| docid |  | 0 | 0 | 325 | 882 | 882 | 0 | 3 | 2.713846153846154 |
| __langid |  | 0 | 0 | 325 | 325 | 325 | 0 | 1 | 1 |

### note_search_content

Rows: 325 → 325.

| Column | Type | Not null | PK order | Non-null after | Before value bytes | After value bytes | Byte growth | Max bytes | Mean bytes |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|
| docid | INTEGER | 0 | 1 | 325 | 882 | 882 | 0 | 3 | 2.713846153846154 |
| c0noteId |  | 0 | 0 | 325 | 11700 | 11700 | 0 | 36 | 36 |
| c1title |  | 0 | 0 | 325 | 5876 | 5876 | 0 | 30 | 18.08 |
| c2bodyPrefix |  | 0 | 0 | 325 | 465124 | 465124 | 0 | 32768 | 1431.1507692307691 |

### note_search_segments

Rows: 43 → 43.

| Column | Type | Not null | PK order | Non-null after | Before value bytes | After value bytes | Byte growth | Max bytes | Mean bytes |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|
| blockid | INTEGER | 0 | 1 | 43 | 86 | 86 | 0 | 2 | 2 |
| block | BLOB | 0 | 0 | 43 | 152147 | 152147 | 0 | 7726 | 3538.3023255813955 |

### note_search_segdir

Rows: 31 → 31.

| Column | Type | Not null | PK order | Non-null after | Before value bytes | After value bytes | Byte growth | Max bytes | Mean bytes |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|
| level | INTEGER | 0 | 1 | 31 | 31 | 31 | 0 | 1 | 1 |
| idx | INTEGER | 0 | 2 | 31 | 41 | 41 | 0 | 2 | 1.3225806451612903 |
| start_block | INTEGER | 0 | 0 | 31 | 44 | 44 | 0 | 2 | 1.4193548387096775 |
| leaves_end_block | INTEGER | 0 | 0 | 31 | 44 | 44 | 0 | 2 | 1.4193548387096775 |
| end_block | INTEGER | 0 | 0 | 31 | 185 | 185 | 0 | 8 | 5.967741935483871 |
| root | BLOB | 0 | 0 | 31 | 16827 | 16827 | 0 | 3582 | 542.8064516129032 |

### note_search_docsize

Rows: 325 → 325.

| Column | Type | Not null | PK order | Non-null after | Before value bytes | After value bytes | Byte growth | Max bytes | Mean bytes |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|
| docid | INTEGER | 0 | 1 | 325 | 882 | 882 | 0 | 3 | 2.713846153846154 |
| size | BLOB | 0 | 0 | 325 | 1178 | 1178 | 0 | 4 | 3.624615384615385 |

### note_search_stat

Rows: 1 → 1.

| Column | Type | Not null | PK order | Non-null after | Before value bytes | After value bytes | Byte growth | Max bytes | Mean bytes |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|
| id | INTEGER | 0 | 1 | 1 | 1 | 1 | 0 | 1 | 1 |
| value | BLOB | 0 | 0 | 1 | 12 | 12 | 0 | 12 | 12 |

### trash_entries

Rows: 2 → 2.

| Column | Type | Not null | PK order | Non-null after | Before value bytes | After value bytes | Byte growth | Max bytes | Mean bytes |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|
| itemId | TEXT | 1 | 1 | 2 | 72 | 72 | 0 | 36 | 36 |
| deletedAt | INTEGER | 1 | 0 | 2 | 26 | 26 | 0 | 13 | 13 |
| expiresAt | INTEGER | 1 | 0 | 2 | 26 | 26 | 0 | 13 | 13 |
| undoOnly | INTEGER | 1 | 0 | 2 | 2 | 2 | 0 | 1 | 1 |
| purgeStarted | INTEGER | 1 | 0 | 2 | 2 | 2 | 0 | 1 | 1 |

### link_preview_queue

Rows: 1 → 1.

| Column | Type | Not null | PK order | Non-null after | Before value bytes | After value bytes | Byte growth | Max bytes | Mean bytes |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|
| itemId | TEXT | 1 | 1 | 1 | 36 | 36 | 0 | 36 | 36 |
| url | TEXT | 1 | 0 | 1 | 23 | 23 | 0 | 23 | 23 |
| replaceFallback | INTEGER | 1 | 0 | 1 | 1 | 1 | 0 | 1 | 1 |
| pending | INTEGER | 1 | 0 | 1 | 1 | 1 | 0 | 1 | 1 |
| attempts | INTEGER | 1 | 0 | 1 | 1 | 1 | 0 | 1 | 1 |
| generation | TEXT | 1 | 0 | 1 | 36 | 36 | 0 | 36 | 36 |
| preserveTitle | INTEGER | 1 | 0 | 1 | 1 | 1 | 0 | 1 | 1 |

### trakt_episode_cache

Rows: 0 → 0.

| Column | Type | Not null | PK order | Non-null after | Before value bytes | After value bytes | Byte growth | Max bytes | Mean bytes |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|
| itemId | TEXT | 1 | 1 | 0 | None | None | — | None | None |
| season | INTEGER | 1 | 2 | 0 | None | None | — | None | None |
| number | INTEGER | 1 | 3 | 0 | None | None | — | None | None |
| title | TEXT | 0 | 0 | 0 | None | None | — | None | None |
| overview | TEXT | 0 | 0 | 0 | None | None | — | None | None |
| airDate | TEXT | 0 | 0 | 0 | None | None | — | None | None |
| runtime | INTEGER | 0 | 0 | 0 | None | None | — | None | None |
| rating | REAL | 0 | 0 | 0 | None | None | — | None | None |
| thumbnailUrl | TEXT | 0 | 0 | 0 | None | None | — | None | None |
| playbackProgress | REAL | 0 | 0 | 0 | None | None | — | None | None |

### trakt_outbox

Rows: 0 → 0.

| Column | Type | Not null | PK order | Non-null after | Before value bytes | After value bytes | Byte growth | Max bytes | Mean bytes |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|
| key | TEXT | 1 | 1 | 0 | None | None | — | None | None |
| session | TEXT | 1 | 0 | 0 | None | None | — | None | None |
| itemId | TEXT | 1 | 0 | 0 | None | None | — | None | None |
| action | TEXT | 1 | 0 | 0 | None | None | — | None | None |
| payload | TEXT | 1 | 0 | 0 | None | None | — | None | None |
| generation | TEXT | 1 | 0 | 0 | None | None | — | None | None |
| created | INTEGER | 1 | 0 | 0 | None | None | — | None | None |

### media_tombstones

Rows: 0 → 0.

| Column | Type | Not null | PK order | Non-null after | Before value bytes | After value bytes | Byte growth | Max bytes | Mean bytes |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|
| key | TEXT | 1 | 1 | 0 | None | None | — | None | None |
| groupId | TEXT | 1 | 0 | 0 | None | None | — | None | None |
| kind | TEXT | 1 | 0 | 0 | None | None | — | None | None |
| provider | TEXT | 1 | 0 | 0 | None | None | — | None | None |
| providerId | TEXT | 1 | 0 | 0 | None | None | — | None | None |
| deletedAt | INTEGER | 1 | 0 | 0 | None | None | — | None | None |

### note_chunks

Rows: 332 → 332.

| Column | Type | Not null | PK order | Non-null after | Before value bytes | After value bytes | Byte growth | Max bytes | Mean bytes |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|
| id | INTEGER | 1 | 1 | 332 | 888 | 888 | 0 | 3 | 2.674698795180723 |
| digest | BLOB | 1 | 0 | 332 | 10624 | 10624 | 0 | 32 | 32 |
| data | BLOB | 1 | 0 | 332 | 899255 | 899255 | 0 | 65536 | 2708.5993975903616 |

### note_nodes

Rows: 349 → 349.

| Column | Type | Not null | PK order | Non-null after | Before value bytes | After value bytes | Byte growth | Max bytes | Mean bytes |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|
| id | INTEGER | 1 | 1 | 349 | 939 | 939 | 0 | 3 | 2.69054441260745 |
| left | INTEGER | 1 | 0 | 349 | 360 | 360 | 0 | 3 | 1.0315186246418337 |
| right | INTEGER | 1 | 0 | 349 | 364 | 364 | 0 | 3 | 1.0429799426934097 |
| chunk | INTEGER | 1 | 0 | 349 | 905 | 905 | 0 | 3 | 2.5931232091690544 |
| offset | INTEGER | 1 | 0 | 349 | 350 | 350 | 0 | 2 | 1.002865329512894 |
| length | INTEGER | 1 | 0 | 349 | 1212 | 1212 | 0 | 5 | 3.4727793696275073 |
| bytes | INTEGER | 1 | 0 | 349 | 1281 | 1281 | 0 | 6 | 3.670487106017192 |
| height | INTEGER | 1 | 0 | 349 | 349 | 349 | 0 | 1 | 1 |
| digest | BLOB | 1 | 0 | 349 | 11168 | 11168 | 0 | 32 | 32 |

### note_roots

Rows: 326 → 652.

| Column | Type | Not null | PK order | Non-null after | Before value bytes | After value bytes | Byte growth | Max bytes | Mean bytes |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|
| owner | TEXT | 1 | 1 | 652 | 20864 | 24024 | 3160 | 64 | 36.84662576687116 |
| hash | TEXT | 1 | 2 | 652 | 20864 | 41728 | 20864 | 64 | 64 |
| root | INTEGER | 1 | 0 | 652 | 895 | 1790 | 895 | 3 | 2.745398773006135 |
| bytes | INTEGER | 1 | 0 | 652 | 1164 | 2328 | 1164 | 6 | 3.5705521472392636 |
| preview | TEXT | 1 | 0 | 652 | 64708 | 129416 | 64708 | 207 | 198.49079754601226 |
| created | INTEGER | 1 | 0 | 652 | 4238 | 8476 | 4238 | 13 | 13 |
| staged | INTEGER | 1 | 0 | 652 | 326 | 652 | 326 | 1 | 1 |

### note_history_state

Rows: 6 → 6.

| Column | Type | Not null | PK order | Non-null after | Before value bytes | After value bytes | Byte growth | Max bytes | Mean bytes |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|
| noteId | TEXT | 1 | 1 | 6 | 216 | 216 | 0 | 36 | 36 |
| state | TEXT | 1 | 0 | 6 | 821 | 821 | 0 | 656 | 136.83333333333334 |

### trakt_playback_cache

Rows: 0 → 0.

| Column | Type | Not null | PK order | Non-null after | Before value bytes | After value bytes | Byte growth | Max bytes | Mean bytes |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|
| session | TEXT | 1 | 1 | 0 | None | None | — | None | None |
| key | TEXT | 1 | 2 | 0 | None | None | — | None | None |
| kind | TEXT | 1 | 0 | 0 | None | None | — | None | None |
| traktId | INTEGER | 0 | 0 | 0 | None | None | — | None | None |
| tmdbId | INTEGER | 0 | 0 | 0 | None | None | — | None | None |
| imdbId | TEXT | 0 | 0 | 0 | None | None | — | None | None |
| season | INTEGER | 0 | 0 | 0 | None | None | — | None | None |
| episode | INTEGER | 0 | 0 | 0 | None | None | — | None | None |
| progress | REAL | 1 | 0 | 0 | None | None | — | None | None |
| pausedAt | TEXT | 0 | 0 | 0 | None | None | — | None | None |

### backup_runtime

Rows: 1 → 1.

| Column | Type | Not null | PK order | Non-null after | Before value bytes | After value bytes | Byte growth | Max bytes | Mean bytes |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|
| id | INTEGER | 0 | 1 | 1 | 1 | 1 | 0 | 1 | 1 |
| enabled | INTEGER | 1 | 0 | 1 | 1 | 1 | 0 | 1 | 1 |

### backup_events

Rows: 0 → 512.

| Column | Type | Not null | PK order | Non-null after | Before value bytes | After value bytes | Byte growth | Max bytes | Mean bytes |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|
| sequence | INTEGER | 0 | 1 | 512 | None | 1428 | 1428 | 3 | 2.7890625 |
| kind | TEXT | 1 | 0 | 512 | None | 2058 | 2058 | 6 | 4.01953125 |
| entityId | TEXT | 1 | 0 | 512 | None | 18064 | 18064 | 36 | 35.28125 |
| operation | TEXT | 1 | 0 | 512 | None | 2048 | 2048 | 4 | 4 |

### backup_item_versions

Rows: 0 → 507.

| Column | Type | Not null | PK order | Non-null after | Before value bytes | After value bytes | Byte growth | Max bytes | Mean bytes |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|
| sequence | INT | 0 | 0 | 507 | None | 1413 | 1413 | 3 | 2.78698224852071 |
| id | TEXT | 0 | 0 | 507 | None | 18026 | 18026 | 36 | 35.55424063116371 |
| type | TEXT | 0 | 0 | 507 | None | 2109 | 2109 | 5 | 4.159763313609467 |
| title | TEXT | 0 | 0 | 507 | None | 9188 | 9188 | 45 | 18.122287968441814 |
| content | TEXT | 0 | 0 | 507 | None | 12016 | 12016 | 329 | 23.700197238658777 |
| timestamp | INT | 0 | 0 | 507 | None | 6591 | 6591 | 13 | 13 |
| foldersJson | TEXT | 0 | 0 | 507 | None | 7736 | 7736 | 20 | 15.258382642998027 |
| extractedText | TEXT | 0 | 0 | 5 | None | 917 | 917 | 312 | 183.4 |
| thumbnailPath | TEXT | 0 | 0 | 81 | None | 6590 | 6590 | 96 | 81.35802469135803 |
| orderIndex | REAL | 0 | 0 | 507 | None | 7605 | 7605 | 15 | 15 |
| isSynced | INT | 0 | 0 | 507 | None | 507 | 507 | 1 | 1 |
| linkTitle | TEXT | 0 | 0 | 101 | None | 2495 | 2495 | 25 | 24.702970297029704 |
| linkDescription | TEXT | 0 | 0 | 100 | None | 5286 | 5286 | 147 | 52.86 |
| linkImage | TEXT | 0 | 0 | 1 | None | 50 | 50 | 50 | 50 |
| isBackedUp | INT | 0 | 0 | 507 | None | 507 | 507 | 1 | 1 |
| sizeBytes | INT | 0 | 0 | 507 | None | 1698 | 1698 | 6 | 3.3491124260355027 |
| isPendingBackup | INT | 0 | 0 | 507 | None | 507 | 507 | 1 | 1 |
| isUnavailable | INT | 0 | 0 | 507 | None | 507 | 507 | 1 | 1 |
| mediaType | TEXT | 0 | 0 | 10 | None | 35 | 35 | 5 | 3.5 |
| watchStatus | TEXT | 0 | 0 | 10 | None | 110 | 110 | 13 | 11 |
| genresJson | TEXT | 0 | 0 | 507 | None | 1317 | 1317 | 53 | 2.5976331360946747 |
| watchProvidersJson | TEXT | 0 | 0 | 507 | None | 10398 | 10398 | 4168 | 20.50887573964497 |
| trailerUrl | TEXT | 0 | 0 | 4 | None | 172 | 172 | 43 | 43 |
| backdropUrl | TEXT | 0 | 0 | 10 | None | 635 | 635 | 64 | 63.5 |
| releaseYear | TEXT | 0 | 0 | 10 | None | 40 | 40 | 4 | 4 |
| rating | REAL | 0 | 0 | 10 | None | 46 | 46 | 5 | 4.6 |
| runtime | INT | 0 | 0 | 5 | None | 15 | 15 | 3 | 3 |
| tagline | TEXT | 0 | 0 | 10 | None | 323 | 323 | 59 | 32.3 |
| budget | INT | 0 | 0 | 5 | None | 41 | 41 | 9 | 8.2 |
| revenue | INT | 0 | 0 | 5 | None | 45 | 45 | 9 | 9 |
| status | TEXT | 0 | 0 | 10 | None | 65 | 65 | 8 | 6.5 |
| productionCompaniesJson | TEXT | 0 | 0 | 507 | None | 1895 | 1895 | 124 | 3.73767258382643 |
| isArchived | INT | 0 | 0 | 507 | None | 507 | 507 | 1 | 1 |
| updatedAt | INT | 0 | 0 | 507 | None | 6591 | 6591 | 13 | 13 |
| isDeleted | INT | 0 | 0 | 507 | None | 507 | 507 | 1 | 1 |
| traktId | INT | 0 | 0 | 0 | None | None | — | None | None |
| tmdbId | INT | 0 | 0 | 4 | None | 15 | 15 | 4 | 3.75 |
| imdbId | TEXT | 0 | 0 | 4 | None | 36 | 36 | 9 | 9 |
| userRating | INT | 0 | 0 | 1 | None | 1 | 1 | 1 | 1 |
| lastWatchedAt | INT | 0 | 0 | 0 | None | None | — | None | None |
| showProgressJson | TEXT | 0 | 0 | 4 | None | 14684 | 14684 | 5726 | 3671 |
| bodyLocation | TEXT | 0 | 0 | 507 | None | 2392 | 2392 | 6 | 4.717948717948718 |
| contentHash | TEXT | 0 | 0 | 325 | None | 20800 | 20800 | 64 | 64 |
| byteLength | INT | 0 | 0 | 507 | None | 1343 | 1343 | 6 | 2.648915187376726 |
| formatVersion | INT | 0 | 0 | 507 | None | 507 | 507 | 1 | 1 |
| preview | TEXT | 0 | 0 | 507 | None | 64501 | 64501 | 207 | 127.22090729783038 |
| bodyMissing | INT | 0 | 0 | 507 | None | 507 | 507 | 1 | 1 |
| inWatchlist | INT | 0 | 0 | 507 | None | 507 | 507 | 1 | 1 |
| mediaFactsJson | TEXT | 0 | 0 | 0 | None | None | — | None | None |
| watchStatusOverride | TEXT | 0 | 0 | 0 | None | None | — | None | None |
| historyState | TEXT | 0 | 0 | 6 | None | 821 | 821 | 656 | 136.83333333333334 |

### backup_folder_versions

Rows: 0 → 5.

| Column | Type | Not null | PK order | Non-null after | Before value bytes | After value bytes | Byte growth | Max bytes | Mean bytes |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|
| sequence | INT | 0 | 0 | 5 | None | 15 | 15 | 3 | 3 |
| name | TEXT | 0 | 0 | 5 | None | 38 | 38 | 11 | 7.6 |
| colorHex | TEXT | 0 | 0 | 5 | None | 35 | 35 | 7 | 7 |
| iconName | TEXT | 0 | 0 | 5 | None | 30 | 30 | 9 | 6 |
| isPinned | INT | 0 | 0 | 5 | None | 5 | 5 | 1 | 1 |
| isSynced | INT | 0 | 0 | 5 | None | 5 | 5 | 1 | 1 |
| deleted | INT | 0 | 0 | 5 | None | 5 | 5 | 1 | 1 |

### backup_verified_chunks

Rows: no prior table/baseline → 378.

| Column | Type | Not null | PK order | Non-null after | Before value bytes | After value bytes | Byte growth | Max bytes | Mean bytes |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|
| destination | TEXT | 1 | 1 | 378 | None | 24192 | new table/baseline absent | 64 | 64 |
| id | TEXT | 1 | 2 | 378 | None | 24192 | new table/baseline absent | 64 | 64 |
| hash | TEXT | 1 | 0 | 378 | None | 24192 | new table/baseline absent | 64 | 64 |
| bytes | INTEGER | 1 | 0 | 378 | None | 1378 | new table/baseline absent | 6 | 3.6455026455026456 |
| packed | INTEGER | 1 | 0 | 378 | None | 378 | new table/baseline absent | 1 | 1 |
| proof | TEXT | 1 | 0 | 378 | None | 24192 | new table/baseline absent | 64 | 64 |

### Schema definitions

```sql
CREATE INDEX backup_events_entity ON backup_events(kind,entityId,sequence);
CREATE UNIQUE INDEX backup_folder_version_sequence ON backup_folder_versions(sequence);
CREATE INDEX backup_item_version_id ON backup_item_versions(id,sequence);
CREATE UNIQUE INDEX backup_item_version_sequence ON backup_item_versions(sequence);
CREATE INDEX index_media_tombstones_groupId ON media_tombstones(groupId);
CREATE UNIQUE INDEX index_note_chunks_digest ON note_chunks(digest);
CREATE UNIQUE INDEX index_note_nodes_digest ON note_nodes(digest);
CREATE INDEX `index_saved_items_isArchived` ON `saved_items` (`isArchived`);
CREATE INDEX `index_saved_items_timestamp` ON `saved_items` (`timestamp`);
CREATE INDEX `index_saved_items_tmdbId` ON `saved_items` (`tmdbId`);
CREATE INDEX `index_saved_items_traktId` ON `saved_items` (`traktId`);
CREATE INDEX `index_saved_items_type` ON `saved_items` (`type`);
CREATE INDEX `index_saved_items_updatedAt` ON `saved_items` (`updatedAt`);
CREATE INDEX index_trash_entries_expiresAt ON trash_entries(expiresAt);
CREATE TABLE android_metadata (locale TEXT);
CREATE TABLE backup_events (sequence INTEGER PRIMARY KEY AUTOINCREMENT, kind TEXT NOT NULL, entityId TEXT NOT NULL, operation TEXT NOT NULL DEFAULT 'save');
CREATE TABLE backup_folder_versions(
  sequence INT,
  name TEXT,
  colorHex TEXT,
  iconName TEXT,
  isPinned INT,
  isSynced INT,
  deleted INT
);
CREATE TABLE backup_item_versions(
  sequence INT,
  id TEXT,
  type TEXT,
  title TEXT,
  content TEXT,
  timestamp INT,
  foldersJson TEXT,
  extractedText TEXT,
  thumbnailPath TEXT,
  orderIndex REAL,
  isSynced INT,
  linkTitle TEXT,
  linkDescription TEXT,
  linkImage TEXT,
  isBackedUp INT,
  sizeBytes INT,
  isPendingBackup INT,
  isUnavailable INT,
  mediaType TEXT,
  watchStatus TEXT,
  genresJson TEXT,
  watchProvidersJson TEXT,
  trailerUrl TEXT,
  backdropUrl TEXT,
  releaseYear TEXT,
  rating REAL,
  runtime INT,
  tagline TEXT,
  budget INT,
  revenue INT,
  status TEXT,
  productionCompaniesJson TEXT,
  isArchived INT,
  updatedAt INT,
  isDeleted INT,
  traktId INT,
  tmdbId INT,
  imdbId TEXT,
  userRating INT,
  lastWatchedAt INT,
  showProgressJson TEXT,
  bodyLocation TEXT,
  contentHash TEXT,
  byteLength INT,
  formatVersion INT,
  preview TEXT,
  bodyMissing INT,
  inWatchlist INT,
  mediaFactsJson TEXT,
  watchStatusOverride TEXT,
  historyState TEXT
);
CREATE TABLE backup_runtime (id INTEGER PRIMARY KEY, enabled INTEGER NOT NULL);
CREATE TABLE backup_verified_chunks (destination TEXT NOT NULL, id TEXT NOT NULL, hash TEXT NOT NULL, bytes INTEGER NOT NULL, packed INTEGER NOT NULL, proof TEXT NOT NULL, PRIMARY KEY(destination,id));
CREATE TABLE `custom_folders` (`name` TEXT NOT NULL, `colorHex` TEXT, `iconName` TEXT, `isPinned` INTEGER NOT NULL, `isSynced` INTEGER NOT NULL, PRIMARY KEY(`name`));
CREATE TABLE link_preview_queue (itemId TEXT NOT NULL PRIMARY KEY, url TEXT NOT NULL, replaceFallback INTEGER NOT NULL, pending INTEGER NOT NULL, attempts INTEGER NOT NULL, generation TEXT NOT NULL, preserveTitle INTEGER NOT NULL DEFAULT 0);
CREATE TABLE media_tombstones (`key` TEXT NOT NULL PRIMARY KEY, groupId TEXT NOT NULL, kind TEXT NOT NULL, provider TEXT NOT NULL, providerId TEXT NOT NULL, deletedAt INTEGER NOT NULL);
CREATE TABLE note_chunks (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, digest BLOB NOT NULL, data BLOB NOT NULL);
CREATE TABLE note_history_state (noteId TEXT NOT NULL PRIMARY KEY, state TEXT NOT NULL);
CREATE TABLE note_nodes (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `left` INTEGER NOT NULL, `right` INTEGER NOT NULL, chunk INTEGER NOT NULL, `offset` INTEGER NOT NULL, length INTEGER NOT NULL, bytes INTEGER NOT NULL, height INTEGER NOT NULL, digest BLOB NOT NULL);
CREATE TABLE note_roots (owner TEXT NOT NULL, hash TEXT NOT NULL, root INTEGER NOT NULL, bytes INTEGER NOT NULL, preview TEXT NOT NULL, created INTEGER NOT NULL, staged INTEGER NOT NULL, PRIMARY KEY(owner,hash));
CREATE VIRTUAL TABLE `note_search` USING FTS4(`noteId` TEXT NOT NULL, `title` TEXT NOT NULL, `bodyPrefix` TEXT NOT NULL, tokenize=unicode61);
CREATE TABLE 'note_search_content'(docid INTEGER PRIMARY KEY, 'c0noteId', 'c1title', 'c2bodyPrefix');
CREATE TABLE 'note_search_docsize'(docid INTEGER PRIMARY KEY, size BLOB);
CREATE TABLE 'note_search_segdir'(level INTEGER,idx INTEGER,start_block INTEGER,leaves_end_block INTEGER,end_block INTEGER,root BLOB,PRIMARY KEY(level, idx));
CREATE TABLE 'note_search_segments'(blockid INTEGER PRIMARY KEY, block BLOB);
CREATE TABLE 'note_search_stat'(id INTEGER PRIMARY KEY, value BLOB);
CREATE TABLE room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT);
CREATE TABLE `saved_items` (`id` TEXT NOT NULL, `type` TEXT NOT NULL, `title` TEXT NOT NULL, `content` TEXT NOT NULL, `timestamp` INTEGER NOT NULL, `foldersJson` TEXT NOT NULL, `extractedText` TEXT, `thumbnailPath` TEXT, `orderIndex` REAL NOT NULL, `isSynced` INTEGER NOT NULL, `linkTitle` TEXT, `linkDescription` TEXT, `linkImage` TEXT, `isBackedUp` INTEGER NOT NULL, `sizeBytes` INTEGER NOT NULL, `isPendingBackup` INTEGER NOT NULL, `isUnavailable` INTEGER NOT NULL, `mediaType` TEXT, `watchStatus` TEXT, `genresJson` TEXT NOT NULL, `watchProvidersJson` TEXT NOT NULL, `trailerUrl` TEXT, `backdropUrl` TEXT, `releaseYear` TEXT, `rating` REAL, `runtime` INTEGER, `tagline` TEXT, `budget` INTEGER, `revenue` INTEGER, `status` TEXT, `productionCompaniesJson` TEXT NOT NULL, `isArchived` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `isDeleted` INTEGER NOT NULL, `traktId` INTEGER DEFAULT NULL, `tmdbId` INTEGER DEFAULT NULL, `imdbId` TEXT DEFAULT NULL, `userRating` INTEGER DEFAULT NULL, `lastWatchedAt` INTEGER DEFAULT NULL, `showProgressJson` TEXT DEFAULT NULL, bodyLocation TEXT NOT NULL DEFAULT 'INLINE', contentHash TEXT DEFAULT NULL, byteLength INTEGER NOT NULL DEFAULT 0, formatVersion INTEGER NOT NULL DEFAULT 0, preview TEXT NOT NULL DEFAULT '', bodyMissing INTEGER NOT NULL DEFAULT 0, inWatchlist INTEGER NOT NULL DEFAULT 0, `mediaFactsJson` TEXT, `watchStatusOverride` TEXT, PRIMARY KEY(`id`));
CREATE TABLE trakt_episode_cache (itemId TEXT NOT NULL, season INTEGER NOT NULL, number INTEGER NOT NULL, title TEXT, overview TEXT, airDate TEXT, runtime INTEGER, rating REAL, `thumbnailUrl` TEXT, `playbackProgress` REAL, PRIMARY KEY(itemId, season, number));
CREATE TABLE trakt_outbox (`key` TEXT NOT NULL PRIMARY KEY, session TEXT NOT NULL, itemId TEXT NOT NULL, action TEXT NOT NULL, payload TEXT NOT NULL, generation TEXT NOT NULL, created INTEGER NOT NULL);
CREATE TABLE trakt_playback_cache (session TEXT NOT NULL, `key` TEXT NOT NULL, kind TEXT NOT NULL, traktId INTEGER, tmdbId INTEGER, imdbId TEXT, season INTEGER, episode INTEGER, progress REAL NOT NULL, pausedAt TEXT, PRIMARY KEY(session, `key`));
CREATE TABLE trash_entries (itemId TEXT NOT NULL PRIMARY KEY, deletedAt INTEGER NOT NULL, expiresAt INTEGER NOT NULL, undoOnly INTEGER NOT NULL, purgeStarted INTEGER NOT NULL);
CREATE TRIGGER backup_folder_delete AFTER DELETE ON custom_folders WHEN (SELECT enabled FROM backup_runtime WHERE id=1)=1 BEGIN INSERT INTO backup_events(kind,entityId) VALUES('folder',OLD.name); INSERT INTO backup_folder_versions VALUES((SELECT max(sequence) FROM backup_events),OLD.`name`,OLD.`colorHex`,OLD.`iconName`,OLD.`isPinned`,OLD.`isSynced`,1); END;
CREATE TRIGGER backup_folder_insert AFTER INSERT ON custom_folders WHEN (SELECT enabled FROM backup_runtime WHERE id=1)=1 BEGIN INSERT INTO backup_events(kind,entityId) VALUES('folder',NEW.name); INSERT INTO backup_folder_versions VALUES((SELECT max(sequence) FROM backup_events),NEW.`name`,NEW.`colorHex`,NEW.`iconName`,NEW.`isPinned`,NEW.`isSynced`,0); END;
CREATE TRIGGER backup_folder_update AFTER UPDATE ON custom_folders WHEN (SELECT enabled FROM backup_runtime WHERE id=1)=1 BEGIN INSERT INTO backup_events(kind,entityId) VALUES('folder',NEW.name); INSERT INTO backup_folder_versions VALUES((SELECT max(sequence) FROM backup_events),NEW.`name`,NEW.`colorHex`,NEW.`iconName`,NEW.`isPinned`,NEW.`isSynced`,0); END;
CREATE TRIGGER backup_history_delete AFTER DELETE ON note_history_state WHEN (SELECT enabled FROM backup_runtime WHERE id=1)=1 BEGIN UPDATE saved_items SET updatedAt=updatedAt WHERE id=OLD.noteId; END;
CREATE TRIGGER backup_history_insert AFTER INSERT ON note_history_state WHEN (SELECT enabled FROM backup_runtime WHERE id=1)=1 BEGIN UPDATE saved_items SET updatedAt=updatedAt WHERE id=NEW.noteId; END;
CREATE TRIGGER backup_history_update AFTER UPDATE ON note_history_state WHEN (SELECT enabled FROM backup_runtime WHERE id=1)=1 BEGIN UPDATE saved_items SET updatedAt=updatedAt WHERE id=NEW.noteId; END;
CREATE TRIGGER backup_item_delete AFTER DELETE ON saved_items WHEN (SELECT enabled FROM backup_runtime WHERE id=1)=1 BEGIN INSERT INTO backup_events(kind,entityId,operation) VALUES('item',OLD.id,'delete'); INSERT INTO backup_item_versions VALUES((SELECT max(sequence) FROM backup_events),OLD.`id`,OLD.`type`,OLD.`title`,OLD.`content`,OLD.`timestamp`,OLD.`foldersJson`,OLD.`extractedText`,OLD.`thumbnailPath`,OLD.`orderIndex`,OLD.`isSynced`,OLD.`linkTitle`,OLD.`linkDescription`,OLD.`linkImage`,OLD.`isBackedUp`,OLD.`sizeBytes`,OLD.`isPendingBackup`,OLD.`isUnavailable`,OLD.`mediaType`,OLD.`watchStatus`,OLD.`genresJson`,OLD.`watchProvidersJson`,OLD.`trailerUrl`,OLD.`backdropUrl`,OLD.`releaseYear`,OLD.`rating`,OLD.`runtime`,OLD.`tagline`,OLD.`budget`,OLD.`revenue`,OLD.`status`,OLD.`productionCompaniesJson`,OLD.`isArchived`,OLD.`updatedAt`,1,OLD.`traktId`,OLD.`tmdbId`,OLD.`imdbId`,OLD.`userRating`,OLD.`lastWatchedAt`,OLD.`showProgressJson`,OLD.`bodyLocation`,OLD.`contentHash`,OLD.`byteLength`,OLD.`formatVersion`,OLD.`preview`,OLD.`bodyMissing`,OLD.`inWatchlist`,OLD.`mediaFactsJson`,OLD.`watchStatusOverride`,(SELECT state FROM note_history_state WHERE noteId=OLD.id)); INSERT OR IGNORE INTO note_roots(owner,hash,root,bytes,preview,created,staged) SELECT 'backup:'||(SELECT max(sequence) FROM backup_events),hash,root,bytes,OLD.preview,created,0 FROM note_roots WHERE hash=OLD.contentHash LIMIT 1; INSERT OR IGNORE INTO note_roots(owner,hash,root,bytes,preview,created,staged) SELECT 'backup:'||(SELECT max(sequence) FROM backup_events),hash,root,bytes,preview,created,0 FROM note_roots WHERE (SELECT state FROM note_history_state WHERE noteId=OLD.id) IS NOT NULL AND instr((SELECT state FROM note_history_state WHERE noteId=OLD.id),hash)>0 AND owner NOT LIKE 'backup:%'; END;
CREATE TRIGGER backup_item_insert AFTER INSERT ON saved_items WHEN (SELECT enabled FROM backup_runtime WHERE id=1)=1 BEGIN INSERT INTO backup_events(kind,entityId,operation) VALUES('item',NEW.id,'save'); INSERT INTO backup_item_versions VALUES((SELECT max(sequence) FROM backup_events),NEW.`id`,NEW.`type`,NEW.`title`,NEW.`content`,NEW.`timestamp`,NEW.`foldersJson`,NEW.`extractedText`,NEW.`thumbnailPath`,NEW.`orderIndex`,NEW.`isSynced`,NEW.`linkTitle`,NEW.`linkDescription`,NEW.`linkImage`,NEW.`isBackedUp`,NEW.`sizeBytes`,NEW.`isPendingBackup`,NEW.`isUnavailable`,NEW.`mediaType`,NEW.`watchStatus`,NEW.`genresJson`,NEW.`watchProvidersJson`,NEW.`trailerUrl`,NEW.`backdropUrl`,NEW.`releaseYear`,NEW.`rating`,NEW.`runtime`,NEW.`tagline`,NEW.`budget`,NEW.`revenue`,NEW.`status`,NEW.`productionCompaniesJson`,NEW.`isArchived`,NEW.`updatedAt`,NEW.`isDeleted`,NEW.`traktId`,NEW.`tmdbId`,NEW.`imdbId`,NEW.`userRating`,NEW.`lastWatchedAt`,NEW.`showProgressJson`,NEW.`bodyLocation`,NEW.`contentHash`,NEW.`byteLength`,NEW.`formatVersion`,NEW.`preview`,NEW.`bodyMissing`,NEW.`inWatchlist`,NEW.`mediaFactsJson`,NEW.`watchStatusOverride`,(SELECT state FROM note_history_state WHERE noteId=NEW.id)); INSERT OR IGNORE INTO note_roots(owner,hash,root,bytes,preview,created,staged) SELECT 'backup:'||(SELECT max(sequence) FROM backup_events),hash,root,bytes,NEW.preview,created,0 FROM note_roots WHERE hash=NEW.contentHash LIMIT 1; INSERT OR IGNORE INTO note_roots(owner,hash,root,bytes,preview,created,staged) SELECT 'backup:'||(SELECT max(sequence) FROM backup_events),hash,root,bytes,preview,created,0 FROM note_roots WHERE (SELECT state FROM note_history_state WHERE noteId=NEW.id) IS NOT NULL AND instr((SELECT state FROM note_history_state WHERE noteId=NEW.id),hash)>0 AND owner NOT LIKE 'backup:%'; END;
CREATE TRIGGER backup_item_update AFTER UPDATE ON saved_items WHEN (SELECT enabled FROM backup_runtime WHERE id=1)=1 BEGIN INSERT INTO backup_events(kind,entityId,operation) VALUES('item',NEW.id,'save'); INSERT INTO backup_item_versions VALUES((SELECT max(sequence) FROM backup_events),NEW.`id`,NEW.`type`,NEW.`title`,NEW.`content`,NEW.`timestamp`,NEW.`foldersJson`,NEW.`extractedText`,NEW.`thumbnailPath`,NEW.`orderIndex`,NEW.`isSynced`,NEW.`linkTitle`,NEW.`linkDescription`,NEW.`linkImage`,NEW.`isBackedUp`,NEW.`sizeBytes`,NEW.`isPendingBackup`,NEW.`isUnavailable`,NEW.`mediaType`,NEW.`watchStatus`,NEW.`genresJson`,NEW.`watchProvidersJson`,NEW.`trailerUrl`,NEW.`backdropUrl`,NEW.`releaseYear`,NEW.`rating`,NEW.`runtime`,NEW.`tagline`,NEW.`budget`,NEW.`revenue`,NEW.`status`,NEW.`productionCompaniesJson`,NEW.`isArchived`,NEW.`updatedAt`,NEW.`isDeleted`,NEW.`traktId`,NEW.`tmdbId`,NEW.`imdbId`,NEW.`userRating`,NEW.`lastWatchedAt`,NEW.`showProgressJson`,NEW.`bodyLocation`,NEW.`contentHash`,NEW.`byteLength`,NEW.`formatVersion`,NEW.`preview`,NEW.`bodyMissing`,NEW.`inWatchlist`,NEW.`mediaFactsJson`,NEW.`watchStatusOverride`,(SELECT state FROM note_history_state WHERE noteId=NEW.id)); INSERT OR IGNORE INTO note_roots(owner,hash,root,bytes,preview,created,staged) SELECT 'backup:'||(SELECT max(sequence) FROM backup_events),hash,root,bytes,NEW.preview,created,0 FROM note_roots WHERE hash=NEW.contentHash LIMIT 1; INSERT OR IGNORE INTO note_roots(owner,hash,root,bytes,preview,created,staged) SELECT 'backup:'||(SELECT max(sequence) FROM backup_events),hash,root,bytes,preview,created,0 FROM note_roots WHERE (SELECT state FROM note_history_state WHERE noteId=NEW.id) IS NOT NULL AND instr((SELECT state FROM note_history_state WHERE noteId=NEW.id),hash)>0 AND owner NOT LIKE 'backup:%'; END;
```

## screening_learning.db

Database file: 36864 → 36864 bytes. WAL: 78312 → 78312 bytes. SHM after: 32768 bytes.

- PRAGMA page_size: [{'page_size': 4096}]
- PRAGMA page_count: [{'page_count': 26}]
- PRAGMA freelist_count: [{'freelist_count': 0}]
- PRAGMA journal_mode: [{'journal_mode': 'wal'}]
- PRAGMA user_version: [{'user_version': 3}]

### Page allocation by table/index

| Object | Pages | Allocated bytes | Payload bytes | Unused bytes |
|---|---:|---:|---:|---:|
| android_metadata | 1 | 4096 | 7 | 4077 |
| deliveries | 1 | 4096 | 0 | 4088 |
| feedback | 1 | 4096 | 0 | 4088 |
| screening_daily | 1 | 4096 | 0 | 4088 |
| signals | 1 | 4096 | 1278 | 2765 |
| sqlite_autoindex_deliveries_1 | 1 | 4096 | 0 | 4088 |
| sqlite_autoindex_signals_1 | 1 | 4096 | 174 | 3884 |
| sqlite_autoindex_taste_aliases_1 | 1 | 4096 | 0 | 4088 |
| sqlite_autoindex_taste_ignored_1 | 1 | 4096 | 0 | 4088 |
| sqlite_autoindex_taste_imports_1 | 1 | 4096 | 0 | 4088 |
| sqlite_autoindex_taste_publications_1 | 1 | 4096 | 0 | 4088 |
| sqlite_autoindex_taste_reactions_1 | 1 | 4096 | 0 | 4088 |
| sqlite_autoindex_taste_surface_heads_1 | 1 | 4096 | 0 | 4088 |
| sqlite_autoindex_taste_titles_1 | 1 | 4096 | 0 | 4088 |
| sqlite_schema | 1 | 4096 | 2692 | 1192 |
| sqlite_sequence | 1 | 4096 | 0 | 4088 |
| taste_alias_owner | 1 | 4096 | 0 | 4088 |
| taste_aliases | 1 | 4096 | 0 | 4088 |
| taste_history | 1 | 4096 | 0 | 4088 |
| taste_ignored | 1 | 4096 | 0 | 4088 |
| taste_imports | 1 | 4096 | 0 | 4088 |
| taste_publications | 1 | 4096 | 0 | 4088 |
| taste_reactions | 1 | 4096 | 0 | 4088 |
| taste_surface_heads | 1 | 4096 | 0 | 4088 |
| taste_titles | 1 | 4096 | 0 | 4088 |

### android_metadata

Rows: 1 → 1.

| Column | Type | Not null | PK order | Non-null after | Before value bytes | After value bytes | Byte growth | Max bytes | Mean bytes |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|
| locale | TEXT | 0 | 0 | 1 | 5 | 5 | 0 | 5 | 5 |

### signals

Rows: 10 → 10.

| Column | Type | Not null | PK order | Non-null after | Before value bytes | After value bytes | Byte growth | Max bytes | Mean bytes |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|
| k | TEXT | 0 | 1 | 10 | 134 | 134 | 0 | 17 | 13.4 |
| item_id | TEXT | 1 | 0 | 10 | 134 | 134 | 0 | 17 | 13.4 |
| data | TEXT | 1 | 0 | 10 | 890 | 890 | 0 | 89 | 89 |
| at | INTEGER | 1 | 0 | 10 | 130 | 130 | 0 | 13 | 13 |

### feedback

Rows: 0 → 0.

| Column | Type | Not null | PK order | Non-null after | Before value bytes | After value bytes | Byte growth | Max bytes | Mean bytes |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|
| k | TEXT | 1 | 0 | 0 | None | None | — | None | None |
| kind | TEXT | 1 | 0 | 0 | None | None | — | None | None |
| at | INTEGER | 1 | 0 | 0 | None | None | — | None | None |
| genres | TEXT | 1 | 0 | 0 | None | None | — | None | None |
| origin | TEXT | 0 | 0 | 0 | None | None | — | None | None |
| title | TEXT | 0 | 0 | 0 | None | None | — | None | None |
| item_id | TEXT | 0 | 0 | 0 | None | None | — | None | None |

### deliveries

Rows: 0 → 0.

| Column | Type | Not null | PK order | Non-null after | Before value bytes | After value bytes | Byte growth | Max bytes | Mean bytes |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|
| token | TEXT | 0 | 1 | 0 | None | None | — | None | None |
| k | TEXT | 1 | 0 | 0 | None | None | — | None | None |
| item_id | TEXT | 1 | 0 | 0 | None | None | — | None | None |
| at | INTEGER | 1 | 0 | 0 | None | None | — | None | None |
| answered | INTEGER | 1 | 0 | 0 | None | None | — | None | None |
| posted | INTEGER | 1 | 0 | 0 | None | None | — | None | None |
| day | TEXT | 1 | 0 | 0 | None | None | — | None | None |
| daily | INTEGER | 1 | 0 | 0 | None | None | — | None | None |
| trace | TEXT | 0 | 0 | 0 | None | None | — | None | None |
| published_at | INTEGER | 0 | 0 | 0 | None | None | — | None | None |

### taste_aliases

Rows: 0 → 0.

| Column | Type | Not null | PK order | Non-null after | Before value bytes | After value bytes | Byte growth | Max bytes | Mean bytes |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|
| alias | TEXT | 0 | 1 | 0 | None | None | — | None | None |
| k | TEXT | 1 | 0 | 0 | None | None | — | None | None |

### taste_titles

Rows: 0 → 0.

| Column | Type | Not null | PK order | Non-null after | Before value bytes | After value bytes | Byte growth | Max bytes | Mean bytes |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|
| k | TEXT | 0 | 1 | 0 | None | None | — | None | None |
| item_id | TEXT | 1 | 0 | 0 | None | None | — | None | None |
| title | TEXT | 1 | 0 | 0 | None | None | — | None | None |
| rating | INTEGER | 0 | 0 | 0 | None | None | — | None | None |
| rating_at | INTEGER | 0 | 0 | 0 | None | None | — | None | None |

### taste_reactions

Rows: 0 → 0.

| Column | Type | Not null | PK order | Non-null after | Before value bytes | After value bytes | Byte growth | Max bytes | Mean bytes |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|
| k | TEXT | 0 | 1 | 0 | None | None | — | None | None |
| value | TEXT | 0 | 0 | 0 | None | None | — | None | None |
| at | INTEGER | 0 | 0 | 0 | None | None | — | None | None |
| origin | TEXT | 1 | 0 | 0 | None | None | — | None | None |
| revision | INTEGER | 1 | 0 | 0 | None | None | — | None | None |

### taste_imports

Rows: 0 → 0.

| Column | Type | Not null | PK order | Non-null after | Before value bytes | After value bytes | Byte growth | Max bytes | Mean bytes |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|
| id | TEXT | 0 | 1 | 0 | None | None | — | None | None |

### taste_ignored

Rows: 0 → 0.

| Column | Type | Not null | PK order | Non-null after | Before value bytes | After value bytes | Byte growth | Max bytes | Mean bytes |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|
| id | TEXT | 0 | 1 | 0 | None | None | — | None | None |

### taste_history

Rows: 0 → 0.

| Column | Type | Not null | PK order | Non-null after | Before value bytes | After value bytes | Byte growth | Max bytes | Mean bytes |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|
| id | INTEGER | 0 | 1 | 0 | None | None | — | None | None |
| k | TEXT | 1 | 0 | 0 | None | None | — | None | None |
| title | TEXT | 0 | 0 | 0 | None | None | — | None | None |
| action | TEXT | 1 | 0 | 0 | None | None | — | None | None |
| value | TEXT | 0 | 0 | 0 | None | None | — | None | None |
| previous | TEXT | 0 | 0 | 0 | None | None | — | None | None |
| origin | TEXT | 1 | 0 | 0 | None | None | — | None | None |
| at | INTEGER | 0 | 0 | 0 | None | None | — | None | None |

### taste_publications

Rows: 0 → 0.

| Column | Type | Not null | PK order | Non-null after | Before value bytes | After value bytes | Byte growth | Max bytes | Mean bytes |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|
| id | TEXT | 0 | 1 | 0 | None | None | — | None | None |
| surface | TEXT | 1 | 0 | 0 | None | None | — | None | None |
| source | TEXT | 1 | 0 | 0 | None | None | — | None | None |
| k | TEXT | 1 | 0 | 0 | None | None | — | None | None |
| item_id | TEXT | 1 | 0 | 0 | None | None | — | None | None |
| title | TEXT | 1 | 0 | 0 | None | None | — | None | None |
| at | INTEGER | 1 | 0 | 0 | None | None | — | None | None |
| data | TEXT | 0 | 0 | 0 | None | None | — | None | None |
| mode | TEXT | 1 | 0 | 0 | None | None | — | None | None |
| reason | TEXT | 0 | 0 | 0 | None | None | — | None | None |

### taste_surface_heads

Rows: 0 → 0.

| Column | Type | Not null | PK order | Non-null after | Before value bytes | After value bytes | Byte growth | Max bytes | Mean bytes |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|
| surface | TEXT | 0 | 1 | 0 | None | None | — | None | None |
| id | TEXT | 1 | 0 | 0 | None | None | — | None | None |

### Schema definitions

```sql
CREATE UNIQUE INDEX screening_daily ON deliveries(day) WHERE daily = 1;
CREATE INDEX taste_alias_owner ON taste_aliases(k);
CREATE TABLE android_metadata (locale TEXT);
CREATE TABLE deliveries (token TEXT PRIMARY KEY, k TEXT NOT NULL, item_id TEXT NOT NULL, at INTEGER NOT NULL, answered INTEGER NOT NULL, posted INTEGER NOT NULL DEFAULT 0, day TEXT NOT NULL, daily INTEGER NOT NULL, trace TEXT, published_at INTEGER);
CREATE TABLE feedback (k TEXT NOT NULL, kind TEXT NOT NULL, at INTEGER NOT NULL, genres TEXT NOT NULL, origin TEXT, title TEXT, item_id TEXT);
CREATE TABLE signals (k TEXT PRIMARY KEY, item_id TEXT NOT NULL, data TEXT NOT NULL, at INTEGER NOT NULL);
CREATE TABLE taste_aliases (alias TEXT PRIMARY KEY, k TEXT NOT NULL);
CREATE TABLE taste_history (id INTEGER PRIMARY KEY AUTOINCREMENT, k TEXT NOT NULL, title TEXT, action TEXT NOT NULL, value TEXT, previous TEXT, origin TEXT NOT NULL, at INTEGER);
CREATE TABLE taste_ignored (id TEXT PRIMARY KEY);
CREATE TABLE taste_imports (id TEXT PRIMARY KEY);
CREATE TABLE taste_publications (id TEXT PRIMARY KEY, surface TEXT NOT NULL, source TEXT NOT NULL, k TEXT NOT NULL, item_id TEXT NOT NULL, title TEXT NOT NULL, at INTEGER NOT NULL, data TEXT, mode TEXT NOT NULL, reason TEXT);
CREATE TABLE taste_reactions (k TEXT PRIMARY KEY, value TEXT, at INTEGER, origin TEXT NOT NULL, revision INTEGER NOT NULL);
CREATE TABLE taste_surface_heads (surface TEXT PRIMARY KEY, id TEXT NOT NULL);
CREATE TABLE taste_titles (k TEXT PRIMARY KEY, item_id TEXT NOT NULL, title TEXT NOT NULL, rating INTEGER, rating_at INTEGER);
```

## androidx.work.workdb

Database file: unmeasured → 106496 bytes. WAL: unmeasured → 436752 bytes. SHM after: 32768 bytes.

- PRAGMA page_size: [{'page_size': 4096}]
- PRAGMA page_count: [{'page_count': 26}]
- PRAGMA freelist_count: [{'freelist_count': 0}]
- PRAGMA journal_mode: [{'journal_mode': 'wal'}]
- PRAGMA user_version: [{'user_version': 23}]

### Page allocation by table/index

| Object | Pages | Allocated bytes | Payload bytes | Unused bytes |
|---|---:|---:|---:|---:|
| Dependency | 1 | 4096 | 0 | 4088 |
| Preference | 1 | 4096 | 73 | 4000 |
| SystemIdInfo | 1 | 4096 | 167 | 3905 |
| WorkName | 1 | 4096 | 301 | 3767 |
| WorkProgress | 1 | 4096 | 0 | 4088 |
| WorkSpec | 1 | 4096 | 980 | 3083 |
| WorkTag | 1 | 4096 | 373 | 3695 |
| android_metadata | 1 | 4096 | 7 | 4077 |
| index_Dependency_prerequisite_id | 1 | 4096 | 0 | 4088 |
| index_Dependency_work_spec_id | 1 | 4096 | 0 | 4088 |
| index_WorkName_work_spec_id | 1 | 4096 | 199 | 3874 |
| index_WorkSpec_last_enqueue_time | 1 | 4096 | 49 | 4024 |
| index_WorkSpec_schedule_requested_at | 1 | 4096 | 44 | 4029 |
| index_WorkTag_work_spec_id | 1 | 4096 | 199 | 3874 |
| room_master_table | 1 | 4096 | 35 | 4049 |
| sqlite_autoindex_Dependency_1 | 1 | 4096 | 0 | 4088 |
| sqlite_autoindex_Preference_1 | 1 | 4096 | 71 | 4008 |
| sqlite_autoindex_SystemIdInfo_1 | 1 | 4096 | 164 | 3912 |
| sqlite_autoindex_WorkName_1 | 1 | 4096 | 310 | 3763 |
| sqlite_autoindex_WorkProgress_1 | 1 | 4096 | 0 | 4088 |
| sqlite_autoindex_WorkSpec_1 | 1 | 4096 | 199 | 3874 |
| sqlite_autoindex_WorkTag_1 | 1 | 4096 | 382 | 3691 |
| sqlite_schema | 3 | 12288 | 4227 | 7828 |

### android_metadata

Rows: no prior table/baseline → 1.

| Column | Type | Not null | PK order | Non-null after | Before value bytes | After value bytes | Byte growth | Max bytes | Mean bytes |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|
| locale | TEXT | 0 | 0 | 1 | None | 5 | new table/baseline absent | 5 | 5 |

### Dependency

Rows: no prior table/baseline → 0.

| Column | Type | Not null | PK order | Non-null after | Before value bytes | After value bytes | Byte growth | Max bytes | Mean bytes |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|
| work_spec_id | TEXT | 1 | 1 | 0 | None | None | new table/baseline absent | None | None |
| prerequisite_id | TEXT | 1 | 2 | 0 | None | None | new table/baseline absent | None | None |

### WorkSpec

Rows: no prior table/baseline → 5.

| Column | Type | Not null | PK order | Non-null after | Before value bytes | After value bytes | Byte growth | Max bytes | Mean bytes |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|
| id | TEXT | 1 | 1 | 5 | None | 180 | new table/baseline absent | 36 | 36 |
| state | INTEGER | 1 | 0 | 5 | None | 5 | new table/baseline absent | 1 | 1 |
| worker_class_name | TEXT | 1 | 0 | 5 | None | 178 | new table/baseline absent | 36 | 35.6 |
| input_merger_class_name | TEXT | 1 | 0 | 5 | None | 180 | new table/baseline absent | 36 | 36 |
| input | BLOB | 1 | 0 | 5 | None | 46 | new table/baseline absent | 10 | 9.2 |
| output | BLOB | 1 | 0 | 5 | None | 46 | new table/baseline absent | 10 | 9.2 |
| initial_delay | INTEGER | 1 | 0 | 5 | None | 14 | new table/baseline absent | 10 | 2.8 |
| interval_duration | INTEGER | 1 | 0 | 5 | None | 17 | new table/baseline absent | 8 | 3.4 |
| flex_duration | INTEGER | 1 | 0 | 5 | None | 17 | new table/baseline absent | 8 | 3.4 |
| run_attempt_count | INTEGER | 1 | 0 | 5 | None | 5 | new table/baseline absent | 1 | 1 |
| backoff_policy | INTEGER | 1 | 0 | 5 | None | 5 | new table/baseline absent | 1 | 1 |
| backoff_delay_duration | INTEGER | 1 | 0 | 5 | None | 25 | new table/baseline absent | 5 | 5 |
| last_enqueue_time | INTEGER | 1 | 0 | 5 | None | 65 | new table/baseline absent | 13 | 13 |
| minimum_retention_duration | INTEGER | 1 | 0 | 5 | None | 5 | new table/baseline absent | 1 | 1 |
| schedule_requested_at | INTEGER | 1 | 0 | 5 | None | 54 | new table/baseline absent | 13 | 10.8 |
| run_in_foreground | INTEGER | 1 | 0 | 5 | None | 5 | new table/baseline absent | 1 | 1 |
| out_of_quota_policy | INTEGER | 1 | 0 | 5 | None | 5 | new table/baseline absent | 1 | 1 |
| period_count | INTEGER | 1 | 0 | 5 | None | 7 | new table/baseline absent | 3 | 1.4 |
| generation | INTEGER | 1 | 0 | 5 | None | 5 | new table/baseline absent | 1 | 1 |
| next_schedule_time_override | INTEGER | 1 | 0 | 5 | None | 95 | new table/baseline absent | 19 | 19 |
| next_schedule_time_override_generation | INTEGER | 1 | 0 | 5 | None | 5 | new table/baseline absent | 1 | 1 |
| stop_reason | INTEGER | 1 | 0 | 5 | None | 20 | new table/baseline absent | 4 | 4 |
| required_network_type | INTEGER | 1 | 0 | 5 | None | 5 | new table/baseline absent | 1 | 1 |
| requires_charging | INTEGER | 1 | 0 | 5 | None | 5 | new table/baseline absent | 1 | 1 |
| requires_device_idle | INTEGER | 1 | 0 | 5 | None | 5 | new table/baseline absent | 1 | 1 |
| requires_battery_not_low | INTEGER | 1 | 0 | 5 | None | 5 | new table/baseline absent | 1 | 1 |
| requires_storage_not_low | INTEGER | 1 | 0 | 5 | None | 5 | new table/baseline absent | 1 | 1 |
| trigger_content_update_delay | INTEGER | 1 | 0 | 5 | None | 10 | new table/baseline absent | 2 | 2 |
| trigger_max_content_delay | INTEGER | 1 | 0 | 5 | None | 10 | new table/baseline absent | 2 | 2 |
| content_uri_triggers | BLOB | 1 | 0 | 5 | None | 0 | new table/baseline absent | 0 | 0 |
| required_network_request | BLOB | 1 | 0 | 5 | None | 0 | new table/baseline absent | 0 | 0 |
| trace_tag | TEXT | 0 | 0 | 2 | None | 35 | new table/baseline absent | 18 | 17.5 |

### WorkTag

Rows: no prior table/baseline → 5.

| Column | Type | Not null | PK order | Non-null after | Before value bytes | After value bytes | Byte growth | Max bytes | Mean bytes |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|
| tag | TEXT | 1 | 1 | 5 | None | 178 | new table/baseline absent | 36 | 35.6 |
| work_spec_id | TEXT | 1 | 2 | 5 | None | 180 | new table/baseline absent | 36 | 36 |

### SystemIdInfo

Rows: no prior table/baseline → 4.

| Column | Type | Not null | PK order | Non-null after | Before value bytes | After value bytes | Byte growth | Max bytes | Mean bytes |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|
| work_spec_id | TEXT | 1 | 1 | 4 | None | 144 | new table/baseline absent | 36 | 36 |
| generation | INTEGER | 1 | 2 | 4 | None | 4 | new table/baseline absent | 1 | 1 |
| system_id | INTEGER | 1 | 0 | 4 | None | 11 | new table/baseline absent | 3 | 2.75 |

### WorkName

Rows: no prior table/baseline → 5.

| Column | Type | Not null | PK order | Non-null after | Before value bytes | After value bytes | Byte growth | Max bytes | Mean bytes |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|
| name | TEXT | 1 | 1 | 5 | None | 106 | new table/baseline absent | 25 | 21.2 |
| work_spec_id | TEXT | 1 | 2 | 5 | None | 180 | new table/baseline absent | 36 | 36 |

### WorkProgress

Rows: no prior table/baseline → 0.

| Column | Type | Not null | PK order | Non-null after | Before value bytes | After value bytes | Byte growth | Max bytes | Mean bytes |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|
| work_spec_id | TEXT | 1 | 1 | 0 | None | None | new table/baseline absent | None | None |
| progress | BLOB | 1 | 0 | 0 | None | None | new table/baseline absent | None | None |

### Preference

Rows: no prior table/baseline → 3.

| Column | Type | Not null | PK order | Non-null after | Before value bytes | After value bytes | Byte growth | Max bytes | Mean bytes |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|
| key | TEXT | 1 | 1 | 3 | None | 56 | new table/baseline absent | 21 | 18.666666666666668 |
| long_value | INTEGER | 0 | 0 | 3 | None | 17 | new table/baseline absent | 13 | 5.666666666666667 |

### room_master_table

Rows: no prior table/baseline → 1.

| Column | Type | Not null | PK order | Non-null after | Before value bytes | After value bytes | Byte growth | Max bytes | Mean bytes |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|
| id | INTEGER | 0 | 1 | 1 | None | 2 | new table/baseline absent | 2 | 2 |
| identity_hash | TEXT | 0 | 0 | 1 | None | 32 | new table/baseline absent | 32 | 32 |

### Schema definitions

```sql
CREATE INDEX `index_Dependency_prerequisite_id` ON `Dependency` (`prerequisite_id`);
CREATE INDEX `index_Dependency_work_spec_id` ON `Dependency` (`work_spec_id`);
CREATE INDEX `index_WorkName_work_spec_id` ON `WorkName` (`work_spec_id`);
CREATE INDEX `index_WorkSpec_last_enqueue_time` ON `WorkSpec` (`last_enqueue_time`);
CREATE INDEX `index_WorkSpec_schedule_requested_at` ON `WorkSpec` (`schedule_requested_at`);
CREATE INDEX `index_WorkTag_work_spec_id` ON `WorkTag` (`work_spec_id`);
CREATE TABLE `Dependency` (`work_spec_id` TEXT NOT NULL, `prerequisite_id` TEXT NOT NULL, PRIMARY KEY(`work_spec_id`, `prerequisite_id`), FOREIGN KEY(`work_spec_id`) REFERENCES `WorkSpec`(`id`) ON UPDATE CASCADE ON DELETE CASCADE , FOREIGN KEY(`prerequisite_id`) REFERENCES `WorkSpec`(`id`) ON UPDATE CASCADE ON DELETE CASCADE );
CREATE TABLE `Preference` (`key` TEXT NOT NULL, `long_value` INTEGER, PRIMARY KEY(`key`));
CREATE TABLE `SystemIdInfo` (`work_spec_id` TEXT NOT NULL, `generation` INTEGER NOT NULL DEFAULT 0, `system_id` INTEGER NOT NULL, PRIMARY KEY(`work_spec_id`, `generation`), FOREIGN KEY(`work_spec_id`) REFERENCES `WorkSpec`(`id`) ON UPDATE CASCADE ON DELETE CASCADE );
CREATE TABLE `WorkName` (`name` TEXT NOT NULL, `work_spec_id` TEXT NOT NULL, PRIMARY KEY(`name`, `work_spec_id`), FOREIGN KEY(`work_spec_id`) REFERENCES `WorkSpec`(`id`) ON UPDATE CASCADE ON DELETE CASCADE );
CREATE TABLE `WorkProgress` (`work_spec_id` TEXT NOT NULL, `progress` BLOB NOT NULL, PRIMARY KEY(`work_spec_id`), FOREIGN KEY(`work_spec_id`) REFERENCES `WorkSpec`(`id`) ON UPDATE CASCADE ON DELETE CASCADE );
CREATE TABLE `WorkSpec` (`id` TEXT NOT NULL, `state` INTEGER NOT NULL, `worker_class_name` TEXT NOT NULL, `input_merger_class_name` TEXT NOT NULL, `input` BLOB NOT NULL, `output` BLOB NOT NULL, `initial_delay` INTEGER NOT NULL, `interval_duration` INTEGER NOT NULL, `flex_duration` INTEGER NOT NULL, `run_attempt_count` INTEGER NOT NULL, `backoff_policy` INTEGER NOT NULL, `backoff_delay_duration` INTEGER NOT NULL, `last_enqueue_time` INTEGER NOT NULL DEFAULT -1, `minimum_retention_duration` INTEGER NOT NULL, `schedule_requested_at` INTEGER NOT NULL, `run_in_foreground` INTEGER NOT NULL, `out_of_quota_policy` INTEGER NOT NULL, `period_count` INTEGER NOT NULL DEFAULT 0, `generation` INTEGER NOT NULL DEFAULT 0, `next_schedule_time_override` INTEGER NOT NULL DEFAULT 9223372036854775807, `next_schedule_time_override_generation` INTEGER NOT NULL DEFAULT 0, `stop_reason` INTEGER NOT NULL DEFAULT -256, `required_network_type` INTEGER NOT NULL, `requires_charging` INTEGER NOT NULL, `requires_device_idle` INTEGER NOT NULL, `requires_battery_not_low` INTEGER NOT NULL, `requires_storage_not_low` INTEGER NOT NULL, `trigger_content_update_delay` INTEGER NOT NULL, `trigger_max_content_delay` INTEGER NOT NULL, `content_uri_triggers` BLOB NOT NULL, `required_network_request` BLOB NOT NULL DEFAULT x'', `trace_tag` TEXT DEFAULT NULL, PRIMARY KEY(`id`));
CREATE TABLE `WorkTag` (`tag` TEXT NOT NULL, `work_spec_id` TEXT NOT NULL, PRIMARY KEY(`tag`, `work_spec_id`), FOREIGN KEY(`work_spec_id`) REFERENCES `WorkSpec`(`id`) ON UPDATE CASCADE ON DELETE CASCADE );
CREATE TABLE android_metadata (locale TEXT);
CREATE TABLE room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT);
```
