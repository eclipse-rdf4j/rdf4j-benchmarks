/*
 * Copyright (c) 2026 Eclipse RDF4J contributors.
 * SPDX-License-Identifier: BSD-3-Clause
 * AI Disclosure: This file was largely generated with Claude Code (Claude Opus 5.5).
 */
package org.eclipse.rdf4j.benchmarks.core.result;

/**
 * The validation outcome of one query on one target.
 *
 * @param reference the target whose result was used for the cross-target comparison
 * @param rows      the number of result rows, or -1 on error
 * @param millis    time to compute the result once (cold, informational only)
 */
public record ValidationRecord(String target, String workload, String query, Status status, String detail,
		String reference, long rows, long millis) {

	public enum Status {
		/** Expectation met and result equal to the reference target's result. */
		OK(false),
		/** Same number of rows as the reference but different rows, for a query with LIMIT/OFFSET where ties may
		 * legitimately select different rows. Reported as a warning. */
		DIFFERS_UNDER_LIMIT(false),
		/** The declared expectation (row count or ?count value) was not met. */
		EXPECTATION_FAILED(true),
		/** The result differs from the reference target's result. */
		MISMATCH(true),
		/** The query did not finish within the validation timeout. */
		TIMEOUT(true),
		/** The query failed. */
		ERROR(true);

		private final boolean failure;

		Status(boolean failure) {
			this.failure = failure;
		}

		public boolean isFailure() {
			return failure;
		}
	}
}
