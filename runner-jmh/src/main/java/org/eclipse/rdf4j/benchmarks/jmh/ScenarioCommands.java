/*
 * Copyright (c) 2026 Eclipse RDF4J contributors.
 * SPDX-License-Identifier: BSD-3-Clause
 * AI Disclosure: This file was largely generated with Claude Code (Claude Opus 5.5).
 */
package org.eclipse.rdf4j.benchmarks.jmh;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

import org.eclipse.rdf4j.benchmarks.core.result.LoadRecord;
import org.eclipse.rdf4j.benchmarks.core.result.MixRecord;
import org.eclipse.rdf4j.benchmarks.core.result.MixRecord.OperationStats;
import org.eclipse.rdf4j.benchmarks.core.result.RunMetadata;
import org.eclipse.rdf4j.benchmarks.core.result.RunReport;
import org.eclipse.rdf4j.benchmarks.core.target.BenchmarkTarget;
import org.eclipse.rdf4j.benchmarks.core.target.LoadedTarget;
import org.eclipse.rdf4j.benchmarks.core.target.Targets;
import org.eclipse.rdf4j.benchmarks.core.workload.MixSpec;
import org.eclipse.rdf4j.benchmarks.core.workload.Workload;
import org.eclipse.rdf4j.benchmarks.core.workload.Workloads;
import org.eclipse.rdf4j.benchmarks.report.Comparison;
import org.eclipse.rdf4j.benchmarks.scenario.LoadScenario;
import org.eclipse.rdf4j.benchmarks.scenario.MixRunner;

/** The scenario runner commands {@code load} and {@code mix}. They run in this JVM, without JMH. */
final class ScenarioCommands {

	private ScenarioCommands() {
	}

	/** {@code load}: bulk load into fresh stores, {@code --repeat} times per target and workload. */
	static int load(Args args) throws IOException {
		List<String> targets = args.list("targets");
		List<String> workloads = args.list("workloads").stream().map(Workloads::canonical).toList();
		int repeat = args.integer("repeat", 3);
		Path out = Path.of(args.get("out", Main.defaultOut("load")));
		String label = args.get("label", out.getFileName().toString().replaceFirst("\\.json$", ""));
		Map<String, String> settings = Main.settings(args);
		args.rejectUnknown();
		if (targets.isEmpty() || workloads.isEmpty() || repeat < 1) {
			throw new IllegalArgumentException("--targets and --workloads are required, and --repeat must be >= 1");
		}
		checkTargets(targets);
		List<Workload> resolved = workloads.stream().map(Workloads::create).toList();

		List<LoadRecord> loads = new ArrayList<>();
		for (Workload workload : resolved) {
			for (String target : targets) {
				for (int i = 1; i <= repeat; i++) {
					Main.log("Loading " + workload.dataset().id() + " into " + target + " (" + i + "/" + repeat + ")");
					LoadRecord r = LoadScenario.run(target, workload.id(), workload.dataset());
					loads.add(r);
					Main.log(String.format(Locale.ROOT,
							"  %,d statements: load %,d ms, commit %,d ms, ready %,d ms, reopen %s, size %s",
							r.statements(), r.loadMillis(), r.commitMillis(), r.readyMillis(),
							r.reopenMillis() < 0 ? "–" : String.format(Locale.ROOT, "%,d ms", r.reopenMillis()),
							r.sizeOnDiskBytes() < 0 ? "–"
									: String.format(Locale.ROOT, "%,.1f MiB", r.sizeOnDiskBytes() / 1048576d)));
				}
			}
		}
		RunReport report = new RunReport(RunReport.SCHEMA_VERSION, RunMetadata.collect(label, settings), loads,
				List.of(), List.of(), List.of());
		write(report, out, label);
		return 0;
	}

	/**
	 * {@code mix}: each selected mix of each workload on each target, once per client count. Mixes that modify data
	 * run on a private copy of the loaded store, a fresh one for every client count.
	 */
	static int mix(Args args) throws IOException {
		List<String> targets = args.list("targets");
		List<String> workloads = args.list("workloads").stream().map(Workloads::canonical).toList();
		List<String> mixSelection = args.list("mix");
		List<Integer> clientCounts = args.list("clients").stream().map(Integer::valueOf).toList();
		if (clientCounts.isEmpty()) {
			clientCounts = List.of(1);
		}
		int warmup = args.integer("warmup", 50);
		int runs = args.integer("runs", 500);
		int timeout = args.integer("query-timeout", 120);
		Path out = Path.of(args.get("out", Main.defaultOut("mix")));
		String label = args.get("label", out.getFileName().toString().replaceFirst("\\.json$", ""));
		Main.configureStoreCache(args);
		Map<String, String> settings = Main.settings(args);
		args.rejectUnknown();
		if (targets.isEmpty() || workloads.isEmpty()) {
			throw new IllegalArgumentException("--targets and --workloads are required");
		}
		checkTargets(targets);
		List<Integer> clients = clientCounts;
		List<Workload> resolved = workloads.stream().map(Workloads::create).toList();
		for (Workload w : resolved) {
			List<MixSpec> mixes = w.selectMixes(mixSelection);
			if (mixes.isEmpty()) {
				throw new IllegalArgumentException("Workload " + w.id() + " has no query mix");
			}
			for (MixSpec m : mixes) {
				// fail now, not after the first targets have run, on bad settings or too few update transactions
				new MixRunner.Settings(clients.stream().mapToInt(Integer::intValue).min().orElse(1), warmup, runs,
						timeout);
				if (m.maxMixes() > 0 && warmup + runs > m.maxMixes()) {
					throw new IllegalArgumentException("Mix " + m.id() + " of " + w.id() + " can produce at most "
							+ m.maxMixes() + " mixes, but --warmup + --runs = " + (warmup + runs));
				}
			}
		}

		List<MixRecord> records = new ArrayList<>();
		for (Workload workload : resolved) {
			for (MixSpec mix : workload.selectMixes(mixSelection)) {
				List<MixRecord> group = new ArrayList<>();
				for (String target : targets) {
					if (mix.modifiesData()) {
						for (int c : clients) {
							try (LoadedTarget loaded = LoadedTarget.openCopy(target, workload.dataset())) {
								group.add(runOne(loaded, workload, mix, c, warmup, runs, timeout));
							}
						}
					} else {
						try (LoadedTarget loaded = LoadedTarget.open(target, workload.dataset())) {
							for (int c : clients) {
								group.add(runOne(loaded, workload, mix, c, warmup, runs, timeout));
							}
						}
					}
				}
				records.addAll(crossCheck(group, mix, targets.get(0)));
			}
		}
		RunReport report = new RunReport(RunReport.SCHEMA_VERSION, RunMetadata.collect(label, settings), List.of(),
				List.of(), List.of(), records);
		write(report, out, label);
		if (report.hasMixFailures()) {
			Main.log("Some mixes failed or differ between targets; see the report");
			return 3;
		}
		return 0;
	}

