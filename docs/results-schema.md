<!--
Copyright (c) 2026 Eclipse RDF4J contributors.
SPDX-License-Identifier: BSD-3-Clause
AI Disclosure: This file was largely generated with Claude Code (Claude Opus 5.5).
-->

# Results schema (version 1)

`validate`, `run`, `load` and `mix` write one JSON document per run (`RunReport` in `bench-core`). Readers ignore unknown fields, and
`schemaVersion` increases when a field changes meaning or is removed.

```jsonc
{
  "schemaVersion": 1,
  "run": {
    "id": "uuid", "label": "6.1.0", "startedAt": "2026-12-13T10:00:00Z",
    "harnessVersion": "0.1.0-SNAPSHOT", "rdf4jVersion": "6.1.0",
    "javaVersion": "25", "javaVm": "OpenJDK 64-Bit Server VM 25+36", "jvmArgs": ["-Xmx8g"],
    "os": "Linux 6.8.0 amd64", "cpu": "…", "availableProcessors": 8,
    "maxHeapBytes": 0, "totalMemoryBytes": 0,
    "settings": { "targets": "memory,native,lmdb", "workloads": "…", "forks": "1" }   // command-line options
  },
  "loads": [        // validate/run: initial load of each target (informational); load: every measured load
    { "target": "lmdb", "targetConfig": { "tripleIndexes": "spoc,posc", "forceSync": "false", "sail": "…" },
      "workload": "bsbm-explore:bsbm-100", "dataset": "bsbm-100", "datasetFingerprint": "sha256:…",
      "reused": false, "statements": 40377, "loadMillis": 812, "commitMillis": 95, "sizeOnDiskBytes": 1234567,
      "readyMillis": 0,     // after the commit until awaitReady() returned; -1 if not measured
      "reopenMillis": 191 } // close and reopen until ready (load command, on-disk stores); -1 if not measured
  ],
  "validations": [  // one per query and target
    { "target": "lmdb", "workload": "…", "query": "q3",
      "status": "OK | DIFFERS_UNDER_LIMIT | EXPECTATION_FAILED | MISMATCH | TIMEOUT | ERROR",
      "detail": "…", "reference": "memory", "rows": 10, "millis": 12 }
  ],
  "measurements": [ // one per measured query (or load) and target
    { "phase": "query | load", "target": "lmdb", "targetConfig": { }, "workload": "…", "dataset": "bsbm-100",
      "query": "mix", "queryName": "BSBM Explore query mix", "group": "mix", "textsPerOp": 250,
      "mode": "avgt | ss", "unit": "ms/op", "score": 41.2, "scoreError": 0.8, "samples": [41.0, 41.5],
      "attributes": { "mixesPerOp": "10", "queriesPerMix": "25" } }
  ],
  "mixRuns": [      // mix command: one per workload, mix, target and client count
    { "target": "lmdb", "targetConfig": { }, "workload": "bsbm-bi:bsbm-100", "dataset": "bsbm-100",
      "mix": "bi", "mixName": "BSBM BI query mix", "clients": 4, "warmupMixes": 50, "mixes": 500,
      "operationsPerMix": 15, "wallMillis": 43530, "qmph": 41342.5,
      "status": "OK | FAILED | MISMATCH", "detail": "…",
      "stateCheck": "404374 statements, 79adc4…",   // mixes with updates: store content after the run, else null
      "operations": [ { "query": "q1", "kind": "QUERY | UPDATE", "count": 500, "ok": 500, "timeouts": 0,
          "errors": 0, "rows": 17500, "meanMillis": 2.35, "minMillis": 0.9, "p50Millis": 1.8, "p95Millis": 9.04,
          "p99Millis": 12.1, "maxMillis": 30.2, "qps": 11.5, "firstError": null } ],
      "attributes": { "sequence": "q1 q3 q2 …", "seed": "808080" } }
  ]
}
```

Notes:

- `score` and `scoreError` come from JMH. `scoreError` is the half-width of the 99.9% confidence interval, or `NaN`
  for a single sample. `samples` lists every measurement iteration, across forks.
- For `mix`, query mixes per hour = `mixesPerOp × 3,600,000 / score` (with `unit` `ms/op`).
- For `mixRuns`, `qmph` = `mixes × 3,600,000 / wallMillis`, where `wallMillis` is the wall-clock time of the measured
  mixes across all clients. Latencies cover the successful operations of the measured mixes. `FAILED`: an operation
  failed or timed out (the run continues); `MISMATCH`: the total rows of a query (read-only mixes, or one client) or the
  store content after the run differ from the first target with the same client count.
- `DIFFERS_UNDER_LIMIT` is a warning; `EXPECTATION_FAILED`, `MISMATCH`, `TIMEOUT` and `ERROR` are failures.
- The raw JMH output is kept in `<report>-jmh/` next to the report.
