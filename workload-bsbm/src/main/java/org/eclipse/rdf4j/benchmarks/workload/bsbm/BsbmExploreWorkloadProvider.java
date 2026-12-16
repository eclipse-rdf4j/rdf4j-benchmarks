/*
 * Copyright (c) 2026 Eclipse RDF4J contributors.
 * SPDX-License-Identifier: BSD-3-Clause
 * AI Disclosure: This file was largely generated with Claude Code (Claude Opus 5.5).
 */
package org.eclipse.rdf4j.benchmarks.workload.bsbm;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import org.eclipse.rdf4j.benchmarks.core.spec.Options;
import org.eclipse.rdf4j.benchmarks.core.workload.Dataset;
import org.eclipse.rdf4j.benchmarks.core.workload.DatasetCache;
import org.eclipse.rdf4j.benchmarks.core.workload.Expectation;
import org.eclipse.rdf4j.benchmarks.core.workload.FileDataset;
import org.eclipse.rdf4j.benchmarks.core.workload.QuerySpec;
import org.eclipse.rdf4j.benchmarks.core.workload.Workload;
import org.eclipse.rdf4j.benchmarks.core.workload.WorkloadProvider;

/**
 * Workloads {@code bsbm-explore:<dataset>}: the BSBM Explore use case.
 * <p>
 * Queries {@code q1} to {@code q12} each execute {@code instances} parameter instantiations per operation; {@code q6}
 * (regex) is not part of the official query mix and runs only when selected. Query {@code mix} executes
 * {@code mixes} complete Explore query mixes (25 queries each) per operation; query mixes per hour (QMpH) are
 * {@code mixes * 3,600,000 / (ms per operation)}.
 * <p>
 * Variants: {@code bsbm-100} (pinned, 100 products) and {@code file} with option {@code path} for any dataset
 * produced by the BSBM data generator. Options: {@code seed} (default 808080, the BSBM driver default),
 * {@code instances} (default 10), {@code mixes} (default 10).
 * <p>
 * Results are validated by comparing them across targets; BSBM defines no fixed expected results.
 */
public final class BsbmExploreWorkloadProvider implements WorkloadProvider {

	static final long DEFAULT_SEED = 808080L;
	static final int QUERY_COUNT = 12;
	static final int OFF_MIX_QUERY = 6;

	@Override
	public String name() {
		return "bsbm-explore";
	}

	@Override
	public String description() {
		return "Berlin SPARQL Benchmark, Explore use case (12 query templates and the 25-query mix)";
	}

	@Override
	public List<String> variants() {
		return List.of("bsbm-100", "file");
	}

	@Override
	public Workload create(String id, String variant, Options options) {
		long seed = options.longValue("seed", DEFAULT_SEED);
		int instances = options.integer("instances", 10);
		int mixes = options.integer("mixes", 10);
		String path = options.string("path", null);
		options.rejectUnknown();
		if (instances < 1 || mixes < 1) {
			throw new IllegalArgumentException("instances and mixes must be at least 1");
		}

		Dataset dataset;
		if (variant.equals("file")) {
			if (path == null) {
				throw new IllegalArgumentException("bsbm-explore:file requires the option path=<file>");
			}
			try {
				dataset = FileDataset.ofLocalFile("bsbm-file", Path.of(path));
			} catch (IOException e) {
				throw new UncheckedIOException(e);
			}
		} else {
			if (path != null) {
				throw new IllegalArgumentException("Option path is only valid for bsbm-explore:file");
			}
			dataset = DatasetCache.dataset(variant);
		}

		BsbmDataIndex index = BsbmDataIndex.build(dataset);
		String[] templates = new String[QUERY_COUNT + 1];
		for (int q = 1; q <= QUERY_COUNT; q++) {
			templates[q] = resource("explore/query" + q + ".txt");
		}

		List<QuerySpec> queries = new ArrayList<>();
		for (int q = 1; q <= QUERY_COUNT; q++) {
			BsbmQueryGenerator generator = new BsbmQueryGenerator(index, seed * 31 + q);
			List<String> texts = new ArrayList<>();
			for (int i = 0; i < instances; i++) {
				texts.add(generator.instantiate(templates[q]));
			}
			QuerySpec spec = new QuerySpec("q" + q, "BSBM Explore Q" + q, "explore", texts, Expectation.NONE,
					q != OFF_MIX_QUERY, Map.of("instancesPerOp", Integer.toString(instances)));
			queries.add(spec);
		}

		int[] mix = Arrays.stream(resource("explore/querymix.txt").trim().split("\\s+"))
				.mapToInt(Integer::parseInt).toArray();
		BsbmQueryGenerator mixGenerator = new BsbmQueryGenerator(index, seed);
		List<String> mixTexts = new ArrayList<>();
		for (int m = 0; m < mixes; m++) {
			for (int q : mix) {
				mixTexts.add(mixGenerator.instantiate(templates[q]));
			}
		}
		queries.add(new QuerySpec("mix", "BSBM Explore query mix", "mix", mixTexts, Expectation.NONE, true,
				Map.of("mixesPerOp", Integer.toString(mixes), "queriesPerMix", Integer.toString(mix.length))));

		return new Workload(id, "BSBM Explore on " + dataset.id() + " (seed " + seed + ")", dataset, queries);
	}

	private static String resource(String name) {
		try (InputStream in = BsbmExploreWorkloadProvider.class.getResourceAsStream(name)) {
			if (in == null) {
				throw new IllegalStateException("Missing resource " + name);
			}
			return new String(in.readAllBytes(), StandardCharsets.UTF_8);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}
}
