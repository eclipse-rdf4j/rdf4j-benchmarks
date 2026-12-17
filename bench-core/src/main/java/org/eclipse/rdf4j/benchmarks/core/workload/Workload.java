/*
 * Copyright (c) 2026 Eclipse RDF4J contributors.
 * SPDX-License-Identifier: BSD-3-Clause
 * AI Disclosure: This file was largely generated with Claude Code (Claude Opus 5.5).
 */
package org.eclipse.rdf4j.benchmarks.core.workload;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * A dataset plus the queries to run on it.
 *
 * @param id          the canonical workload spec, e.g. {@code themes:library}
 * @param description short description
 * @param dataset     the data to load into each target
 * @param queries     the queries, in a stable order
 * @param mixes       query mixes for the scenario runner; may be empty
 */
public record Workload(String id, String description, Dataset dataset, List<QuerySpec> queries,
		List<MixSpec> mixes) {

	public Workload(String id, String description, Dataset dataset, List<QuerySpec> queries) {
		this(id, description, dataset, queries, List.of());
	}

	public Workload {
		queries = List.copyOf(queries);
		mixes = List.copyOf(mixes);
		Set<String> mixIds = new HashSet<>();
		for (MixSpec m : mixes) {
			if (!mixIds.add(m.id())) {
				throw new IllegalArgumentException("Duplicate mix id " + m.id() + " in workload " + id);
			}
		}
		Set<String> ids = new HashSet<>();
		for (QuerySpec q : queries) {
			if (!ids.add(q.id())) {
				throw new IllegalArgumentException("Duplicate query id " + q.id() + " in workload " + id);
			}
		}
	}

	/** The mixes with the given ids, or all mixes for an empty selection. */
	public List<MixSpec> selectMixes(List<String> selection) {
		if (selection == null || selection.isEmpty()) {
			return mixes;
		}
		return selection.stream()
				.map(sel -> mixes.stream()
						.filter(m -> m.id().equals(sel))
						.findFirst()
						.orElseThrow(() -> new IllegalArgumentException("Workload " + id + " has no mix '" + sel
								+ "'; available: " + mixes.stream().map(MixSpec::id).collect(Collectors.joining(", ")))))
				.toList();
	}

	public QuerySpec query(String queryId) {
		return queries.stream()
				.filter(q -> q.id().equals(queryId))
				.findFirst()
				.orElseThrow(() -> new IllegalArgumentException("Workload " + id + " has no query '" + queryId
						+ "'; available: " + queries.stream().map(QuerySpec::id).collect(Collectors.joining(", "))));
	}

	/**
	 * Selects queries: an empty selection or {@code default} gives the queries enabled by default, {@code all} gives
	 * every query; otherwise the listed ids (a trailing {@code *} matches a prefix).
	 */
	public List<QuerySpec> select(List<String> selection) {
		if (selection == null || selection.isEmpty() || selection.equals(List.of("default"))) {
			return queries.stream().filter(QuerySpec::enabledByDefault).toList();
		}
		if (selection.equals(List.of("all"))) {
			return queries;
		}
		List<QuerySpec> result = new ArrayList<>();
		for (String sel : selection) {
			if (sel.endsWith("*")) {
				String prefix = sel.substring(0, sel.length() - 1);
				queries.stream().filter(q -> q.id().startsWith(prefix) && !result.contains(q)).forEach(result::add);
			} else {
				QuerySpec q = query(sel);
				if (!result.contains(q)) {
					result.add(q);
				}
			}
		}
		return result;
	}
}
