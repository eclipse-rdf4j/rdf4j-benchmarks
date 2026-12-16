/*
 * Copyright (c) 2026 Eclipse RDF4J contributors.
 * SPDX-License-Identifier: BSD-3-Clause
 * AI Disclosure: This file was largely generated with Claude Code (Claude Opus 5.5).
 */
package org.eclipse.rdf4j.benchmarks.workload.themes;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalLong;

import org.eclipse.rdf4j.benchmarks.core.spec.Options;
import org.eclipse.rdf4j.benchmarks.core.workload.Expectation;
import org.eclipse.rdf4j.benchmarks.core.workload.GeneratedDataset;
import org.eclipse.rdf4j.benchmarks.core.workload.QuerySpec;
import org.eclipse.rdf4j.benchmarks.core.workload.Workload;
import org.eclipse.rdf4j.benchmarks.core.workload.WorkloadProvider;
import org.eclipse.rdf4j.benchmarks.workload.themes.ThemeDataSetGenerator.Theme;
import org.eclipse.rdf4j.common.annotation.Experimental;
import org.eclipse.rdf4j.rio.RDFHandler;
import org.eclipse.rdf4j.rio.helpers.RDFHandlerWrapper;

/**
 * Workloads {@code themes:<theme>}: the 13 catalog queries of a theme ({@code q0} to {@code q12}), each with the
 * expected row count and, where defined, the expected {@code ?count} value.
 * <p>
 * Option {@code data}:
 * <ul>
 * <li>{@code all} (default): the union of all theme datasets, each theme in its own named graph (about 14.8 million
 * statements). This is how RDF4J's {@code ThemeQueryBenchmark} loads the data, and the expected counts of the
 * catalog refer to it. All theme workloads share this dataset, so a cached on-disk store is loaded only once.</li>
 * <li>{@code theme}: only the theme's own dataset. Much smaller; not available for the {@code analytics} and
 * {@code exploration} themes, which query the union of the others.</li>
 * </ul>
 */
public final class ThemesWorkloadProvider implements WorkloadProvider {

	/**
	 * Identifies the migrated generator and catalog. Change it whenever generated data or queries change, so that
	 * cached stores and results are not mixed up.
	 */
	static final String CATALOG_VERSION = "rdf4j-be1f4ad2";

	@Override
	public String name() {
		return "themes";
	}

	@Override
	public String description() {
		return "Generated theme datasets with 13 catalog queries each (experimental themes: "
				+ String.join(", ", experimentalVariants()) + ")";
	}

	@Override
	public List<String> variants() {
		List<String> variants = new ArrayList<>();
		variants.add(variant(Theme.LIBRARY));
		for (Theme theme : Theme.values()) {
			if (theme != Theme.LIBRARY) {
				variants.add(variant(theme));
			}
		}
		return variants;
	}

	@Override
	public Workload create(String id, String variant, Options options) {
		String data = options.string("data", "all");
		options.rejectUnknown();
		Theme theme = Theme.valueOf(variant.toUpperCase(Locale.ROOT).replace('-', '_'));
		GeneratedDataset dataset;
		if (data.equals("all")) {
			dataset = new GeneratedDataset("themes-all", "themes/ALL/" + CATALOG_VERSION, handler -> {
				handler.startRDF();
				RDFHandler body = new RDFHandlerWrapper(handler) {
					@Override
					public void startRDF() {
					}

					@Override
					public void endRDF() {
					}
				};
				for (Theme t : Theme.values()) {
					ThemeDataSetGenerator.generate(t, body);
				}
				handler.endRDF();
			});
		} else if (data.equals("theme")) {
			if (theme == Theme.ANALYTICS || theme == Theme.EXPLORATION) {
				throw new IllegalArgumentException("Theme " + variant
						+ " queries the union of all themes; use data=all");
			}
			dataset = new GeneratedDataset("theme-" + variant, "themes/" + theme.name() + "/" + CATALOG_VERSION,
					handler -> ThemeDataSetGenerator.generate(theme, handler));
		} else {
			throw new IllegalArgumentException("Option data must be 'all' or 'theme', not '" + data + "'");
		}
		List<BenchmarkQuery> catalog = ThemeQueryCatalog.benchmarkQueriesFor(theme);
		List<QuerySpec> queries = new ArrayList<>();
		for (int i = 0; i < catalog.size(); i++) {
			BenchmarkQuery q = catalog.get(i);
			OptionalLong count = ThemeQueryCatalog.expectedCountBindingValueFor(theme, i);
			Expectation expectation = new Expectation(q.getExpectedCount(),
					count.isPresent() ? count.getAsLong() : null);
			queries.add(new QuerySpec("q" + i, q.getName(), variant, List.of(q.getQuery()), expectation, true,
					Map.of()));
		}
		return new Workload(id, "Theme " + variant + " on " + dataset.id(), dataset, queries);
	}

	static String variant(Theme theme) {
		return theme.name().toLowerCase(Locale.ROOT).replace('_', '-');
	}

	private static List<String> experimentalVariants() {
		return Arrays.stream(Theme.values()).filter(ThemesWorkloadProvider::isExperimental)
				.map(ThemesWorkloadProvider::variant).toList();
	}

	private static boolean isExperimental(Theme theme) {
		try {
			return Theme.class.getField(theme.name()).isAnnotationPresent(Experimental.class);
		} catch (NoSuchFieldException e) {
			return false;
		}
	}
}
