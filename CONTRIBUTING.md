<!--
Copyright (c) 2026 Eclipse RDF4J contributors.
SPDX-License-Identifier: BSD-3-Clause
AI Disclosure: This file was largely generated with OpenAI ChatGPT and Claude Code (Claude Opus 5.5).
-->

# Contributing to Eclipse RDF4J Benchmarks

Eclipse RDF4J is a Java framework for working with RDF data. This repository is for reproducible performance benchmarks. For the framework itself, see [RDF4J on GitHub](https://github.com/eclipse-rdf4j/rdf4j). The [project website](https://rdf4j.org/), [documentation](https://rdf4j.org/documentation/), and [Eclipse project page](https://projects.eclipse.org/projects/technology.rdf4j) have more information.

This repository is subject to the [Eclipse Foundation Terms of Use](https://www.eclipse.org/legal/termsofuse.php) and the [Community Code of Conduct](CODE_OF_CONDUCT.md).

## Discuss and submit a change

Use the [benchmark issue tracker](https://github.com/eclipse-rdf4j/rdf4j-benchmarks/issues) for benchmark work and the [RDF4J discussions](https://github.com/eclipse-rdf4j/rdf4j/discussions) for broader questions. For vulnerabilities, use the private route in [SECURITY.md](SECURITY.md).

1. Create an [Eclipse account](https://accounts.eclipse.org/user/register), if needed, and sign the [Eclipse Contributor Agreement](https://accounts.eclipse.org/user/eca). Use the same author email in Git that is associated with your Eclipse account. See the [ECA FAQ](https://www.eclipse.org/legal/ecafaq.php).
2. Fork [this repository](https://github.com/eclipse-rdf4j/rdf4j-benchmarks), branch from `main`, and make a focused change. The GitHub editor requires web commit sign-off. For local commits, `git commit -s` records your [Developer Certificate of Origin](https://developercertificate.org/) sign-off.
3. Open a pull request against `main`. Explain how to reproduce and verify the change. Keep any benchmark inputs, generated data, and results out of the commit unless their inclusion is intentional and reviewed.

## What to include with a benchmark

Record the engine revision, input versions and checksums, machine and storage setup, important configuration, the commands to run, and the expected results or correctness checks. Identify third-party code and data and their license and provenance. Follow the [Eclipse AI guidelines](https://www.eclipse.org/projects/handbook/#ai) when applicable.

Build and test with `mvn verify` (JDK 25). New workloads implement `WorkloadProvider` and new stores implement `TargetProvider` in `bench-core`. Register them with `java.util.ServiceLoader`, and declare expected results where they are known. Pin external datasets in `datasets.lock` instead of committing them. See the [README](README.md) for the concepts and commands.
