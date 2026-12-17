<!--
Copyright (c) 2026 Eclipse RDF4J contributors.
SPDX-License-Identifier: BSD-3-Clause
AI Disclosure: This file was largely generated with OpenAI ChatGPT and Claude Code (Claude Opus 5.5).
-->

# Eclipse RDF4J Benchmarks

Reproducible, comparable benchmarks for [Eclipse RDF4J](https://rdf4j.org/) stores. The same workloads run against
MemoryStore, NativeStore and LmdbStore. Each query's result is checked before it is measured, and results are written
in one JSON format that can be compared across stores and across RDF4J versions. The plan is tracked in
[#3](https://github.com/eclipse-rdf4j/rdf4j-benchmarks/issues/3).

Nothing in this repository is published as a Maven artifact.

## Quick start

Requirements: JDK 25 (RDF4J 6.x is compiled for Java 25) and Maven 3.9.

```bash
mvn package -DskipTests
java -jar runner-jmh/target/rdf4j-benchmarks.jar list
java -jar runner-jmh/target/rdf4j-benchmarks.jar run \
    --targets memory,native,lmdb \
    --workloads 'bsbm-explore:bsbm-100;datagovbe'
```

`run` loads each workload's data into every target, checks every query's result, measures the queries with JMH,
and writes `results/run-<timestamp>.json` plus a Markdown comparison table (`.md`) next to it.

The RDF4J version under test is a build property. Build once per version to compare versions:

```bash
mvn package -DskipTests -Drdf4j.version=6.2.0-M4      # or a locally installed 6.2.0-SNAPSHOT
cp runner-jmh/target/rdf4j-benchmarks.jar rdf4j-benchmarks-6.2.0-M4.jar
java -jar rdf4j-benchmarks-6.2.0-M4.jar run --label 6.2.0-M4 --targets lmdb --workloads bsbm-explore --out results/m4.json
java -jar rdf4j-benchmarks-6.1.0.jar     run --label 6.1.0    --targets lmdb --workloads bsbm-explore --out results/610.json
java -jar rdf4j-benchmarks-6.2.0-M4.jar compare results/610.json results/m4.json --baseline '6.1.0 / lmdb'
```

## Concepts

The harness keeps three things apart:

- A **workload** is a dataset plus queries. Each query has an expected result where one is known. Workloads are named
  by a spec `name[:variant][?option=value&...]`.
- A **target** is a store under test, named by a spec such as `lmdb?forceSync=true&tripleIndexes=spoc,posc`. Options
  are passed to the store's (or its config's) setters, so every setting of the RDF4J version under test is
  available. Workloads use only the RDF4J `Repository` API, so a SPARQL endpoint can be added later as another
  target.
- A **runner** executes workloads on targets: the JMH runner for per-query measurements and bulk loading, and the
  scenario runner for load and readiness times and for query mixes with concurrent clients (QMpH).

| Workload | Data | Queries | Validation |
|---|---|---|---|
| `themes:<theme>` | Generated themes from RDF4J's `ThemeDataSetGenerator`. Default `data=all`: all themes in one store (14.8 M statements, as RDF4J's `ThemeQueryBenchmark` does); `data=theme`: the theme alone | 13 catalog queries `q0`–`q12` per theme | Expected row counts and `?count` values from the catalog, and cross-store comparison |
| `datagovbe` | Belgian DCAT catalogue (pinned download) | The queries of the RDF4J store `QueryBenchmark` classes | Cross-store comparison |
| `bsbm-explore:bsbm-100` | BSBM data, 100 products (pinned download) | BSBM Explore `q1`–`q12` (each run with `instances` parameter sets per operation) and `mix` (`mixes` full 25-query Explore mixes per operation, reported as QMpH) | Cross-store comparison |
| `bsbm-explore:file?path=…` | Any dataset from the BSBM data generator | as above | as above |
| `bsbm-bi:bsbm-100`, `bsbm-bi:file?path=…` | as above | BSBM Business Intelligence `q1`–`q8` and `mix` (15-query BI mixes) | Cross-store comparison |
| `bsbm-explore-update:file?path=…&updates=…` | A generated dataset and its update dataset | Mix `explore-update` only (5 updates, then the 25-query Explore mix); runs with `mix` | Same store content after the run on every target |
| `sparqloscope:bsbm-100` | BSBM, 100 products (pinned download) | 104 Sparqloscope queries, one per SPARQL feature (joins, OPTIONAL, MINUS, EXISTS, UNION, GROUP BY, property paths, string, numeric and date functions, filters, result sizes) | Cross-store comparison |
| `sparqloscope:bsbm-10000?path=…` | BSBM, 10,000 products (3.5 M statements) from `scripts/bsbm-generate.sh 10000`, checked against the query set's checksum | 105 Sparqloscope queries | Cross-store comparison |
| `sparqloscope:file?queries=…&path=…` | Any dataset | A query set written by `scripts/sparqloscope-generate.sh` | Cross-store comparison |

