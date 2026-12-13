/*
 * Copyright (c) 2026 Eclipse RDF4J contributors.
 * SPDX-License-Identifier: BSD-3-Clause
 * AI Disclosure: This file was largely generated with Claude Code (Claude Opus 5.5).
 */
package org.eclipse.rdf4j.benchmarks.core.workload;

/**
 * What a query must return. Both parts are optional; a {@code null} component is not checked. Queries without a
 * fixed expectation are still compared across targets against the reference target.
 *
 * @param rows       expected number of result rows (statements for graph queries) summed over all query texts
 * @param countValue expected value of the {@code ?count} binding of a single-row aggregate result
 */
public record Expectation(Long rows, Long countValue) {

	public static final Expectation NONE = new Expectation(null, null);

	public static Expectation rows(long rows) {
		return new Expectation(rows, null);
	}

	public boolean isEmpty() {
		return rows == null && countValue == null;
	}
}
