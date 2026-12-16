/*
 * Copyright (c) 2026 Eclipse RDF4J contributors.
 * SPDX-License-Identifier: BSD-3-Clause
 * AI Disclosure: This file was largely generated with Claude Code (Claude Opus 5.5).
 */
package org.eclipse.rdf4j.benchmarks.jmh;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

class ArgsTest {

	@Test
	void splitsSpecsOnCommasOutsideOptions() {
		assertEquals(List.of("memory", "native?tripleIndexes=spoc,posc"),
				Args.splitSpecs("memory,native?tripleIndexes=spoc,posc"));
		assertEquals(List.of("native?tripleIndexes=spoc,posc", "lmdb", "memory"),
				Args.splitSpecs("native?tripleIndexes=spoc,posc;lmdb,memory"));
	}

	@Test
	void parsesOptionsAndFlags() {
		Args args = new Args(new String[] { "--targets", "memory", "--load", "--forks=2", "a.json" }, Set.of("load"));
		assertEquals(List.of("memory"), args.list("targets"));
		assertEquals(2, args.integer("forks", 1));
		assertEquals(true, args.flag("load"));
		assertEquals(List.of("a.json"), args.positional());
		args.rejectUnknown();
		Args unknown = new Args(new String[] { "--typo", "x" }, Set.of());
		assertThrows(IllegalArgumentException.class, unknown::rejectUnknown);
	}
}
