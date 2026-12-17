/*
 * Copyright (c) 2026 Eclipse RDF4J contributors.
 * SPDX-License-Identifier: BSD-3-Clause
 * AI Disclosure: This file was largely generated with Claude Code (Claude Opus 5.5).
 */
package org.eclipse.rdf4j.benchmarks.workload.bsbm;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

import org.eclipse.rdf4j.benchmarks.core.spec.Options;
import org.eclipse.rdf4j.benchmarks.core.workload.Dataset;
import org.eclipse.rdf4j.benchmarks.core.workload.DatasetCache;
import org.eclipse.rdf4j.benchmarks.core.workload.Expectation;
import org.eclipse.rdf4j.benchmarks.core.workload.FileDataset;
import org.eclipse.rdf4j.benchmarks.core.workload.MixSpec;
import org.eclipse.rdf4j.benchmarks.core.workload.Operation;
import org.eclipse.rdf4j.benchmarks.core.workload.QuerySpec;
import org.eclipse.rdf4j.benchmarks.core.workload.Workload;
import org.eclipse.rdf4j.benchmarks.core.workload.WorkloadProvider;

/**
 * The BSBM use cases as workloads. Every workload has the variants {@code bsbm-100} (pinned, 100 products) and
 * {@code file} with option {@code path} for any dataset produced by the BSBM data generator, and the options
 * {@code seed} (default 808080, the BSBM driver default), {@code instances} (default 10) and {@code mixes}
 * (default 10).
 * <p>
 * Queries {@code q<N>} each execute {@code instances} parameter instantiations per JMH operation; query {@code mix}
 * executes {@code mixes} complete query mixes per JMH operation. The scenario runner executes the workload's mix with
 * concurrent clients and reports query mixes per hour (QMpH).
 * <p>
 * Results are validated by comparing them across targets; BSBM defines no fixed expected results.
 */
public final class BsbmWorkloadProviders {

	static final long DEFAULT_SEED = 808080L;

	private BsbmWorkloadProviders() {
	}