	private static MixRecord runOne(LoadedTarget loaded, Workload workload, MixSpec mix, int clients, int warmup,
			int runs, int timeout) {
		BenchmarkTarget target = loaded.target();
		Main.log("Mix " + mix.id() + " of " + workload.id() + " on " + target.id() + " with " + clients
				+ " client(s)");
		MixRunner.Result r = MixRunner.run(target.repository(), mix,
				new MixRunner.Settings(clients, warmup, runs, timeout), line -> Main.log("  " + line));
		String state = mix.modifiesData() ? MixRunner.stateFingerprint(target.repository()) : null;
		Main.log(String.format(Locale.ROOT, "  %s: %,.1f QMpH (%,d mixes in %,d ms)%s", r.status(), r.qmph(), runs,
				r.wallMillis(), r.detail() == null ? "" : "; " + r.detail()));
		return new MixRecord(target.id(), target.config(), workload.id(), workload.dataset().id(), mix.id(),
				mix.name(), clients, warmup, runs, mix.operationsPerMix(), r.wallMillis(), r.qmph(), r.status(),
				r.detail(), state, r.operations(), mix.attributes());
	}

	/**
	 * Compares each target's results with the reference target's, for the same client count: the total result rows
	 * per query (independent of the order in which clients ran the mixes, for read-only mixes and for one client) and,
	 * for mixes that modify data, the final store content. Differences mark the record {@code MISMATCH}.
	 */
	static List<MixRecord> crossCheck(List<MixRecord> group, MixSpec mix, String referenceTarget) {
		String referenceId;
		try (BenchmarkTarget t = Targets.create(referenceTarget)) {
			referenceId = t.id();
		}
		List<MixRecord> checked = new ArrayList<>();
		for (MixRecord r : group) {
			MixRecord ref = group.stream()
					.filter(g -> g.clients() == r.clients() && g != r && referenceId.equals(g.target()))
					.findFirst()
					.orElse(null);
			List<String> problems = new ArrayList<>();
			if (ref != null) {
				if (!Objects.equals(ref.stateCheck(), r.stateCheck())) {
					problems.add("store content after the run differs from " + ref.target() + ": " + r.stateCheck()
							+ " vs " + ref.stateCheck());
				}
				boolean rowsComparable = !mix.modifiesData() || r.clients() == 1;
				if (rowsComparable && "OK".equals(r.status()) && "OK".equals(ref.status())) {
					for (OperationStats op : r.operations()) {
						ref.operations()
								.stream()
								.filter(o -> o.query().equals(op.query()) && o.rows() != op.rows())
								.findFirst()
								.ifPresent(o -> problems.add(op.query() + " returned " + op.rows() + " rows in total, "
										+ ref.target() + " " + o.rows()));
					}
				}
			}
			if (problems.isEmpty()) {
				checked.add(r);
			} else {
				String detail = String.join("; ", problems);
				Main.log("  MISMATCH " + r.target() + " (" + r.clients() + " clients): " + detail);
				checked.add(new MixRecord(r.target(), r.targetConfig(), r.workload(), r.dataset(), r.mix(),
						r.mixName(), r.clients(), r.warmupMixes(), r.mixes(), r.operationsPerMix(), r.wallMillis(),
						r.qmph(), "MISMATCH", r.detail() == null ? detail : r.detail() + "; " + detail,
						r.stateCheck(), r.operations(), r.attributes()));
			}
		}
		return checked;
	}

	private static void checkTargets(List<String> targets) {
		for (String target : targets) {
			try (BenchmarkTarget t = Targets.create(target)) {
				// creating the target checks its options
			}
		}
	}

	private static void write(RunReport report, Path out, String label) throws IOException {
		report.write(out);
		Path md = Path.of(out.toString().replaceFirst("\\.json$", "") + ".md");
		Files.writeString(md, Comparison.markdown(List.of(new Comparison.NamedReport(label, report)), null));
		Main.log("Wrote " + out + " and " + md);
	}
}
