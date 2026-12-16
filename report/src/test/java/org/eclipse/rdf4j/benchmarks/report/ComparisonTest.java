/*
 * Copyright (c) 2026 Eclipse RDF4J contributors.
 * SPDX-License-Identifier: BSD-3-Clause
 * AI Disclosure: This file was largely generated with Claude Code (Claude Opus 5.5).
 */
package org.eclipse.rdf4j.benchmarks.report;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import org.eclipse.rdf4j.benchmarks.core.result.LoadRecord;
import org.eclipse.rdf4j.benchmarks.core.result.Measurement;
import org.eclipse.rdf4j.benchmarks.core.result.MixRecord;
import org.eclipse.rdf4j.benchmarks.core.result.RunMetadata;
import org.eclipse.rdf4j.benchmarks.core.result.RunReport;
import org.eclipse.rdf4j.benchmarks.core.result.ValidationRecord;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ComparisonTest {

	private static Measurement m(String target, String query, double score, Map<String, String> attributes) {
		return new Measurement("query", target, Map.of(), "bsbm-explore:bsbm-100", "bsbm-100", query, query, "g", 1,
				"avgt", "ms/op", score, 0.5, List.of(score, score), attributes);
	}

	private static RunReport report(double factor) {
		return new RunReport(RunReport.SCHEMA_VERSION, RunMetadata.collect("r", Map.of()),
				List.of(new LoadRecord("memory", Map.of(), "bsbm-explore:bsbm-100", "bsbm-100", "sha256:x", false,
						1000, 12, 3, -1)),
				List.of(new ValidationRecord("lmdb", "bsbm-explore:bsbm-100", "q1",
						ValidationRecord.Status.DIFFERS_UNDER_LIMIT, "ties", "memory", 10, 5)),
				List.of(m("memory", "q1", 10 * factor, Map.of()), m("lmdb", "q1", 20 * factor, Map.of()),
						m("memory", "mix", 360 * factor, Map.of("mixesPerOp", "10"))));
	}

	@Test
	void comparesTargetsWithinOneReport() {
		String md = Comparison.markdown(List.of(new Comparison.NamedReport("run", report(1))), null);
		assertTrue(md.contains("| q1 | 10.00 ± 0.5000 ms/op | 20.00 ± 0.5000 ms/op **2.00×** |"), md);
		assertTrue(md.contains("100,000 QMpH"), md);
		assertTrue(md.contains("DIFFERS_UNDER_LIMIT"), md);
	}

	@Test
	void comparesRunsAgainstABaseline(@TempDir Path dir) throws IOException {
		Path a = dir.resolve("a.json");
		Path b = dir.resolve("b.json");
		report(1).write(a);
		report(0.5).write(b);
		String md = Comparison.markdown(List.of(new Comparison.NamedReport("6.1.0", RunReport.read(a)),
				new Comparison.NamedReport("6.2.0", RunReport.read(b))), "6.1.0 / memory");
		assertTrue(md.contains("| 6.1.0 / memory | 6.1.0 / lmdb | 6.2.0 / memory | 6.2.0 / lmdb |"), md);
		assertTrue(md.contains("5.00 ± 0.5000 ms/op **0.50×**"), md);
	}

	@Test
	void roundTripsJson(@TempDir Path dir) throws IOException {
		Path file = dir.resolve("r.json");
		RunReport original = report(1);
		original.write(file);
		RunReport read = RunReport.read(file);
		assertEquals(original.measurements(), read.measurements());
		assertEquals(original.validations(), read.validations());
	}

	private static MixRecord mixRun(String target, int clients, double qmph, String status) {
		return new MixRecord(target, Map.of(), "bsbm-bi:bsbm-100", "bsbm-100", "bi", "BSBM BI query mix", clients, 5,
				100, 15, 2000, qmph, status, null, null,
				List.of(new MixRecord.OperationStats("q1", "QUERY", 100, 100, 0, 0, 3500, 1.5, 0.5, 1.25, 3.0, 4.0,
						5.0, 50, null)),
				Map.of("sequence", "q1"));
	}

	@Test
	void reportsMixesAndRoundTripsThem(@TempDir Path dir) throws IOException {
		RunReport report = new RunReport(RunReport.SCHEMA_VERSION, RunMetadata.collect("r", Map.of()),
				List.of(new LoadRecord("lmdb", Map.of(), "bsbm-bi:bsbm-100", "bsbm-100", "sha256:x", false, 1000, 12,
						3, 4096, 1, -1)),
				List.of(), List.of(),
				List.of(mixRun("memory", 1, 1000, "OK"), mixRun("lmdb", 1, 1500, "OK"), mixRun("memory", 4, 3000, "OK"),
						mixRun("lmdb", 4, 1500, "MISMATCH")));
		Path file = dir.resolve("mix.json");
		report.write(file);
		RunReport read = RunReport.read(file);
		assertEquals(report.mixRuns(), read.mixRuns());
		assertEquals(report.loads(), read.loads());
		assertTrue(read.hasMixFailures());

		String md = Comparison.markdown(List.of(new Comparison.NamedReport("run", read)), null);
		assertTrue(md.contains("## Mix: bsbm-bi:bsbm-100 — bi"), md);
		assertTrue(md.contains("| lmdb | 1 | 100 | 2.0 | 1,500 | **1.50×** | OK |"), md);
		assertTrue(md.contains("| lmdb | 4 | 100 | 2.0 | 1,500 | **0.50×** | MISMATCH |"), md);
		assertTrue(md.contains("| q1 | 1.50 (3.00) |"), md);
		assertTrue(md.contains("| 1,000 | 12 | 3 | 1 | – | 0.0 MiB |"), md);
	}

	@Test
	void readsReportsWithoutMixRuns(@TempDir Path dir) throws IOException {
		Path file = dir.resolve("old.json");
		java.nio.file.Files.writeString(file, """
				{"schemaVersion": 1, "run": null, "loads": [], "validations": [], "measurements": []}
				""");
		assertEquals(List.of(), RunReport.read(file).mixRuns());
	}
}
