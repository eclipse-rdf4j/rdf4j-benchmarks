/*
 * Copyright (c) 2026 Eclipse RDF4J contributors.
 * SPDX-License-Identifier: BSD-3-Clause
 * AI Disclosure: This file was largely generated with Claude Code (Claude Opus 5.5).
 */
package org.eclipse.rdf4j.benchmarks.workload.sparqloscope;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.eclipse.rdf4j.benchmarks.core.spec.Options;
import org.eclipse.rdf4j.benchmarks.core.workload.Dataset;
import org.eclipse.rdf4j.benchmarks.core.workload.DatasetCache;
import org.eclipse.rdf4j.benchmarks.core.workload.DatasetLock;
import org.eclipse.rdf4j.benchmarks.core.workload.Expectation;
import org.eclipse.rdf4j.benchmarks.core.workload.FileDataset;
import org.eclipse.rdf4j.benchmarks.core.workload.QuerySpec;
import org.eclipse.rdf4j.benchmarks.core.workload.Workload;
import org.eclipse.rdf4j.benchmarks.core.workload.WorkloadProvider;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;

/**
 * Workload {@code sparqloscope}: a Sparqloscope query set (https://github.com/ad-freiburg/sparqloscope), about 100
 * queries that each exercise one SPARQL feature, generated for one particular dataset by
 * {@code scripts/sparqloscope-generate.sh}.
 * <p>
 * A query set names resources and values of its dataset, so it only fits that dataset: the set records the dataset's
 * SHA-256 checksum, and the workload refuses any other data. Variants:
 * <ul>
 * <li>{@code bsbm-100} (default): the pinned BSBM dataset from {@code datasets.lock}.</li>
 * <li>{@code bsbm-10000}: BSBM with 10,000 products (3.5 million triples), generated with
 * {@code scripts/bsbm-generate.sh 10000}; pass the file with {@code path=<dataset.nt>}.</li>
 * <li>{@code file}: any set written by the script, with {@code queries=<set.yaml>} and {@code path=<dataset>}.</li>
 * </ul>
 */
public final class SparqloscopeWorkloadProvider implements WorkloadProvider {

	/** A query set shipped with this module, with the hint how to get its dataset. */
	private record Bundled(String variant, String datasetHint) {
	}

	private static final List<Bundled> BUNDLED = List.of(
			new Bundled("bsbm-100", "the pinned dataset bsbm-100 is downloaded automatically"),
			new Bundled("bsbm-10000", "generate it with scripts/bsbm-generate.sh 10000"));

	/**
	 * Queries of a bundled set that run only when selected with {@code --queries}, and why. With RDF4J 6.1.0,
	 * {@code exists-join-3-chain-2} exceeds the default 120 s query timeout on MemoryStore, NativeStore and
	 * LmdbStore with 10,000 products: the join optimizer orders the patterns inside FILTER EXISTS as if the outer
	 * variable {@code ?b} were unbound and scans all {@code rdfs:label} statements for every outer row.
	 */
	static final Map<String, Set<String>> ONLY_WHEN_SELECTED = Map.of(
			"bsbm-10000", Set.of("exists-join-3-chain-2"));

	/** A parsed query set. */
	record QuerySet(String title, String datasetFile, String sha256, List<QuerySpec> queries) {
	}

	@Override
	public String name() {
		return "sparqloscope";
	}

	@Override
	public String description() {
		return "Sparqloscope SPARQL feature queries, generated for BSBM data";
	}

	@Override
	public List<String> variants() {
		List<String> variants = new ArrayList<>();
		BUNDLED.forEach(b -> variants.add(b.variant()));
		variants.add("file");
		return variants;
	}

