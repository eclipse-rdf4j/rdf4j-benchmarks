/*
 * Copyright (c) 2026 Eclipse RDF4J contributors.
 * SPDX-License-Identifier: BSD-3-Clause
 * AI Disclosure: This file was largely generated with Claude Code (Claude Opus 5.5).
 */
package org.eclipse.rdf4j.benchmarks.report;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import org.eclipse.rdf4j.benchmarks.core.result.LoadRecord;
import org.eclipse.rdf4j.benchmarks.core.result.Measurement;
import org.eclipse.rdf4j.benchmarks.core.result.RunMetadata;
import org.eclipse.rdf4j.benchmarks.core.result.RunReport;
import org.eclipse.rdf4j.benchmarks.core.result.ValidationRecord;

/**
 * Builds Markdown comparison tables from one or more run reports. Columns are targets (prefixed with the run name
 * when several reports are compared, which gives version-to-version comparisons); each cell shows the score and, for
 * all but the baseline column, the ratio to the baseline (below 1 is faster for time-per-operation modes).
 */
public final class Comparison {

	/** A report with the name used to label its columns. */
	public record NamedReport(String name, RunReport report) {
	}

	private record Column(String run, String target) {
		String label(boolean multipleRuns) {
			return multipleRuns ? run + " / " + target : target;
		}
	}

	private record Row(String phase, String workload, String query) {
	}

	private Comparison() {
	}

	/**
	 * @param baseline column to compare against: a target id, or {@code run/target} when several reports are given;
	 *                 {@code null} for the first column
	 */
	public static String markdown(List<NamedReport> reports, String baseline) {
		boolean multipleRuns = reports.size() > 1;
		Map<Column, Map<Row, Measurement>> cells = new LinkedHashMap<>();
		Set<Row> rows = new LinkedHashSet<>();
		for (NamedReport nr : reports) {
			for (Measurement m : nr.report().measurements()) {
				Column column = new Column(nr.name(), m.target());
				Row row = new Row(m.phase(), m.workload(), m.query());
				cells.computeIfAbsent(column, k -> new LinkedHashMap<>()).put(row, m);
				rows.add(row);
			}
		}
		List<Column> columns = new ArrayList<>(cells.keySet());
		Column base = columns.isEmpty() ? null : columns.get(0);
		if (baseline != null) {
			base = columns.stream().filter(c -> c.label(multipleRuns).equals(baseline) || c.target().equals(baseline))
					.findFirst()
					.orElseThrow(() -> new IllegalArgumentException("No column '" + baseline + "'; columns: "
							+ columns.stream().map(c -> c.label(multipleRuns)).toList()));
		}

		StringBuilder out = new StringBuilder();
		out.append("# RDF4J benchmark comparison\n\n");
		appendRuns(out, reports);
		appendValidation(out, reports);
		appendLoads(out, reports, multipleRuns);

		Map<String, List<Row>> byWorkload = new TreeMap<>();
		for (Row r : rows) {
			byWorkload.computeIfAbsent(r.phase() + "\u0000" + r.workload(), k -> new ArrayList<>()).add(r);
		}
		for (Map.Entry<String, List<Row>> entry : byWorkload.entrySet()) {
			String[] key = entry.getKey().split("\u0000", 2);
			out.append("## ").append(key[0].equals("load") ? "Load: " : "").append(key[1]).append("\n\n");
			if (base != null) {
				out.append("Baseline: ").append(base.label(multipleRuns)).append(". Ratio = score / baseline score.\n\n");
			}
			out.append("| query |");
			for (Column c : columns) {
				out.append(' ').append(c.label(multipleRuns)).append(" |");
			}
			out.append("\n|---|");
			out.append("---:|".repeat(columns.size()));
			out.append('\n');
			for (Row row : entry.getValue()) {
				out.append("| ").append(row.query()).append(" |");
				Measurement baseM = base == null ? null : cells.get(base).get(row);
				for (Column c : columns) {
					Measurement m = cells.get(c).get(row);
					out.append(' ').append(cell(m, c.equals(base) ? null : baseM)).append(" |");
				}
				out.append('\n');
			}
			out.append('\n');
		}
		return out.toString();
	}

