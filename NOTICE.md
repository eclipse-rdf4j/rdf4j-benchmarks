<!--
Copyright (c) 2026 Eclipse RDF4J contributors.
SPDX-License-Identifier: BSD-3-Clause
AI Disclosure: This file was largely generated with OpenAI ChatGPT and Claude Code (Claude Opus 5.5).
-->

# Notices for Eclipse RDF4J Benchmarks

This repository is maintained by the [Eclipse RDF4J project](https://projects.eclipse.org/projects/technology.rdf4j).

- Project website: https://rdf4j.org/
- Source repository: https://github.com/eclipse-rdf4j/rdf4j-benchmarks

## Copyright and license

Copyright is held by the respective authors or their employers. See the source files and Git history for attribution.

First-party material is made available under the [Eclipse Distribution License v1.0](https://www.eclipse.org/org/documents/edl-v10/), SPDX identifier **BSD-3-Clause**. The full text is in [LICENSE](LICENSE).

External material retains its own license. Contributions that redistribute third-party material must retain its notices and follow the [Eclipse IP due diligence process](https://www.eclipse.org/projects/handbook/#ip).

## Third-party content

- **Berlin SPARQL Benchmark (BSBM) query templates.** The query templates, parameter descriptions and query mixes in `workload-bsbm/src/main/resources/org/eclipse/rdf4j/benchmarks/workload/bsbm/` (`explore/`, `bi/`, `update/`) come from the BSBM tools (https://sourceforge.net/projects/bsbmtools/, SVN r81) and are licensed under the Apache License, Version 2.0. See the `NOTICE.md` in that directory. The Java test driver in `workload-bsbm` is a new implementation; it contains no BSBM tools code. `scripts/bsbm-generate.sh` downloads and runs the bsbmtools 0.2 data generator (GPL-3.0) at the user's request; it is not redistributed.
- **Sparqloscope query sets.** The query sets in `workload-sparqloscope/src/main/resources/org/eclipse/rdf4j/benchmarks/workload/sparqloscope/` are generated with Sparqloscope (https://github.com/ad-freiburg/sparqloscope, commit 61ad92f), Copyright 2024-2025 University of Freiburg, Chair of Algorithms and Data Structures, and are licensed under the Apache License, Version 2.0; each file carries this notice. `scripts/sparqloscope/query-templates.patch` is a change to the Sparqloscope query templates under the same license. `scripts/sparqloscope-generate.sh` downloads Sparqloscope and runs it, together with the QLever Docker image (Apache-2.0), at the user's request; neither is redistributed.
- **Migrated RDF4J code and queries.** `workload-themes` and `workload-datagovbe` contain code and queries from the Eclipse RDF4J repository (BSD-3-Clause). Each file records the commit it was taken from.

## Data (not redistributed)

Datasets are downloaded at run time from the URLs in `datasets.lock`, and are not part of this repository:

- `datagovbe`: based on https://github.com/Fedict/dcat (CC0 1.0 and potentially CC-BY-2.0), as modified in the Eclipse RDF4J repository.
- `bsbm-100`: BSBM data from the BSBM data generator, as stored in the Eclipse RDF4J repository.

## Build and test dependencies

The benchmarks use the Java Microbenchmark Harness (JMH, https://github.com/openjdk/jmh), licensed under GPL-2.0-only WITH Classpath-exception-2.0. JMH is a build and run-time dependency of the benchmark runner only; it is not redistributed in source form.

## Trademarks

Eclipse RDF4J is a trademark of the Eclipse Foundation. Other names may be trademarks of their respective owners.