Every BSBM workload also has a query mix (`explore`, `bi`, `explore-update`) for the `mix` command. The Java driver
fills in the template parameters from the dataset itself, following the rules of the original BSBM test driver
(see `BsbmQueryGenerator`); the templates are the original ones (bsbmtools r81, Apache-2.0).

Larger BSBM datasets can be generated with the official generator: `scripts/bsbm-generate.sh 10000` downloads
bsbmtools 0.2 (GPL-3.0, checksum-pinned, not part of this repository) into the cache and writes `dataset.nt`.
`scripts/bsbm-generate.sh 10000 <dir> 1000` also writes `dataset_update.nt` with 1,000 update transactions (one Explore
and Update mix uses two). The generator is deterministic: the same arguments give the same files.

Queries that are not part of the routine set run only when selected with `--queries` (for example `q6` of BSBM, which
is not in the official Explore mix, `exists-join-3-chain-2` of `sparqloscope:bsbm-10000` (see below), and four very
slow `datagovbe` queries: `long-chain`, which exceeds the default query timeout on NativeStore and LmdbStore,
`common-themes`, `particularly-large-join-surface` and `wild-card-chain-with-common-ends`).

### Sparqloscope

[Sparqloscope](https://github.com/ad-freiburg/sparqloscope) (Apache-2.0) generates about 100 queries for a given
dataset, each exercising one SPARQL feature in isolation. It picks the predicates, resources and values for its query
templates by running queries against a SPARQL endpoint, so a query set fits only the dataset it was generated for: each
set records the dataset's SHA-256 checksum, and the workload refuses other data.

The query sets in `workload-sparqloscope` are committed; running them needs neither QLever nor Python.
`scripts/sparqloscope-generate.sh <dataset> <name>` regenerates a set: it indexes the dataset with QLever in Docker
(Linux, host network), runs the Sparqloscope generator against it, and writes the set with its checksum and the pinned
Sparqloscope commit and QLever image. Two runs give the same file. `scripts/sparqloscope/query-templates.patch` casts
three percentile offsets to integers, which current QLever versions need, and QLever runs with `strip-columns=false`
so that the generator's internal SERVICE results keep working.

With 100 products, one template is skipped (its threshold needs at least 1,000 joined rows), and many queries finish
in milliseconds. 10,000 products (3.5 million statements) is the suggested size for comparing stores: it loads into MemoryStore
in about 20 s, and the whole set runs in about 40 s on MemoryStore, 3.5 min on NativeStore and 1 min on LmdbStore
(RDF4J 6.1.0, `-Xmx12g`, one validation pass, without the query below).

`exists-join-3-chain-2` runs on `bsbm-10000` only when selected: with RDF4J 6.1.0 it exceeds the 120 s query timeout on
all three stores. The join optimizer orders the patterns inside `FILTER EXISTS` as if the outer variable were unbound,
and scans all `rdfs:label` statements for each of the 212,000 outer rows
([eclipse-rdf4j/rdf4j#6671](https://github.com/eclipse-rdf4j/rdf4j/issues/6671)).

Compared with QLever on `bsbm-100`, RDF4J gives the same result for 98 of the 104 queries. The six differences are
not RDF4J errors: `SAMPLE` may return any value; RDF4J orders strings by code point for `MIN`, as SPARQL specifies;
RDF4J leaves `SUM` over booleans unbound (a type error in SPARQL), where QLever counts `true` as 1; and QLever treats
the prefix in `REGEX(?o, "^C")` case-insensitively, so the three `regex-prefix-*` queries, chosen by QLever to match
many labels, match none on RDF4J.

### Validation

Before anything is measured, every query runs once on every target:

- If the query declares an expected row count or `?count` value, the result must match it.
- Every target's result must equal the result of the first target given, which is the reference. Results are
  compared by row count and an order-independent hash in which blank node labels are ignored.
- If two results differ only in which rows a `LIMIT`/`OFFSET` selected among ties, the difference is reported as a
  warning (`DIFFERS_UNDER_LIMIT`), not a failure.

Queries that fail validation or exceed `--query-timeout` (default 120 s) are not measured, and the run exits with
code 3. Use `--allow-invalid` to measure them anyway, or `--fail-on-invalid` to measure nothing if any query fails.

### Fairness

- Every operation opens a connection, prepares the query and reads every value of the result.
- All forked JVMs get the same heap (`--heap`, default 4g).
- Load measurements insert from an in-memory copy of the dataset, so parsing and generating the data are not timed.
- Effective store settings, the RDF4J and Java versions, the CPU and memory are recorded with each run. See
  [docs/results-schema.md](docs/results-schema.md).
- On-disk stores are loaded once and reused by later trials and runs. The cache key is the target spec, the dataset
  checksum and the RDF4J version. Queries never modify the data. Clear the cache (`<cache>/stores`) when the on-disk
  format of a SNAPSHOT build changes, or use `--no-store-cache`.

## Scenario runner

The `load` and `mix` commands run in the JVM of the command (set the heap with `java -Xmx…`), not in JMH forks.

- `load` loads each workload's data into a fresh store, `--repeat` times per target, and records the time to add the
  statements, to commit, until the store is ready, and, for on-disk stores, to close and reopen it (cold start).
- `mix` runs a workload's query mix like the BSBM test driver: `--warmup` unmeasured mixes, then `--runs` measured
  mixes, taken in turn from one seeded generator by `--clients` concurrent clients, each with its own connection.
  Every target and every client count runs the same mixes. It reports query mixes per hour (QMpH) and the latency of
  each query (mean, percentiles), and checks the targets against the first: the total result rows per query and, for
  mixes with updates, the store content after the run. Mixes with updates run on a private copy of the loaded store.

```bash
java -Xmx8g -jar runner-jmh/target/rdf4j-benchmarks.jar mix --targets memory,native,lmdb \
    --workloads 'bsbm-explore:bsbm-100;bsbm-bi:bsbm-100' --clients 1,4,8
scripts/bsbm-generate.sh 1000 /data/bsbm-1000 200
java -Xmx8g -jar runner-jmh/target/rdf4j-benchmarks.jar mix --targets native,lmdb --runs 90 --warmup 10 \
    --workloads 'bsbm-explore-update:file?path=/data/bsbm-1000/dataset.nt&updates=/data/bsbm-1000/dataset_update.nt'
```

LmdbStore 6.1.0 cannot reopen a store it created (`triple-indexes missing in store.properties file`), so with RDF4J
6.1.0 `load` reports no reopen time for `lmdb`, and cached LMDB stores are loaded again instead of reused.

## Data

Pinned datasets are listed in [datasets.lock](datasets.lock) with their URL and SHA-256 checksum. They are downloaded
on first use into `~/.cache/rdf4j-benchmarks` (set `-Drdf4j.benchmarks.cache=DIR` or `RDF4J_BENCHMARKS_CACHE` to
change this) and verified before use. To work offline, pass a local copy with
`-Drdf4j.benchmarks.dataset.<id>=/path/to/file`; it is verified against the same checksum. Data files are never
committed.

## Commands

```
java -jar rdf4j-benchmarks.jar list     [--workloads W]
java -jar rdf4j-benchmarks.jar validate --targets T --workloads W [--queries Q] [--query-timeout S] [--out FILE]
java -jar rdf4j-benchmarks.jar run      --targets T --workloads W [--queries Q] [--load] [--forks N]
                                        [--warmup N] [--warmup-time 2s] [--iterations N] [--time 2s]
                                        [--heap 4g] [--jvm-args "..."] [--label NAME] [--out FILE]
java -jar rdf4j-benchmarks.jar compare  FILE... [--baseline COLUMN] [--out FILE.md]
java -jar rdf4j-benchmarks.jar load     --targets T --workloads W [--repeat N] [--label NAME] [--out FILE]
java -jar rdf4j-benchmarks.jar mix      --targets T --workloads W [--mix IDS] [--clients N,...] [--warmup N]
                                        [--runs N] [--query-timeout S] [--label NAME] [--out FILE]
```

Separate several specs with `,`, or with `;` after a spec that has options. Run `java -jar rdf4j-benchmarks.jar help`
for all options.

## Modules

| Module | Contents |
|---|---|
| `bench-core` | Workload model, target SPI, query execution, result fingerprints, validation, results schema, dataset cache |
| `bench-targets-sail` | `memory`, `native`, `lmdb` targets |
| `workload-themes` | Theme generator and query catalog, migrated from RDF4J `testsuites/benchmark-common` |
| `workload-datagovbe` | Store `QueryBenchmark` queries, migrated from RDF4J |
| `workload-bsbm` | BSBM Explore, BI and Update query templates and the Java test driver |
| `workload-sparqloscope` | Sparqloscope query sets for BSBM data, generated with `scripts/sparqloscope-generate.sh` |
| `report` | Markdown comparison of result files |
| `runner-scenario` | Load and readiness timing, query mixes with concurrent clients (QMpH) |
| `runner-jmh` | JMH benchmarks and the `rdf4j-benchmarks.jar` command line |

New workloads and targets are registered with `java.util.ServiceLoader` (`WorkloadProvider`, `TargetProvider`).

## Links

- [Eclipse RDF4J project](https://projects.eclipse.org/projects/technology.rdf4j) and [documentation](https://rdf4j.org/documentation/)
- [Report a benchmark issue](https://github.com/eclipse-rdf4j/rdf4j-benchmarks/issues)
- [Contribute](CONTRIBUTING.md) · [Code of conduct](CODE_OF_CONDUCT.md) · [Security](SECURITY.md)
- [License](LICENSE) and [notices](NOTICE.md)
