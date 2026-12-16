/*
 * Copyright (c) 2026 Eclipse RDF4J contributors.
 * SPDX-License-Identifier: BSD-3-Clause
 * AI Disclosure: This file was largely generated with Claude Code (Claude Opus 5.5).
 */
package org.eclipse.rdf4j.benchmarks.core.workload;

/**
 * One operation of a query mix: a SPARQL query or update, instantiated from a template.
 *
 * @param query id of the template the text was instantiated from, e.g. {@code q3}; operations are aggregated by it
 * @param kind  query (read-only) or update
 * @param text  the SPARQL text
 */
public record Operation(String query, Kind kind, String text) {

	public enum Kind {
		QUERY, UPDATE
	}

	public static Operation query(String query, String text) {
		return new Operation(query, Kind.QUERY, text);
	}

	public static Operation update(String query, String text) {
		return new Operation(query, Kind.UPDATE, text);
	}
}
