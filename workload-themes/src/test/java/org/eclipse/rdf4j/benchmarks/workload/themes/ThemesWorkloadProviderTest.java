/*
 * Copyright (c) 2026 Eclipse RDF4J contributors.
 * SPDX-License-Identifier: BSD-3-Clause
 * AI Disclosure: This file was largely generated with Claude Code (Claude Opus 5.5).
 */
package org.eclipse.rdf4j.benchmarks.workload.themes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.eclipse.rdf4j.benchmarks.core.workload.QuerySpec;
import org.eclipse.rdf4j.benchmarks.core.workload.Workload;
import org.eclipse.rdf4j.benchmarks.core.workload.Workloads;
import org.junit.jupiter.api.Test;

class ThemesWorkloadProviderTest {

	@Test
	void defaultVariantIsLibraryOnTheUnionOfAllThemes() {
		assertEquals("themes:library", Workloads.canonical("themes"));
		Workload w = Workloads.create("themes");
		assertEquals("themes-all", w.dataset().id());
		assertEquals(13, w.queries().size());
		QuerySpec q0 = w.query("q0");
		assertEquals(ThemeQueryCatalog.expectedCountFor(ThemeDataSetGenerator.Theme.LIBRARY, 0),
				q0.expectation().rows());
		assertEquals(128853L, q0.expectation().countValue());
	}

	@Test
	void allThemesShareTheUnionDataset() {
		assertEquals(Workloads.create("themes:pharma").dataset().fingerprint(),
				Workloads.create("themes:train").dataset().fingerprint());
		assertSame(Workloads.create("themes:pharma"), Workloads.create("themes:pharma"));
	}

	@Test
	void singleThemeDataOption() {
		Workload w = Workloads.create("themes:pharma?data=theme");
		assertEquals("theme-pharma", w.dataset().id());
		IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
				() -> Workloads.create("themes:analytics?data=theme"));
		assertTrue(e.getMessage().contains("data=all"));
		assertThrows(IllegalArgumentException.class, () -> Workloads.create("themes:pharma?data=some"));
		assertThrows(IllegalArgumentException.class, () -> Workloads.create("themes:pharma?typo=1"));
	}

	@Test
	void everyThemeIsAVariant() {
		for (ThemeDataSetGenerator.Theme theme : ThemeDataSetGenerator.Theme.values()) {
			assertEquals(13, Workloads.create("themes:" + ThemesWorkloadProvider.variant(theme)).queries().size());
		}
	}
}
