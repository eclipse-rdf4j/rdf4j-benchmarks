/*
 * Copyright (c) 2026 Eclipse RDF4J contributors.
 * SPDX-License-Identifier: BSD-3-Clause
 * AI Disclosure: This file was largely generated with Claude Code (Claude Opus 5.5).
 */
package org.eclipse.rdf4j.benchmarks.core.target;

/**
 * Timings of loading a dataset into a target.
 *
 * @param statements      number of statements sent to the store
 * @param loadNanos       time to add all statements, excluding the final commit
 * @param commitNanos     time of the final commit
 * @param sizeOnDiskBytes store size after loading, or -1 if not applicable
 */
public record LoadStats(long statements, long loadNanos, long commitNanos, long sizeOnDiskBytes) {

	public long totalNanos() {
		return loadNanos + commitNanos;
	}
}
