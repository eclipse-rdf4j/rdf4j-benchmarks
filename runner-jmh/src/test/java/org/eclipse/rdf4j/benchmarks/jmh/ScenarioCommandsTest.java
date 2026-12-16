/*
 * Copyright (c) 2026 Eclipse RDF4J contributors.
 * SPDX-License-Identifier: BSD-3-Clause
 * AI Disclosure: This file was largely generated with Claude Code (Claude Opus 5.5).
 */
package org.eclipse.rdf4j.benchmarks.jmh;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;

import org.eclipse.rdf4j.benchmarks.core.result.MixRecord;
import org.eclipse.rdf4j.benchmarks.core.workload.MixSpec;
import org.junit.jupiter.api.Test;

class ScenarioCommandsTest {

	private static MixSpec mix(boolean modifies) {
		return new MixSpec("m", "m", 1, modifies, 0, Map.of(), () -> List::of);
	}

	private static MixRecord run(String target, int clients, long rows, String state) {
		return new MixRecord(target, Map.of(), "w", "d", "m", "m", clients, 0, 10, 1, 100, 360_000, "OK", null, state,
				List.of(new MixRecord.OperationStats("q1", "QUERY", 10, 10, 0, 0, rows, 1, 1, 1, 1, 1, 1, 100, null)),
				Map.of());
	}

	@Test
	void flagsDifferentRowTotalsAgainstTheReferenceWithTheSameClientCount() {
		List<MixRecord> checked = ScenarioCommands.crossCheck(List.of(run("memory", 1, 50, null),
				run("memory", 4, 50, null), run("lmdb", 1, 50, null), run("lmdb", 4, 49, null)), mix(false), "memory");
		assertEquals(List.of("OK", "OK", "OK", "MISMATCH"), checked.stream().map(MixRecord::status).toList());
		assertTrue(checked.get(3).detail().contains("q1 returned 49 rows in total, memory 50"));
	}

	@Test
	void comparesStoreContentAfterUpdatesButRowsOnlyForOneClient() {
		List<MixRecord> checked = ScenarioCommands.crossCheck(List.of(run("memory", 1, 50, "s1"),
				run("memory", 4, 50, "s1"), run("native", 1, 50, "s2"), run("native", 4, 47, "s1")), mix(true),
				"memory");
		assertEquals(List.of("OK", "OK", "MISMATCH", "OK"), checked.stream().map(MixRecord::status).toList());
		assertTrue(checked.get(2).detail().startsWith("store content after the run differs from memory"));
	}
}