	@Override
	public Workload create(String id, String variant, Options options) {
		String path = options.string("path", null);
		String queries = variant.equals("file") ? options.string("queries", null) : null;
		options.rejectUnknown();

		QuerySet set;
		String hint;
		if (variant.equals("file")) {
			if (queries == null || path == null) {
				throw new IllegalArgumentException(
						"Variant file requires the options queries=<set.yaml> and path=<dataset file>");
			}
			set = read(Path.of(queries));
			hint = "the query set " + queries + " was generated for " + set.datasetFile();
		} else {
			set = bundled(variant);
			hint = BUNDLED.stream()
					.filter(b -> b.variant().equals(variant))
					.findFirst()
					.orElseThrow()
					.datasetHint();
		}
		Set<String> onlyWhenSelected = ONLY_WHEN_SELECTED.getOrDefault(variant, Set.of());
		List<QuerySpec> specs = set.queries()
				.stream()
				.map(q -> onlyWhenSelected.contains(q.id()) ? q.disabledByDefault() : q)
				.toList();
		return new Workload(id, "Sparqloscope queries for " + set.title(), dataset(variant, set, path, hint),
				specs);
	}

	private static Dataset dataset(String variant, QuerySet set, String path, String hint) {
		if (path != null) {
			FileDataset dataset;
			try {
				dataset = FileDataset.ofLocalFile("sparqloscope-" + variant, Path.of(path));
			} catch (IOException e) {
				throw new UncheckedIOException("Cannot read dataset " + path, e);
			}
			if (!dataset.fingerprint().equals("sha256:" + set.sha256())) {
				throw new IllegalArgumentException("Dataset " + path + " has checksum " + dataset.fingerprint()
						+ ", but the Sparqloscope set " + set.title() + " was generated for " + set.datasetFile()
						+ " with sha256:" + set.sha256() + " (" + hint + ")");
			}
			return dataset;
		}
		DatasetLock.Entry entry = DatasetLock.find(variant).orElse(null);
		if (entry == null) {
			throw new IllegalArgumentException("Variant " + variant + " requires the option path=<"
					+ set.datasetFile() + ">: " + hint + " (sha256:" + set.sha256() + ")");
		}
		if (!entry.sha256().equals(set.sha256())) {
			throw new IllegalStateException("datasets.lock pins " + variant + " to sha256:" + entry.sha256()
					+ ", but its Sparqloscope set was generated for sha256:" + set.sha256());
		}
		return DatasetCache.dataset(variant);
	}

	static QuerySet bundled(String variant) {
		String resource = variant + ".yaml";
		try (InputStream in = SparqloscopeWorkloadProvider.class.getResourceAsStream(resource)) {
			if (in == null) {
				throw new IllegalStateException("Missing query set resource " + resource);
			}
			return parse(in, resource);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	static QuerySet read(Path file) {
		if (!Files.isRegularFile(file)) {
			throw new IllegalArgumentException("Query set not found: " + file);
		}
		try (InputStream in = Files.newInputStream(file)) {
			return parse(in, file.toString());
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	static QuerySet parse(InputStream in, String source) throws IOException {
		JsonNode root = new ObjectMapper(new YAMLFactory()).readTree(in);
		String sha256 = text(root.path("dataset"), "sha256", source);
		if (!sha256.matches("[0-9a-f]{64}")) {
			throw new IllegalArgumentException(source + ": dataset.sha256 is not a SHA-256 checksum: " + sha256);
		}
		List<QuerySpec> queries = new ArrayList<>();
		Set<String> names = new HashSet<>();
		for (JsonNode q : root.path("queries")) {
			String name = text(q, "name", source);
			if (!names.add(name)) {
				throw new IllegalArgumentException(source + ": duplicate query " + name);
			}
			String description = q.path("description").asText("");
			queries.add(new QuerySpec(name, name, q.path("group").asText("other"), List.of(text(q, "query", source)),
					Expectation.NONE, true, description.isEmpty() ? Map.of() : Map.of("description", description)));
		}
		if (queries.isEmpty()) {
			throw new IllegalArgumentException(source + ": no queries");
		}
		return new QuerySet(text(root, "title", source), text(root.path("dataset"), "file", source), sha256,
				List.copyOf(queries));
	}

	private static String text(JsonNode node, String field, String source) {
		JsonNode value = node.get(field);
		if (value == null || !value.isTextual() || value.asText().isBlank()) {
			throw new IllegalArgumentException(source + ": missing " + field);
		}
		return value.asText();
	}
}
