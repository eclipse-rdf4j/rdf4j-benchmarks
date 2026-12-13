/*
 * Copyright (c) 2026 Eclipse RDF4J contributors.
 * SPDX-License-Identifier: BSD-3-Clause
 * AI Disclosure: This file was largely generated with Claude Code (Claude Opus 5.5).
 */
package org.eclipse.rdf4j.benchmarks.core.result;

import java.util.Map;

/**
 * Loading a dataset into a target before validation. Measured once (informational); repeated load measurements are
 * {@link Measurement}s with phase {@code load}.
 *
 * @param reused true if a cached persistent store was reused, in which case no timings are available
 */
public record LoadRecord(String target, Map<String, String> targetConfig, String workload, String dataset,
		String datasetFingerprint, boolean reused, long statements, long loadMillis, long commitMillis,
		long sizeOnDiskBytes) {
}
