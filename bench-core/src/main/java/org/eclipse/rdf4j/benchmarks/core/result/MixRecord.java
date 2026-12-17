/*
 * Copyright (c) 2026 Eclipse RDF4J contributors.
 * SPDX-License-Identifier: BSD-3-Clause
 * AI Disclosure: This file was largely generated with Claude Code (Claude Opus 5.5).
 */
package org.eclipse.rdf4j.benchmarks.core.result;

import java.util.List;
import java.util.Map;

/**
 * One run of a query mix on one target by the scenario runner: {@code warmupMixes} unmeasured mixes, then
 * {@code mixes} measured mixes, drawn in turn by {@code clients} concurrent clients.
 *
 * @param wallMillis   wall-clock time of the measured mixes, from the start of the first to the end of the last
 * @param qmph         query mixes per hour: {@code mixes × 3,600,000 / wallMillis}
 * @param status       {@code OK}, or {@code FAILED} if an operation failed or timed out (the run still completes)
 * @param stateCheck   for mixes that modify data: statement count and order-independent hash of the store's content
 *                     after the run, comparable across targets; otherwise {@code null}
 * @param operations   statistics per query template, in the order of first occurrence in the mix
 * @param attributes   mix attributes, e.g. the template sequence
 */
public record MixRecord(String target, Map<String, String> targetConfig, String workload, String dataset,
		String mix, String mixName, int clients, int warmupMixes, int mixes, int operationsPerMix, long wallMillis,
		double qmph, String status, String detail, String stateCheck, List<OperationStats> operations,
		Map<String, String> attributes) {

	/**
	 * Measured executions of one query template, over all measured mixes and clients.
	 *
	 * @param kind      {@code QUERY} or {@code UPDATE}
	 * @param rows      total result rows of the successful executions (0 for updates)
	 * @param qps       executions per second of wall-clock time of the whole run
	 * @param percentiles of the successful executions' latency in milliseconds: p50, p95, p99
	 */
	public record OperationStats(String query, String kind, long count, long ok, long timeouts, long errors,
			long rows, double meanMillis, double minMillis, double p50Millis, double p95Millis, double p99Millis,
			double maxMillis, double qps, String firstError) {
	}
}