	private static String cell(Measurement m, Measurement base) {
		if (m == null) {
			return "–";
		}
		StringBuilder sb = new StringBuilder(format(m.score()));
		if (!Double.isNaN(m.scoreError()) && m.scoreError() > 0) {
			sb.append(" ± ").append(format(m.scoreError()));
		}
		sb.append(' ').append(m.unit());
		String mixes = m.attributes().get("mixesPerOp");
		if (mixes != null && m.unit().equals("ms/op") && m.score() > 0) {
			double qmph = Integer.parseInt(mixes) * 3_600_000d / m.score();
			sb.append(" (").append(String.format(Locale.ROOT, "%,.0f", qmph)).append(" QMpH)");
		}
		if (base != null && base.score() > 0 && base.unit().equals(m.unit())) {
			sb.append(" **").append(String.format(Locale.ROOT, "%.2f×", m.score() / base.score())).append("**");
		}
		return sb.toString();
	}

	private static void appendRuns(StringBuilder out, List<NamedReport> reports) {
		out.append("| run | started | RDF4J | Java | CPU | cores | max heap |\n|---|---|---|---|---|---:|---:|\n");
		for (NamedReport nr : reports) {
			RunMetadata r = nr.report().run();
			out.append("| ").append(nr.name()).append(" | ").append(r.startedAt()).append(" | ")
					.append(r.rdf4jVersion()).append(" | ").append(r.javaVersion()).append(" | ").append(r.cpu())
					.append(" | ").append(r.availableProcessors()).append(" | ")
					.append(r.maxHeapBytes() / (1024 * 1024)).append(" MiB |\n");
		}
		out.append('\n');
	}

	private static void appendValidation(StringBuilder out, List<NamedReport> reports) {
		List<String> problems = new ArrayList<>();
		for (NamedReport nr : reports) {
			Map<ValidationRecord.Status, Integer> counts = new TreeMap<>();
			for (ValidationRecord v : nr.report().validations()) {
				counts.merge(v.status(), 1, Integer::sum);
				if (v.status() != ValidationRecord.Status.OK) {
					problems.add("| " + nr.name() + " | " + v.workload() + " | " + v.query() + " | " + v.target()
							+ " | " + v.status() + " | " + (v.detail() == null ? "" : v.detail().replace("|", "\\|"))
							+ " |");
				}
			}
			out.append("Validation (").append(nr.name()).append("): ")
					.append(counts.isEmpty() ? "not run" : counts.toString()).append("\n\n");
		}
		if (!problems.isEmpty()) {
			out.append("| run | workload | query | target | status | detail |\n|---|---|---|---|---|---|\n");
			problems.forEach(p -> out.append(p).append('\n'));
			out.append('\n');
		}
	}

	private static void appendLoads(StringBuilder out, List<NamedReport> reports, boolean multipleRuns) {
		List<String> lines = new ArrayList<>();
		for (NamedReport nr : reports) {
			for (LoadRecord l : nr.report().loads()) {
				lines.add("| " + (multipleRuns ? nr.name() + " / " : "") + l.target() + " | " + l.workload() + " | "
						+ (l.reused() ? "reused cached store | | | "
								: String.format(Locale.ROOT, "%,d | %,d | %,d | ", l.statements(),
										l.loadMillis(), l.commitMillis()))
						+ (l.sizeOnDiskBytes() < 0 ? "" : String.format(Locale.ROOT, "%,.1f MiB",
								l.sizeOnDiskBytes() / (1024d * 1024d)))
						+ " |");
			}
		}
		if (!lines.isEmpty()) {
			out.append("## Initial loads (single run, before validation)\n\n")
					.append("| target | workload | statements | load ms | commit ms | size |\n")
					.append("|---|---|---:|---:|---:|---:|\n");
			lines.forEach(l -> out.append(l).append('\n'));
			out.append('\n');
		}
	}

	static String format(double v) {
		if (Double.isNaN(v)) {
			return "NaN";
		}
		double abs = Math.abs(v);
		if (abs >= 100) {
			return String.format(Locale.ROOT, "%,.0f", v);
		}
		if (abs >= 1) {
			return String.format(Locale.ROOT, "%.2f", v);
		}
		return String.format(Locale.ROOT, "%.4f", v);
	}
}
