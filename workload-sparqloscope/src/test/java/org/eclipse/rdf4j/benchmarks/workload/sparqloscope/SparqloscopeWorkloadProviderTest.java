/*
 * Copyright (c) 2026 Eclipse RDF4J contributors.
 * SPDX-License-Identifier: BSD-3-Clause
 * AI Disclosure: This file was largely generated with Claude Code (Claude Opus 5.5).
 */
package org.eclipse.rdf4j.benchmarks.workload.sparqloscope;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import org.eclipse.rdf4j.benchmarks.core.spec.Options;
import org.eclipse.rdf4j.benchmarks.core.workload.DatasetLock;
import org.eclipse.rdf4j.benchmarks.core.workload.QuerySpec;
import org.eclipse.rdf4j.query.parser.sparql.SPARQLParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class SparqloscopeWorkloadProviderTest {

	private final SparqloscopeWorkloadProvider provider = new SparqloscopeWorkloadProvider();

	@ParameterizedTest
	@ValueSource(strings = { "bsbm-100", "bsbm-10000" })
	void bundledSetsParseWithRdf4j(String variant) {
		SparqloscopeWorkloadProvider.QuerySet set = SparqloscopeWorkloadProvider.bundled(variant);
		assertEquals(variant, set.title());
		assertTrue(set.queries().size() >= 100, "about 100 queries: " + set.queries().size());
		SPARQLParser parser = new SPARQLParser();
		for (QuerySpec q : set.queries()) {
			parser.parseQuery(q.texts().get(0), null);
			assertTrue(!q.group().isBlank(), q.id());
		}
	}

	@Test
	void bsbm100MatchesTheLockedDataset() {
		assertEquals(DatasetLock.get("bsbm-100").sha256(),
				SparqloscopeWorkloadProvider.bundled("bsbm-100").sha256());
	}

	@Test
	void groupsComeFromTheTemplates() {
		Map<String, String> groups = new TreeMap<>();
		SparqloscopeWorkloadProvider.bundled("bsbm-10000")
				.queries()
				.forEach(q -> groups.put(q.id(), q.group()));
		assertEquals("join", groups.get("join-2-small-large"));
		assertEquals("property-path", groups.get("transitive-path-plus"));
		assertEquals("statistics", groups.get("number-of-triples"));
	}

	@Test
	void onlyWhenSelectedQueriesExistInTheirSets() {
		SparqloscopeWorkloadProvider.ONLY_WHEN_SELECTED.forEach((variant, queries) -> {
			Set<String> ids = new HashSet<>();
			SparqloscopeWorkloadProvider.bundled(variant).queries().forEach(q -> ids.add(q.id()));
			assertTrue(ids.containsAll(queries), variant + ": " + queries);
		});
	}

	@Test
	void generatedDatasetNeedsAPath() {
		IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
				() -> provider.create("sparqloscope:bsbm-10000", "bsbm-10000", options(Map.of())));
		assertTrue(e.getMessage().contains("scripts/bsbm-generate.sh 10000"), e.getMessage());
	}

	@Test
	void refusesDataWithAnotherChecksum(@TempDir Path dir) throws IOException {
		Path data = Files.writeString(dir.resolve("dataset.nt"), "<urn:a> <urn:b> <urn:c> .\n");
		IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
				() -> provider.create("sparqloscope:bsbm-10000", "bsbm-10000",
						options(Map.of("path", data.toString()))));
		assertTrue(e.getMessage().contains("was generated for dataset.nt"), e.getMessage());
	}

	@Test
	void fileVariantReadsASetAndChecksTheData(@TempDir Path dir) throws IOException {
		Path data = Files.writeString(dir.resolve("data.nt"), "<urn:a> <urn:b> <urn:c> .\n");
		String sha = "ff2a5ea9d3e4b2f6a1e7f6c5d2b9a8c7e6f5d4c3b2a1908f7e6d5c4b3a291807";
		Path set = Files.writeString(dir.resolve("set.yaml"), """
				dataset:
				  file: data.nt
				  sha256: %s
				title: tiny
				queries:
				- name: count
				  group: statistics
				  description: All triples
				  query: |-
				    SELECT (COUNT(*) AS ?count) WHERE { ?s ?p ?o }
				""".formatted(sha));
		assertThrows(IllegalArgumentException.class, () -> provider.create("sparqloscope:file", "file",
				options(Map.of("queries", set.toString(), "path", data.toString()))));

		String actual = org.eclipse.rdf4j.benchmarks.core.workload.Checksums.sha256(data);
		Files.writeString(set, Files.readString(set).replace(sha, actual));
		var workload = provider.create("sparqloscope:file", "file",
				options(Map.of("queries", set.toString(), "path", data.toString())));
		assertEquals(1, workload.queries().size());
		assertEquals("statistics", workload.queries().get(0).group());
		assertEquals("All triples", workload.queries().get(0).attributes().get("description"));
	}

	@Test
	void rejectsDuplicateNames() {
		String yaml = """
				dataset: {file: d.nt, sha256: %s}
				title: t
				queries:
				- {name: a, query: "ASK {}"}
				- {name: a, query: "ASK {}"}
				""".formatted("0".repeat(64));
		assertThrows(IllegalArgumentException.class, () -> SparqloscopeWorkloadProvider
				.parse(new ByteArrayInputStream(yaml.getBytes(StandardCharsets.UTF_8)), "test"));
	}

	private static Options options(Map<String, String> values) {
		return new Options("sparqloscope", new TreeMap<>(values));
	}
}
