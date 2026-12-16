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
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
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

class BsbmQueryGeneratorTest {

	private static final String V = BsbmDataIndex.VOCABULARY;
	private static final String I = BsbmDataIndex.INSTANCES;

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
		}
		h.endRDF();
	});

	private static IRI iri(String s) {
		return Values.iri(s);
	}

	private static void add(RDFHandler h, IRI s, IRI p, Value o) {
		h.handleStatement(Values.getValueFactory().createStatement(s, p, o));
	}

	static String template(int q) throws IOException {
		try (InputStream in = BsbmExploreWorkloadProvider.class.getResourceAsStream("explore/query" + q + ".txt")) {
			return new String(in.readAllBytes(), StandardCharsets.UTF_8);
		}
	}

	@Test
	void indexFindsLeafTypesAndPools() {
		BsbmDataIndex index = BsbmDataIndex.build(TINY_BSBM);
		assertEquals(List.of(iri(I + "ProductType2"), iri(I + "ProductType3")), index.leafTypes);
		assertEquals(10, index.products.size());
		assertEquals(10, index.offers.size());
		assertEquals(10, index.reviews.size());
		assertTrue(index.words.contains("common"));
	}

	@Test
	void instantiatesEveryTemplateIntoValidSparql() throws IOException {
		BsbmDataIndex index = BsbmDataIndex.build(TINY_BSBM);
		BsbmQueryGenerator generator = new BsbmQueryGenerator(index, 808080L);
		for (int q = 1; q <= BsbmExploreWorkloadProvider.QUERY_COUNT; q++) {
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
		String t = template(1);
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
}
