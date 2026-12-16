<!--
Copyright (c) 2026 Eclipse RDF4J contributors.
SPDX-License-Identifier: BSD-3-Clause
AI Disclosure: This file was largely generated with Claude Code (Claude Opus 5.5).
-->

# Results schema (version 1)

`validate` and `run` write one JSON document per run (`RunReport` in `bench-core`). Readers ignore unknown fields, and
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
  "loads": [        // initial load of each target before validation (single run, informational)
    { "target": "lmdb", "targetConfig": { "tripleIndexes": "spoc,posc", "forceSync": "false", "sail": "…" },
      "workload": "bsbm-explore:bsbm-100", "dataset": "bsbm-100", "datasetFingerprint": "sha256:…",
      "reused": false, "statements": 40377, "loadMillis": 812, "commitMillis": 95, "sizeOnDiskBytes": 1234567 }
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
  ]
}
```

Notes:

- `score` and `scoreError` come from JMH. `scoreError` is the half-width of the 99.9% confidence interval, or `NaN`
  for a single sample. `samples` lists every measurement iteration, across forks.
- For `mix`, query mixes per hour = `mixesPerOp × 3,600,000 / score` (with `unit` `ms/op`).
- `DIFFERS_UNDER_LIMIT` is a warning; `EXPECTATION_FAILED`, `MISMATCH`, `TIMEOUT` and `ERROR` are failures.
- The raw JMH output is kept in `<report>-jmh/` next to the report.
