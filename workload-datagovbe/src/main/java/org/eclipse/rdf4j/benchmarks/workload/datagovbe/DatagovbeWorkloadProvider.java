/*
 * Copyright (c) 2026 Eclipse RDF4J contributors.
 * SPDX-License-Identifier: BSD-3-Clause
 * AI Disclosure: This file was largely generated with Claude Code (Claude Opus 5.5).
 */
package org.eclipse.rdf4j.benchmarks.workload.datagovbe;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.eclipse.rdf4j.benchmarks.core.spec.Options;
import org.eclipse.rdf4j.benchmarks.core.workload.DatasetCache;
import org.eclipse.rdf4j.benchmarks.core.workload.Expectation;
import org.eclipse.rdf4j.benchmarks.core.workload.QuerySpec;
import org.eclipse.rdf4j.benchmarks.core.workload.Workload;
import org.eclipse.rdf4j.benchmarks.core.workload.WorkloadProvider;

/**
 * Workload {@code datagovbe}: the queries of the store {@code QueryBenchmark} classes in RDF4J on the datagovbe DCAT
 * catalogue (pinned in {@code datasets.lock}).
 */
public final class DatagovbeWorkloadProvider implements WorkloadProvider {

	private record Entry(String id, String group, boolean enabled, Long expectedRows) {
	}

	/**
	 * Expected row counts, observed identically on MemoryStore, NativeStore and LmdbStore with RDF4J 6.1.0. Not
	 * pinned: {@code long-chain} and the three slow queries. They run only when selected: {@code long-chain} exceeds
	 * the default 120 s query timeout on NativeStore and LmdbStore.
	 */
	private static final List<Entry> ENTRIES = List.of(
			new Entry("query1", "group-by", true, 5L),
			new Entry("query4", "complex", true, 1485L),
			new Entry("query10", "complex", true, 109026L),
			new Entry("query7-pathexpression1", "property-path", true, 24860L),
			new Entry("query8-pathexpression2", "property-path", true, 11767L),
			new Entry("zero-or-more", "property-path", true, 30L),
			new Entry("different-datasets-with-similar-distributions", "join", true, 196L),
			new Entry("long-chain", "join", false, null),
			new Entry("lots-of-optional", "optional", true, 67371L),
			new Entry("nested-optionals", "optional", true, 8L),
			new Entry("optional-lhs-filter", "optional", true, 34904L),
			new Entry("optional-rhs-filter", "optional", true, 37917L),
			new Entry("optional-lhs-filter-memory", "optional", true, 34904L),
			new Entry("optional-rhs-filter-memory", "optional", true, 37917L),
			new Entry("minus", "minus", true, 10514L),
			new Entry("ordered-union-limit", "union", true, 250L),
			new Entry("query-distinct-predicates", "distinct", true, 55L),
			new Entry("simple-filter-not", "filter", true, 1365L),
			new Entry("sub-select", "sub-select", true, 16035L),
			new Entry("multiple-sub-select", "sub-select", true, 27881L),
			new Entry("count-all", "aggregate", true, 1L),
			new Entry("common-themes", "slow", false, null),
			new Entry("particularly-large-join-surface", "slow", false, null),
			new Entry("wild-card-chain-with-common-ends", "slow", false, null));

	@Override
	public String name() {
		return "datagovbe";
	}

	@Override
	public String description() {
		return "RDF4J store QueryBenchmark queries on the datagovbe DCAT catalogue";
	}

	@Override
	public List<String> variants() {
		return List.of("default");
	}

	@Override
	public Workload create(String id, String variant, Options options) {
		options.rejectUnknown();
		List<QuerySpec> queries = new ArrayList<>();
		for (Entry e : ENTRIES) {
			QuerySpec spec = new QuerySpec(e.id(), e.id(), e.group(), List.of(read(e.id() + ".rq")),
					e.expectedRows() == null ? Expectation.NONE : Expectation.rows(e.expectedRows()), e.enabled(),
					Map.of());
			queries.add(spec);
		}
		return new Workload(id, "datagovbe DCAT catalogue with the RDF4J store QueryBenchmark queries",
				DatasetCache.dataset("datagovbe"), queries);
	}

	private static String read(String resource) {
		try (InputStream in = DatagovbeWorkloadProvider.class.getResourceAsStream(resource)) {
			if (in == null) {
				throw new IllegalStateException("Missing query resource " + resource);
			}
			return new String(in.readAllBytes(), StandardCharsets.UTF_8);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}
}
