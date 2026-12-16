/*
 * Copyright (c) 2026 Eclipse RDF4J contributors.
 * SPDX-License-Identifier: BSD-3-Clause
 * AI Disclosure: This file was largely generated with Claude Code (Claude Opus 5.5).
 */
package org.eclipse.rdf4j.benchmarks.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import java.io.IOException;
import java.io.StringReader;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.eclipse.rdf4j.benchmarks.core.exec.QueryExecution;
import org.eclipse.rdf4j.benchmarks.core.exec.ResultFingerprint;
import org.eclipse.rdf4j.benchmarks.core.result.ValidationRecord;
import org.eclipse.rdf4j.benchmarks.core.result.ValidationRecord.Status;
import org.eclipse.rdf4j.benchmarks.core.validate.Validator;
import org.eclipse.rdf4j.benchmarks.core.workload.Expectation;
import org.eclipse.rdf4j.benchmarks.core.workload.QuerySpec;
import org.eclipse.rdf4j.repository.Repository;
import org.eclipse.rdf4j.repository.RepositoryConnection;
import org.eclipse.rdf4j.repository.sail.SailRepository;
import org.eclipse.rdf4j.rio.RDFFormat;
import org.eclipse.rdf4j.sail.memory.MemoryStore;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class ValidatorTest {

	private static final String DATA = """
			<urn:a> <urn:p> 1 .
			<urn:b> <urn:p> 2 .
			<urn:c> <urn:p> 3 .
			_:x <urn:q> "x" .
			""";

	private final List<Repository> repositories = new java.util.ArrayList<>();

	@AfterEach
	void shutDown() {
		repositories.forEach(Repository::shutDown);
	}

	private Repository repository(String turtle) throws IOException {
		Repository repo = new SailRepository(new MemoryStore());
		repositories.add(repo);
		try (RepositoryConnection c = repo.getConnection()) {
			c.add(new StringReader(turtle), "urn:base", RDFFormat.TURTLE);
		}
		return repo;
	}

	@Test
	void executionConsumesAllRows() throws IOException {
		Repository repo = repository(DATA);
		int[] values = { 0 };
		try (RepositoryConnection c = repo.getConnection()) {
			long rows = QueryExecution.execute(c, "SELECT ?s ?o WHERE { ?s <urn:p> ?o }", v -> values[0]++);
			assertEquals(3, rows);
			assertEquals(6, values[0]);
			assertEquals(1, QueryExecution.execute(c, "CONSTRUCT WHERE { ?s <urn:q> ?o }", v -> {
			}));
			assertEquals(1, QueryExecution.execute(c, "ASK { ?s ?p ?o }", v -> {
			}));
		}
	}

	@Test
	void fingerprintIgnoresOrderAndBlankNodeLabels() throws IOException {
		Repository repo = repository(DATA);
		Repository other = repository(DATA.replace("_:x", "_:different"));
		try (RepositoryConnection a = repo.getConnection(); RepositoryConnection b = other.getConnection()) {
			ResultFingerprint asc = ResultFingerprint.compute(a, List.of("SELECT * { ?s ?p ?o } ORDER BY ?s"));
			ResultFingerprint desc = ResultFingerprint.compute(b, List.of("SELECT * { ?s ?p ?o } ORDER BY DESC(?s)"));
			assertEquals(asc.unorderedHash(), desc.unorderedHash());
			assertNotEquals(asc.orderedHash(), desc.orderedHash());
			ResultFingerprint count = ResultFingerprint.compute(a,
					List.of("SELECT (COUNT(*) AS ?count) { ?s <urn:p> ?o }"));
			assertEquals(3L, count.countValue());
		}
	}

	@Test
	void reportsExpectationFailuresMismatchesAndLimitTies() throws IOException {
		Repository reference = repository(DATA);
		// same values, swapped between b and c: same row counts, different rows
		Repository broken = repository(DATA.replace("<urn:b> <urn:p> 2 .", "<urn:b> <urn:p> X .")
				.replace("<urn:c> <urn:p> 3 .", "<urn:c> <urn:p> 2 .")
				.replace("<urn:b> <urn:p> X .", "<urn:b> <urn:p> 3 ."));
		List<QuerySpec> queries = List.of(
				QuerySpec.of("count", "count", "g", "SELECT (COUNT(*) AS ?count) { ?s <urn:p> ?o }",
						new Expectation(1L, 3L)),
				QuerySpec.of("wrong-expectation", "w", "g", "SELECT ?s { ?s <urn:p> 1 }", Expectation.rows(2)),
				QuerySpec.of("values", "v", "g", "SELECT ?s ?o { ?s <urn:p> ?o }", Expectation.NONE),
				QuerySpec.of("limited", "l", "g", "SELECT ?s { ?s <urn:p> ?o } ORDER BY ?o LIMIT 1 OFFSET 1",
						Expectation.NONE),
				QuerySpec.of("broken", "b", "g", "SELECT * { ?s ?p }", Expectation.NONE));
		Map<String, Map<String, Validator.Outcome>> outcomes = new LinkedHashMap<>();
		outcomes.put("reference", Validator.run(reference, queries));
		outcomes.put("other", Validator.run(broken, queries));
		List<ValidationRecord> records = Validator.check("w", queries, outcomes);

		Map<String, Status> other = new LinkedHashMap<>();
		records.stream().filter(r -> r.target().equals("other")).forEach(r -> other.put(r.query(), r.status()));
		assertEquals(Status.OK, other.get("count"));
		assertEquals(Status.EXPECTATION_FAILED, other.get("wrong-expectation"));
		assertEquals(Status.MISMATCH, other.get("values"));
		assertEquals(Status.ERROR, other.get("broken"));
		// the second row by ?o is <urn:b> on the reference and <urn:c> on the other store
		assertEquals(Status.DIFFERS_UNDER_LIMIT, other.get("limited"));
	}
}
