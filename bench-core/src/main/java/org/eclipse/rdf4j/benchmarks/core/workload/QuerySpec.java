/*
 * Copyright (c) 2026 Eclipse RDF4J contributors.
 * SPDX-License-Identifier: BSD-3-Clause
 * AI Disclosure: This file was largely generated with Claude Code (Claude Opus 5.5).
 */
package org.eclipse.rdf4j.benchmarks.core.workload;

import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * One measured unit of a workload. One benchmark operation executes all {@link #texts()} in order, so that a
 * parameterized query (e.g. a BSBM template) is measured over a fixed set of instances and a query mix is measured as
 * a whole.
 *
 * @param id               stable identifier within the workload, used on the command line and in results
 * @param name             human-readable name
 * @param group            feature group or category (e.g. {@code optional}, {@code explore}, {@code mix})
 * @param texts            the SPARQL query strings executed by one operation
 * @param expectation      expected result, or {@link Expectation#NONE}
 * @param enabledByDefault {@code false} for queries that are too slow for routine runs; they run only when selected
 *                         explicitly
 * @param attributes       extra metadata copied into the results (e.g. {@code mixesPerOp})
 */
public record QuerySpec(String id, String name, String group, List<String> texts, Expectation expectation,
		boolean enabledByDefault, Map<String, String> attributes) {

	public QuerySpec {
		Objects.requireNonNull(id, "id");
		if (!id.matches("[A-Za-z0-9._-]+")) {
			throw new IllegalArgumentException("Query id must match [A-Za-z0-9._-]+: " + id);
		}
		texts = List.copyOf(texts);
		if (texts.isEmpty()) {
			throw new IllegalArgumentException("Query " + id + " has no query text");
		}
		expectation = expectation == null ? Expectation.NONE : expectation;
		attributes = attributes == null ? Map.of() : Map.copyOf(attributes);
	}

	public static QuerySpec of(String id, String name, String group, String text, Expectation expectation) {
		return new QuerySpec(id, name, group, List.of(text), expectation, true, Map.of());
	}

	public QuerySpec disabledByDefault() {
		return new QuerySpec(id, name, group, texts, expectation, false, attributes);
	}
}
