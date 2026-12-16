/*
 * Copyright (c) 2026 Eclipse RDF4J contributors.
 * SPDX-License-Identifier: BSD-3-Clause
 * AI Disclosure: This file was largely generated with Claude Code (Claude Opus 5.5).
 */
package org.eclipse.rdf4j.benchmarks.workload.bsbm;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.eclipse.rdf4j.benchmarks.core.workload.GeneratedDataset;
import org.eclipse.rdf4j.model.IRI;
import org.eclipse.rdf4j.model.Value;
import org.eclipse.rdf4j.model.util.Values;
import org.eclipse.rdf4j.model.vocabulary.RDF;
import org.eclipse.rdf4j.model.vocabulary.RDFS;
import org.eclipse.rdf4j.query.parser.sparql.SPARQLParser;
import org.eclipse.rdf4j.rio.RDFHandler;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BsbmQueryGeneratorTest {

	private static final String V = BsbmDataIndex.VOCABULARY;
	private static final String I = BsbmDataIndex.INSTANCES;
	private static final String COUNTRIES = "http://downlode.org/rdf/iso-3166/countries#";

	/** Two leaf types under a root; ten products with features, plus offers and reviews. */
	static final GeneratedDataset TINY_BSBM = new GeneratedDataset("tiny-bsbm", "tiny-bsbm/v1", h -> {
		h.startRDF();
		add(h, iri(I + "ProductType1"), RDF.TYPE, iri(V + "ProductType"));
		for (int t = 2; t <= 3; t++) {
			add(h, iri(I + "ProductType" + t), RDF.TYPE, iri(V + "ProductType"));
			add(h, iri(I + "ProductType" + t), RDFS.SUBCLASSOF, iri(I + "ProductType1"));
		}
		for (int p = 1; p <= 10; p++) {
			IRI product = iri(I + "dataFromProducer1/Product" + p);
			add(h, product, RDF.TYPE, iri(V + "Product"));
			add(h, product, RDF.TYPE, iri(I + "ProductType" + (2 + p % 2)));
			add(h, product, RDF.TYPE, iri(I + "ProductType1"));
			add(h, product, RDFS.LABEL, Values.literal("word" + p + " common"));
			for (int f = 0; f < 4; f++) {
				add(h, product, iri(V + "productFeature"), iri(I + "ProductFeature" + (p + f)));
			}
			add(h, iri(I + "dataFromVendor1/Offer" + p), RDF.TYPE, iri(V + "Offer"));
			// older BSBM data types reviews as bsbm:Review, the bsbmtools 0.2 generator as rev:Review
			add(h, iri(I + "dataFromRatingSite1/Review" + p), RDF.TYPE,
					iri(p % 2 == 0 ? V + "Review" : BsbmDataIndex.REV + "Review"));
			add(h, iri(I + "dataFromRatingSite1/Reviewer" + p), iri(V + "country"),
					iri(COUNTRIES + (p <= 7 ? "US" : "DE")));
		}
		add(h, iri(I + "dataFromProducer1/Producer1"), RDF.TYPE, iri(V + "Producer"));
		add(h, iri(I + "dataFromProducer1/Producer1"), iri(V + "country"), iri(COUNTRIES + "GB"));
		h.endRDF();
	});

	private static IRI iri(String s) {
		return Values.iri(s);
	}

	private static void add(RDFHandler h, IRI s, IRI p, Value o) {
		h.handleStatement(Values.getValueFactory().createStatement(s, p, o));
	}

	static BsbmTemplate template(int q) {
		return BsbmTemplate.load("explore", q);
	}

	@Test
	void indexFindsLeafTypesAndPools() {
		BsbmDataIndex index = BsbmDataIndex.build(TINY_BSBM);
		assertEquals(List.of(iri(I + "ProductType2"), iri(I + "ProductType3")), index.leafTypes);
		assertEquals(10, index.products.size());
		assertEquals(10, index.offers.size());
		assertEquals(10, index.reviews.size());
		assertTrue(index.words.contains("common"));
		assertEquals(List.of(List.of(iri(I + "ProductType1")), List.of(iri(I + "ProductType2"), iri(I + "ProductType3"))),
				index.typesByLevel);
		assertEquals(List.of(iri(I + "dataFromProducer1/Producer1")), index.producers);
		assertEquals(List.of(iri(COUNTRIES + "DE"), iri(COUNTRIES + "GB"), iri(COUNTRIES + "US")), index.countries);
	}

	@Test
	void instantiatesEveryTemplateIntoValidSparql() throws IOException {
		BsbmDataIndex index = BsbmDataIndex.build(TINY_BSBM);
		BsbmQueryGenerator generator = new BsbmQueryGenerator(index, 808080L);
		for (int q = 1; q <= BsbmWorkloadProviders.Explore.QUERY_COUNT; q++) {
			String query = generator.instantiate(template(q));
			assertFalse(query.matches("(?s).*%[A-Za-z0-9]+%.*"), "unreplaced placeholder in Q" + q);
			new SPARQLParser().parseQuery(query, null);
		}
	}

	@Test
	void drawsDistinctFeaturesOfTheChosenType() throws IOException {
		BsbmDataIndex index = BsbmDataIndex.build(TINY_BSBM);
		BsbmQueryGenerator generator = new BsbmQueryGenerator(index, 1L);
		Pattern type = Pattern.compile("rdf:type <([^>]+)>");
		Pattern feature = Pattern.compile("productFeature <([^>]+)>");
		for (int i = 0; i < 50; i++) {
			String query = generator.instantiate(template(4));
			Matcher t = type.matcher(query);
			assertTrue(t.find());
			IRI chosenType = iri(t.group(1));
			Set<String> features = new HashSet<>();
			Matcher f = feature.matcher(query);
			while (f.find()) {
				features.add(f.group(1));
			}
			// Q4 uses feature 1 twice (once per UNION branch), features 2 and 3 once
			assertEquals(3, features.size(), query);
			for (String fe : features) {
				assertTrue(index.featuresByLeafType.get(chosenType).contains(iri(fe)));
			}
		}
	}

	@Test
	void isDeterministicPerSeed() throws IOException {
		BsbmDataIndex index = BsbmDataIndex.build(TINY_BSBM);
		BsbmTemplate t = template(1);
		assertEquals(new BsbmQueryGenerator(index, 5).instantiate(t), new BsbmQueryGenerator(index, 5).instantiate(t));
		BsbmQueryGenerator g = new BsbmQueryGenerator(index, 5);
		Set<String> distinct = new HashSet<>();
		for (int i = 0; i < 20; i++) {
			distinct.add(g.instantiate(t));
		}
		assertTrue(distinct.size() > 1);
		assertNotEquals(new BsbmQueryGenerator(index, 5).instantiate(template(10)),
				new BsbmQueryGenerator(index, 6).instantiate(template(10)));
	}

	@Test
	void usesTheFixedCurrentDate() throws IOException {
		BsbmDataIndex index = BsbmDataIndex.build(TINY_BSBM);
		String q7 = new BsbmQueryGenerator(index, 1).instantiate(template(7));
		assertTrue(q7.contains("FILTER (?date > \"2008-06-20T00:00:00\"^^<http://www.w3.org/2001/XMLSchema#dateTime> )"));
	}

	@Test
	void rejectsNonBsbmData() {
		GeneratedDataset empty = new GeneratedDataset("empty", "empty", h -> {
			h.startRDF();
			h.endRDF();
		});
		assertThrows(IllegalArgumentException.class, () -> BsbmDataIndex.build(empty));
	}

	@Test
	void instantiatesEveryBiTemplateIntoValidSparql() {
		BsbmDataIndex index = BsbmDataIndex.build(TINY_BSBM);
		BsbmQueryGenerator generator = new BsbmQueryGenerator(index, 808080L);
		for (int q = 1; q <= BsbmWorkloadProviders.Bi.QUERY_COUNT; q++) {
			for (int i = 0; i < 20; i++) {
				String query = generator.instantiate(BsbmTemplate.load("bi", q));
				assertFalse(query.matches("(?s).*%[A-Za-z0-9_]+%.*"), "unreplaced placeholder in BI Q" + q);
				new SPARQLParser().parseQuery(query, null);
			}
		}
	}

	@Test
	void drawsConsecutiveMonthsAndTypesOfTheRequestedLevels() {
		BsbmDataIndex index = BsbmDataIndex.build(TINY_BSBM);
		BsbmQueryGenerator generator = new BsbmQueryGenerator(index, 3L);
		Pattern dates = Pattern.compile("\"(\\d{4}-\\d{2}-\\d{2})\"\\^\\^");
		Set<String> types = new HashSet<>();
		for (int i = 0; i < 50; i++) {
			String q3 = generator.instantiate(BsbmTemplate.load("bi", 3));
			Matcher m = dates.matcher(q3);
			Set<java.time.LocalDate> found = new java.util.TreeSet<>();
			while (m.find()) {
				found.add(java.time.LocalDate.parse(m.group(1)));
			}
			List<java.time.LocalDate> months = List.copyOf(found);
			assertEquals(3, months.size(), q3);
			assertEquals(months.get(0).plusDays(28), months.get(1));
			assertEquals(months.get(0).plusDays(56), months.get(2));
			assertFalse(months.get(0).isBefore(BsbmQueryGenerator.PUBLISH_DATE_MIN));
			assertFalse(months.get(0).isAfter(BsbmQueryGenerator.PUBLISH_DATE_MIN.plusDays(309)));

			// BI Q4 uses ProductTypeRangeURI_1_0_lvleq: levels 1 to the deepest, so never the root
			Matcher t = Pattern.compile("<(" + Pattern.quote(I) + "ProductType\\d+)>")
					.matcher(generator.instantiate(BsbmTemplate.load("bi", 4)));
			assertTrue(t.find());
			types.add(t.group(1));
		}
		assertEquals(Set.of(I + "ProductType2", I + "ProductType3"), types);
	}

	@Test
	void readsUpdateTransactionsInOrder(@TempDir Path dir) throws IOException {
		Path updates = dir.resolve("dataset_update.nt");
		Files.writeString(updates, """
				<urn:a> <urn:p> "1" .
				#__SEP__
				<urn:b> <urn:p> "2" .
				<urn:b> <urn:q> "3" .
				#__SEP__
				""");
		assertEquals(2, BsbmUpdateStream.countTransactions(updates));
		BsbmDataIndex index = BsbmDataIndex.build(TINY_BSBM);
		try (BsbmUpdateStream stream = new BsbmUpdateStream(updates)) {
			BsbmQueryGenerator generator = new BsbmQueryGenerator(index, 1L, stream);
			BsbmTemplate insert = BsbmTemplate.load("update", 1);
			assertTrue(insert.isUpdate());
			String first = generator.instantiate(insert);
			new SPARQLParser().parseUpdate(first, null);
			assertTrue(first.contains("<urn:a>") && !first.contains("<urn:b>"), first);
			assertTrue(generator.instantiate(insert).contains("<urn:b> <urn:q> \"3\""));
			assertThrows(IllegalStateException.class, () -> generator.instantiate(insert));
			String delete = generator.instantiate(BsbmTemplate.load("update", 2));
			new SPARQLParser().parseUpdate(delete, null);
			assertTrue(delete.contains("/Offer"), delete);
		}
	}
}
