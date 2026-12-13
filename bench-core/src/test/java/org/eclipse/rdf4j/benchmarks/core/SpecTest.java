/*
 * Copyright (c) 2026 Eclipse RDF4J contributors.
 * SPDX-License-Identifier: BSD-3-Clause
 * AI Disclosure: This file was largely generated with Claude Code (Claude Opus 5.5).
 */
package org.eclipse.rdf4j.benchmarks.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Map;

import org.eclipse.rdf4j.benchmarks.core.spec.Options;
import org.eclipse.rdf4j.benchmarks.core.spec.Spec;
import org.junit.jupiter.api.Test;

class SpecTest {

	@Test
	void parsesNameVariantAndOptions() {
		Spec spec = Spec.parse("bsbm-explore:bsbm-100?mixes=3&instances=20");
		assertEquals("bsbm-explore", spec.name());
		assertEquals("bsbm-100", spec.variant());
		assertEquals(Map.of("instances", "20", "mixes", "3"), spec.options());
		assertEquals("bsbm-explore:bsbm-100?instances=20&mixes=3", spec.canonical());
	}

	@Test
	void keepsCommasInOptionValues() {
		Spec spec = Spec.parse("native?tripleIndexes=spoc,posc");
		assertNull(spec.variant());
		assertEquals("spoc,posc", spec.options().get("tripleIndexes"));
		assertEquals("native?tripleIndexes=spoc,posc", spec.canonical());
	}

	@Test
	void canonicalFormRoundTrips() {
		Spec spec = Spec.parse("bsbm-explore:file?path=/data/my%20dataset.nt");
		assertEquals("/data/my dataset.nt", spec.options().get("path"));
		assertEquals(spec, Spec.parse(spec.canonical()));
	}

	@Test
	void optionsRejectUnknownKeys() {
		Options options = new Options("test", Map.of("known", "1", "typo", "2"));
		assertEquals(1, options.integer("known", 0));
		IllegalArgumentException e = assertThrows(IllegalArgumentException.class, options::rejectUnknown);
		assertEquals("test: unknown option(s) [typo]; supported: [known]", e.getMessage());
	}
}
