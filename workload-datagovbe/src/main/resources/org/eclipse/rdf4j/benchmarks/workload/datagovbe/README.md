<!--
Copyright (c) 2026 Eclipse RDF4J contributors.
SPDX-License-Identifier: BSD-3-Clause
AI Disclosure: This file was largely generated with Claude Code (Claude Opus 5.5).
-->
# datagovbe queries

Migrated from eclipse-rdf4j/rdf4j at commit `be1f4ad254a26859993856667a6f6629e6a563e2`:

- `*.rq` files other than the two below are the `testsuites/benchmark-common/src/main/resources/benchmarkFiles/*.qr`
  files used by the `QueryBenchmark` classes of the MemoryStore, NativeStore and LmdbStore modules, unchanged except
  for the file extension.
- `count-all.rq` is the inline `count_all` query of the LmdbStore `QueryBenchmark`.
- `zero-or-more.rq` is the inline `zeroOrMore` query of the NativeStore `QueryBenchmark`, with explicit `PREFIX`
  declarations added so it is portable to other SPARQL engines.

`*-memory.rq` are the MemoryStore variants of the optional-filter queries. Both variants are kept as separate queries.
`common-themes`, `particularly-large-join-surface` and `wild-card-chain-with-common-ends` are commented out in the
original benchmarks; here they run only when selected explicitly.
