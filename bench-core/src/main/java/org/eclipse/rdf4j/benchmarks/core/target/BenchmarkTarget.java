/*
 * Copyright (c) 2026 Eclipse RDF4J contributors.
 * SPDX-License-Identifier: BSD-3-Clause
 * AI Disclosure: This file was largely generated with Claude Code (Claude Opus 5.5).
 */
package org.eclipse.rdf4j.benchmarks.core.target;

import java.nio.file.Path;
import java.util.Map;

import org.eclipse.rdf4j.benchmarks.core.workload.Dataset;
import org.eclipse.rdf4j.repository.Repository;

/**
 * A store under test. Workloads use only {@link #repository()}, so in-process stores and remote SPARQL endpoints are
 * interchangeable.
 * <p>
 * Lifecycle: {@link #prepare(Path)} &rarr; {@link #load(Dataset)} (skipped if a persistent store was reused)
 * &rarr; {@link #awaitReady()} &rarr; queries via {@link #repository()} &rarr; {@link #close()}.
 */
public interface BenchmarkTarget extends AutoCloseable {

	/** Canonical target spec, e.g. {@code lmdb?forceSync=true}. */
	String id();

	/** The effective configuration, recorded with every result. */
	Map<String, String> config();

	/** Whether data survives {@link #close()} in the work directory, so that a loaded store can be reused. */
	boolean isPersistent();

	/** Creates or opens the store in the given (possibly non-empty) directory. */
	void prepare(Path workDir);

	LoadStats load(Dataset dataset);

	/** Blocks until the store is ready for queries (e.g. background indexing finished). */
	default void awaitReady() {
	}

	Repository repository();

	@Override
	void close();
}
