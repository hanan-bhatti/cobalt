# SAF storage/provider operation ledger

Disposable probes use the installed APK and its actual DocumentBackupStorage. Provider durations are nested inside storage durations: do not add them together. asBinder calls are local interface lookups, not remote network requests. SQL logging was disabled. The single-container case is an operation-count experiment, not a packed repository format. Cleanup is outside measurements.

## 50-separate-payloads-with-metadata

Wall: 14364 ms; CPU: 2678 ms; source: 51200 bytes; items: 50.

### storageCalls

| Operation | Count | Total ms | Min ms | Median ms | p95 ms | Max ms |
|---|---:|---:|---:|---:|---:|---:|
| list | 1 | 13.997 | 13.997 | 13.997 | 13.997 | 13.997 |
| write | 100 | 12308.897 | 78.461 | 116.262 | 171.744 | 486.091 |
| read | 100 | 1919.683 | 6.398 | 17.775 | 34.396 | 42.531 |

### providerCalls

| Operation | Count | Total ms | Min ms | Median ms | p95 ms | Max ms |
|---|---:|---:|---:|---:|---:|---:|
| asBinder | 1634 | 20.527 | 0.002 | 0.006 | 0.042 | 0.238 |
| query | 107 | 408.284 | 1.099 | 3.119 | 8.725 | 12.842 |
| call:android:createDocument | 103 | 3507.391 | 10.619 | 32.412 | 55.257 | 68.097 |
| openAssetFile | 100 | 685.219 | 1.804 | 6.000 | 16.085 | 24.839 |
| call:android:renameDocument | 100 | 6834.472 | 37.432 | 61.915 | 91.089 | 429.391 |
| openTypedAssetFile | 100 | 1787.887 | 5.816 | 16.532 | 33.356 | 41.223 |

### Process I/O counters

{}

Process counters include instrumentation work. Provider process I/O is not fully attributed. rchar/wchar and syscall counts are not physical disk bytes; cache hits can make read_bytes zero.

## one-50kib-payload-with-metadata

Wall: 442 ms; CPU: 33 ms; source: 51200 bytes; items: 1.

### storageCalls

| Operation | Count | Total ms | Min ms | Median ms | p95 ms | Max ms |
|---|---:|---:|---:|---:|---:|---:|
| list | 1 | 9.733 | 9.733 | 9.733 | 9.733 | 9.733 |
| write | 2 | 380.737 | 164.413 | 190.368 | 216.324 | 216.324 |
| read | 2 | 38.472 | 16.508 | 19.236 | 21.964 | 21.964 |

### providerCalls

| Operation | Count | Total ms | Min ms | Median ms | p95 ms | Max ms |
|---|---:|---:|---:|---:|---:|---:|
| asBinder | 66 | 0.688 | 0.002 | 0.005 | 0.037 | 0.060 |
| query | 9 | 46.523 | 2.227 | 5.631 | 9.858 | 9.858 |
| call:android:createDocument | 5 | 178.882 | 17.127 | 37.695 | 45.857 | 45.857 |
| openAssetFile | 2 | 24.312 | 8.980 | 12.156 | 15.332 | 15.332 |
| call:android:renameDocument | 2 | 111.481 | 51.463 | 55.740 | 60.018 | 60.018 |
| openTypedAssetFile | 2 | 37.004 | 15.865 | 18.502 | 21.139 | 21.139 |

### Process I/O counters

{}

Process counters include instrumentation work. Provider process I/O is not fully attributed. rchar/wchar and syscall counts are not physical disk bytes; cache hits can make read_bytes zero.

## Direct 1,054-byte SAF file stages

Ten samples, without encryption.

| Stage | Count | Total ms | Min ms | Median ms | p95 ms | Max ms |
|---|---:|---:|---:|---:|---:|---:|
| create | 10 | 434.691 | 10.206 | 38.854 | 83.375 | 83.375 |
| open | 10 | 96.328 | 2.502 | 6.800 | 22.580 | 22.580 |
| write | 10 | 0.467 | 0.022 | 0.038 | 0.144 | 0.144 |
| flush | 10 | 0.011 | 0.000 | 0.001 | 0.003 | 0.003 |
| fsync | 10 | 34.933 | 0.968 | 3.286 | 7.095 | 7.095 |
| streamClose | 10 | 0.081 | 0.001 | 0.004 | 0.030 | 0.030 |
| descriptorClose | 10 | 17.129 | 0.348 | 1.751 | 3.398 | 3.398 |
| rename | 10 | 696.899 | 43.475 | 69.738 | 109.981 | 109.981 |
| readBack | 10 | 215.038 | 12.700 | 18.843 | 31.293 | 31.293 |
