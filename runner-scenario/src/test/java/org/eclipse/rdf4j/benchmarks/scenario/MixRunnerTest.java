/*
 * Copyright (c) 2026 Eclipse RDF4J contributors.
 * SPDX-License-Identifier: BSD-3-Clause
 * AI Disclosure: This file was largely generated with Claude Code (Claude Opus 5.5).
 */
package org.eclipse.rdf4j.benchmarks.scenario;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import org.eclipse.rdf4j.benchmarks.core.result.LoadRecord;
import org.eclipse.rdf4j.benchmarks.core.result.MixRecord.OperationStats;
import org.eclipse.rdf4j.benchmarks.core.target.LoadedTarget;
import org.eclipse.rdf4j.benchmarks.core.workload.GeneratedDataset;
import org.eclipse.rdf4j.benchmarks.core.workload.MixSpec;
import org.eclipse.rdf4j.benchmarks.core.workload.Operation;
import org.eclipse.rdf4j.model.util.Values;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class MixRunnerTest {

	private static final String EX = "http://example.org/";

	private static final GeneratedDataset DATA = new GeneratedDataset("tiny", "tiny/v1", handler -> {
		handler.startRDF();
		for (int i = 0; i < 100; i++) {
			handler.handleStatement(Values.getValueFactory()
					.createStatement(Values.iri(EX + "s" + i), Values.iri(EX + "p"), Values.literal(i)));
		}
		handler.endRDF();
	});

	/** Mix: two queries, and an insert of a new statement numbered by the mix. */
	private static MixSpec mix(boolean withUpdate) {
		return new MixSpec("test", "test mix", withUpdate ? 3 : 2, withUpdate, 0, Map.of(), () -> {
			AtomicInteger n = new AtomicInteger();
			return () -> {
				int i = n.getAndIncrement();
				Operation count = Operation.query("count", "SELECT (COUNT(*) AS ?c) WHERE { ?s ?p ?o }");
				Operation ten = Operation.query("ten", "SELECT ?s WHERE { ?s ?p ?o } LIMIT 10");
				if (!withUpdate) {
					return List.of(count, ten);
				}
				return List.of(count, ten,
						Operation.update("insert", "INSERT DATA { <" + EX + "new" + i + "> <" + EX + "p> " + i + " }"));
			};
		});
	}

	@ParameterizedTest
	@ValueSource(ints = { 1, 3 })
	void runsTheMeasuredMixesWithEveryClient(int clients) {
		try (LoadedTarget loaded = LoadedTarget.open("memory", DATA, null)) {
			MixRunner.Result r = MixRunner.run(loaded.target().repository(), mix(false),
					new MixRunner.Settings(clients, 5, 20, 0), line -> {
					});
			assertEquals("OK", r.status());
			assertTrue(r.qmph() > 0);
			assertEquals(List.of("count", "ten"), r.operations().stream().map(OperationStats::query).toList());
			OperationStats ten = r.operations().get(1);
			assertEquals(20, ten.count());
			assertEquals(20, ten.ok());
			assertEquals(200, ten.rows(), "rows of the measured mixes only");
			assertTrue(ten.p50Millis() <= ten.p95Millis() && ten.p95Millis() <= ten.maxMillis());
		}
	}

	@ParameterizedTest
	@ValueSource(ints = { 1, 4 })
	void updatesLeaveTheSameStateForAnyClientCount(int clients) {
		String expected;
		try (LoadedTarget reference = LoadedTarget.open("memory", DATA, null)) {
			MixRunner.run(reference.target().repository(), mix(true), new MixRunner.Settings(1, 3, 10, 0), l -> {
			});
			expected = MixRunner.stateFingerprint(reference.target().repository());
		}
		try (LoadedTarget loaded = LoadedTarget.open("native", DATA, null)) {
			String before = MixRunner.stateFingerprint(loaded.target().repository());
			MixRunner.Result r = MixRunner.run(loaded.target().repository(), mix(true),
					new MixRunner.Settings(clients, 3, 10, 0), l -> {
					});
			assertEquals("OK", r.status());
			assertEquals("UPDATE", r.operations().get(2).kind());
			String after = MixRunner.stateFingerprint(loaded.target().repository());
			assertNotEquals(before, after);
			assertTrue(after.startsWith("113 statements"), after);
			assertEquals(expected, after);
		}
	}

	@Test
	void countsFailuresAndContinues() {
		MixSpec broken = new MixSpec("broken", "broken", 2, false, 0, Map.of(), () -> () -> List.of(
				Operation.query("bad", "SELECT * WHERE { this is not sparql }"),
				Operation.query("good", "ASK { ?s ?p ?o }")));
		try (LoadedTarget loaded = LoadedTarget.open("memory", DATA, null)) {
			MixRunner.Result r = MixRunner.run(loaded.target().repository(), broken,
					new MixRunner.Settings(2, 0, 6, 0), l -> {
					});
			assertEquals("FAILED", r.status());
			assertTrue(r.detail().startsWith("6 operation(s) failed"), r.detail());
			assertEquals(6, r.operations().get(0).errors());
			assertTrue(r.operations().get(0).firstError().contains("bad failed"));
			assertEquals(6, r.operations().get(1).ok());
		}
	}

	@Test
	void rejectsMoreMixesThanTheGeneratorCanProduce() {
		MixSpec limited = new MixSpec("limited", "limited", 2, false, 10, Map.of(), mix(false)::newGenerator);
		try (LoadedTarget loaded = LoadedTarget.open("memory", DATA, null)) {
			assertThrows(IllegalArgumentException.class, () -> MixRunner.run(loaded.target().repository(), limited,
					new MixRunner.Settings(1, 5, 6, 0), l -> {
					}));
		}
	}

	@ParameterizedTest
	@ValueSource(strings = { "native", "lmdb" })
	void copiesOfACachedStoreAreIndependent(String spec, @TempDir Path cache) {
		String previous = System.setProperty(LoadedTarget.STORE_CACHE_PROPERTY, cache.toString());
		try {
			Path copyDir;
			try (LoadedTarget copy = LoadedTarget.openCopy(spec, DATA)) {
				copyDir = copy.workDir();
				MixRunner.run(copy.target().repository(), mix(true), new MixRunner.Settings(1, 0, 5, 0), l -> {
				});
				assertTrue(MixRunner.stateFingerprint(copy.target().repository()).startsWith("105 statements"));
			}
			assertTrue(Files.notExists(copyDir), "the copy is deleted on close");
			try (LoadedTarget cached = LoadedTarget.open(spec, DATA, cache)) {
				assertTrue(MixRunner.stateFingerprint(cached.target().repository()).startsWith("100 statements"));
			}
		} finally {
			if (previous == null) {
				System.clearProperty(LoadedTarget.STORE_CACHE_PROPERTY);
			} else {
				System.setProperty(LoadedTarget.STORE_CACHE_PROPERTY, previous);
			}
		}
	}

	@Test
	void measuresLoadReadinessAndReopen() {
		LoadRecord nativeStore = LoadScenario.run("native", "tiny", DATA);
		assertEquals(100, nativeStore.statements());
		assertTrue(nativeStore.readyMillis() >= 0 && nativeStore.reopenMillis() >= 0
				&& nativeStore.sizeOnDiskBytes() > 0);
		// LmdbStore 6.1.0 cannot reopen its own store (store.properties lacks triple-term-indexes): reopen is -1
		LoadRecord lmdb = LoadScenario.run("lmdb", "tiny", DATA);
		assertEquals(100, lmdb.statements());
		assertTrue(lmdb.readyMillis() >= 0 && lmdb.sizeOnDiskBytes() > 0);
		LoadRecord memory = LoadScenario.run("memory", "tiny", DATA);
		assertEquals(-1, memory.reopenMillis());
		assertEquals(-1, memory.sizeOnDiskBytes());
	}
}
