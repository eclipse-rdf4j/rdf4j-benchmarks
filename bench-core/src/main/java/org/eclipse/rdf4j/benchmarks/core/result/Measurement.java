/*
 * Copyright (c) 2026 Eclipse RDF4J contributors.
 * SPDX-License-Identifier: BSD-3-Clause
 * AI Disclosure: This file was largely generated with Claude Code (Claude Opus 5.5).
 */
package org.eclipse.rdf4j.benchmarks.core.result;

import java.util.List;
import java.util.Map;

/**
 * One measured benchmark: a query (or load) on one target.
 *
 * @param phase        {@code query} or {@code load}
 * @param query        query id, or {@code load}
 * @param textsPerOp   number of query texts executed by one operation
 * @param mode         JMH mode, e.g. {@code avgt} or {@code ss}
 * @param unit         score unit, e.g. {@code ms/op}
 * @param scoreError   half-width of the 99.9% confidence interval, NaN if unknown
 * @param samples      raw per-iteration scores, flattened over forks
 * @param attributes   query attributes, e.g. {@code mixesPerOp}
 */
public record Measurement(String phase, String target, Map<String, String> targetConfig, String workload,
		String dataset, String query, String queryName, String group, int textsPerOp, String mode, String unit,
		double score, double scoreError, List<Double> samples, Map<String, String> attributes) {
}
