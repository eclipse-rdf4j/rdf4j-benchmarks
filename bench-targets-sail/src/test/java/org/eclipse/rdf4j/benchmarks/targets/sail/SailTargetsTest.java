/*
 * Copyright (c) 2026 Eclipse RDF4J contributors.
 * SPDX-License-Identifier: BSD-3-Clause
 * AI Disclosure: This file was largely generated with Claude Code (Claude Opus 5.5).
 */
package org.eclipse.rdf4j.benchmarks.targets.sail;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;

import org.eclipse.rdf4j.benchmarks.core.exec.QueryExecution;
import org.eclipse.rdf4j.benchmarks.core.target.BenchmarkTarget;
import org.eclipse.rdf4j.benchmarks.core.target.LoadedTarget;
import org.eclipse.rdf4j.benchmarks.core.target.Targets;
import org.eclipse.rdf4j.benchmarks.core.workload.GeneratedDataset;
import org.eclipse.rdf4j.model.util.Values;
import org.eclipse.rdf4j.repository.RepositoryConnection;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class SailTargetsTest {

	private static final GeneratedDataset DATA = new GeneratedDataset("tiny", "tiny/v1", handler -> {
		handler.startRDF();
		for (int i = 0; i < 1000; i++) {
			handler.handleStatement(Values.getValueFactory().createStatement(Values.iri("urn:s" + i),
					Values.iri("urn:p"), Values.literal(i)));
		}
		handler.endRDF();
	});

	@ParameterizedTest
	@ValueSource(strings = { "memory", "native", "lmdb", "native?tripleIndexes=spoc,posc,opsc&forceSync=true",
			"lmdb?tripleIndexes=spoc,ospc" })
	void loadsAndQueries(String spec) {
		try (LoadedTarget loaded = LoadedTarget.open(spec, DATA, null)) {
			assertEquals(1000, loaded.loadStats().statements());
			try (RepositoryConnection c = loaded.target().repository().getConnection()) {
				assertEquals(1000, QueryExecution.execute(c, "SELECT * { ?s ?p ?o }", v -> {
				}));
			}
			assertTrue(loaded.target().config().containsKey("sail"));
		}
	}

	@Test
	void recordsEffectiveConfiguration() {
		try (LoadedTarget loaded = LoadedTarget.open("native?tripleIndexes=spoc,opsc", DATA, null)) {
			assertEquals("spoc,opsc", loaded.target().config().get("tripleIndexes"));
		}
	}

	@Test
	void rejectsUnknownOptions() {
		IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
				() -> Targets.create("lmdb?noSuchSetting=1"));
		assertTrue(e.getMessage().contains("unknown option 'noSuchSetting'"), e.getMessage());
		assertTrue(e.getMessage().contains("tripleIndexes"), e.getMessage());
	}

	@Test
	void reusesCachedPersistentStore(@TempDir Path cache) {
		try (LoadedTarget first = LoadedTarget.open("native", DATA, cache)) {
			assertEquals(1000, first.loadStats().statements());
			assertTrue(first.loadStats().sizeOnDiskBytes() > 0);
		}
		try (LoadedTarget second = LoadedTarget.open("native", DATA, cache)) {
			assertNull(second.loadStats());
			try (RepositoryConnection c = second.target().repository().getConnection()) {
				assertEquals(1000, c.size());
			}
		}
		// MemoryStore is never cached
		try (LoadedTarget memory = LoadedTarget.open("memory", DATA, cache)) {
			assertEquals(1000, memory.loadStats().statements());
		}
	}

	/**
	 * LmdbStore 6.1.0 cannot reopen a store with default settings ("triple-indexes missing in store.properties");
	 * the cache then loads the store again. Either way the data must be there.
	 */
	@Test
	void cachedStoreThatCannotBeReopenedIsReloaded(@TempDir Path cache) {
		try (LoadedTarget first = LoadedTarget.open("lmdb", DATA, cache)) {
			assertEquals(1000, first.loadStats().statements());
		}
		for (int i = 0; i < 2; i++) {
			try (LoadedTarget again = LoadedTarget.open("lmdb", DATA, cache);
					RepositoryConnection c = again.target().repository().getConnection()) {
				assertEquals(1000, c.size());
			}
		}
	}

	@Test
	void providersAreRegistered() {
		assertEquals(List.of("lmdb", "memory", "native"), List.copyOf(Targets.providers().keySet()));
		BenchmarkTarget target = Targets.create("memory");
		assertEquals("memory", target.id());
		target.close();
	}
}