	/** {@code bsbm-explore}: 12 templates; {@code q6} (regex) is not in the official mix and runs only when selected. */
	public static final class Explore implements WorkloadProvider {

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
			Settings s = Settings.of(variant, options, false);
			BsbmDataIndex index = BsbmDataIndex.build(s.dataset);
			List<BsbmTemplate> templates = templates("explore", QUERY_COUNT);
			List<QuerySpec> queries = templateQueries(templates, index, s, "explore", q -> q != OFF_MIX_QUERY);
			List<Step> mix = steps("explore", templates, "q");
			queries.add(mixQuery("BSBM Explore query mix", mix, index, s));
			return new Workload(id, "BSBM Explore on " + s.dataset.id() + " (seed " + s.seed + ")", s.dataset,
					queries, List.of(mixSpec("explore", "BSBM Explore query mix", mix, index, s, null, 0)));
		}
	}

	/** {@code bsbm-bi}: the 8 Business Intelligence templates and their 15-query mix. */
	public static final class Bi implements WorkloadProvider {

		static final int QUERY_COUNT = 8;

		@Override
		public String name() {
			return "bsbm-bi";
		}

		@Override
		public String description() {
			return "Berlin SPARQL Benchmark, Business Intelligence use case (8 query templates and the 15-query mix)";
		}

		@Override
		public List<String> variants() {
			return List.of("bsbm-100", "file");
		}

		@Override
		public Workload create(String id, String variant, Options options) {
			Settings s = Settings.of(variant, options, false);
			BsbmDataIndex index = BsbmDataIndex.build(s.dataset);
			List<BsbmTemplate> templates = templates("bi", QUERY_COUNT);
			List<QuerySpec> queries = templateQueries(templates, index, s, "bi", q -> true);
			List<Step> mix = steps("bi", templates, "q");
			queries.add(mixQuery("BSBM BI query mix", mix, index, s));
			return new Workload(id, "BSBM Business Intelligence on " + s.dataset.id() + " (seed " + s.seed + ")",
					s.dataset, queries, List.of(mixSpec("bi", "BSBM BI query mix", mix, index, s, null, 0)));
		}
	}

	/**
	 * {@code bsbm-explore-update}: each mix is the update mix (insert a transaction of the generator's update dataset,
	 * delete an offer: {@code u1 u2 u1 u2 u2}) followed by the Explore mix. Needs the option {@code updates} with the
	 * update dataset written by the generator together with the base dataset ({@code -ud}); each mix consumes two of
	 * its transactions. The mix modifies data, so it only runs in the scenario runner, on a private copy of the store.
	 */
	public static final class ExploreUpdate implements WorkloadProvider {

		static final int UPDATE_QUERY_COUNT = 2;

		@Override
		public String name() {
			return "bsbm-explore-update";
		}

		@Override
		public String description() {
			return "Berlin SPARQL Benchmark, Explore and Update use case (5 updates and the 25-query Explore mix)";
		}

		@Override
		public List<String> variants() {
			return List.of("file");
		}

		@Override
		public Workload create(String id, String variant, Options options) {
			Settings s = Settings.of(variant, options, true);
			BsbmDataIndex index = BsbmDataIndex.build(s.dataset);
			List<Step> mix = new ArrayList<>(steps("update", templates("update", UPDATE_QUERY_COUNT), "u"));
			mix.addAll(steps("explore", templates("explore", Explore.QUERY_COUNT), "q"));
			long inserts = mix.stream().filter(st -> st.template.paramTypes().containsValue("UpdateTransactionData"))
					.count();
			long transactions = BsbmUpdateStream.countTransactions(s.updates);
			if (transactions < inserts) {
				throw new IllegalArgumentException("Update data " + s.updates + " has " + transactions
						+ " transactions; one mix needs " + inserts);
			}
			return new Workload(id, "BSBM Explore and Update on " + s.dataset.id() + " (seed " + s.seed + ")",
					s.dataset, List.of(), List.of(mixSpec("explore-update", "BSBM Explore and Update mix", mix,
							index, s, s.updates, transactions / inserts)));
		}
	}

	/** One position of a query mix: the template and the id its operations are reported under. */
	record Step(String id, BsbmTemplate template) {
	}

	/** The options shared by all BSBM workloads. */
	private record Settings(Dataset dataset, long seed, int instances, int mixes, Path updates) {

		static Settings of(String variant, Options options, boolean needsUpdates) {
			long seed = options.longValue("seed", DEFAULT_SEED);
			int instances = options.integer("instances", 10);
			int mixes = options.integer("mixes", 10);
			String path = options.string("path", null);
			String updates = needsUpdates ? options.string("updates", null) : null;
			options.rejectUnknown();
			if (instances < 1 || mixes < 1) {
				throw new IllegalArgumentException("instances and mixes must be at least 1");
			}
			Dataset dataset;
			if (variant.equals("file")) {
				if (path == null) {
					throw new IllegalArgumentException("Variant file requires the option path=<file>");
				}
				try {
					dataset = FileDataset.ofLocalFile("bsbm-file", Path.of(path));
				} catch (IOException e) {
					throw new UncheckedIOException(e);
				}
			} else {
				if (path != null) {
					throw new IllegalArgumentException("Option path is only valid for variant file");
				}
				dataset = DatasetCache.dataset(variant);
			}
			Path updatesPath = null;
			if (needsUpdates) {
				if (updates == null) {
					throw new IllegalArgumentException("Option updates=<file> is required: the update dataset "
							+ "(dataset_update.nt) written by the BSBM generator with -ud");
				}
				updatesPath = Path.of(updates);
				if (!Files.isRegularFile(updatesPath)) {
					throw new IllegalArgumentException("Update data not found: " + updatesPath);
				}
			}
			return new Settings(dataset, seed, instances, mixes, updatesPath);
		}
	}

	static List<BsbmTemplate> templates(String useCase, int count) {
		List<BsbmTemplate> templates = new ArrayList<>();
		for (int q = 1; q <= count; q++) {
			templates.add(BsbmTemplate.load(useCase, q));
		}
		return templates;
	}

	/** The use case's mix as steps; template numbers are 1-based indexes into {@code templates}. */
	static List<Step> steps(String useCase, List<BsbmTemplate> templates, String idPrefix) {
		return BsbmTemplate.mix(useCase).stream()
				.map(n -> new Step(idPrefix + n, templates.get(n - 1)))
				.toList();
	}

	private static List<QuerySpec> templateQueries(List<BsbmTemplate> templates, BsbmDataIndex index,
			Settings s, String group, java.util.function.IntPredicate enabled) {
		List<QuerySpec> queries = new ArrayList<>();
		for (BsbmTemplate t : templates) {
			int q = t.number();
			BsbmQueryGenerator generator = new BsbmQueryGenerator(index, s.seed * 31 + q);
			List<String> texts = new ArrayList<>();
			for (int i = 0; i < s.instances; i++) {
				texts.add(generator.instantiate(t));
			}
			queries.add(new QuerySpec("q" + q, "BSBM " + label(t) + " Q" + q, group, texts, Expectation.NONE,
					enabled.test(q), Map.of("instancesPerOp", Integer.toString(s.instances))));
		}
		return queries;
	}

	/** The JMH query {@code mix}: {@code mixes} read-only mixes per operation. */
	private static QuerySpec mixQuery(String name, List<Step> mix, BsbmDataIndex index, Settings s) {
		BsbmQueryGenerator generator = new BsbmQueryGenerator(index, s.seed);
		List<String> texts = new ArrayList<>();
		for (int m = 0; m < s.mixes; m++) {
			for (Step step : mix) {
				texts.add(generator.instantiate(step.template));
			}
		}
		return new QuerySpec("mix", name, "mix", texts, Expectation.NONE, true,
				Map.of("mixesPerOp", Integer.toString(s.mixes), "queriesPerMix", Integer.toString(mix.size())));
	}

	private static MixSpec mixSpec(String id, String name, List<Step> mix, BsbmDataIndex index, Settings s,
			Path updates, long maxMixes) {
		Map<String, String> attributes = new TreeMap<>();
		attributes.put("sequence", mix.stream().map(Step::id).collect(Collectors.joining(" ")));
		attributes.put("seed", Long.toString(s.seed));
		if (updates != null) {
			attributes.put("updates", updates.toString());
		}
		boolean modifies = mix.stream().anyMatch(st -> st.template.isUpdate());
		return new MixSpec(id, name, mix.size(), modifies, maxMixes, attributes, () -> {
			BsbmUpdateStream stream = updates == null ? null : new BsbmUpdateStream(updates);
			BsbmQueryGenerator generator = new BsbmQueryGenerator(index, s.seed, stream);
			return new MixSpec.Generator() {
				@Override
				public List<Operation> nextMix() {
					List<Operation> ops = new ArrayList<>(mix.size());
					for (Step step : mix) {
						String text = generator.instantiate(step.template);
						ops.add(step.template.isUpdate() ? Operation.update(step.id, text)
								: Operation.query(step.id, text));
					}
					return ops;
				}

				@Override
				public void close() {
					if (stream != null) {
						stream.close();
					}
				}
			};
		});
	}

	private static String label(BsbmTemplate t) {
		return switch (t.useCase()) {
		case "explore" -> "Explore";
		case "bi" -> "BI";
		default -> "Update";
		};
	}
}
