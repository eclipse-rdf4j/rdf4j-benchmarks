/*
 * Copyright (c) 2026 Eclipse RDF4J contributors.
 * SPDX-License-Identifier: BSD-3-Clause
 * AI Disclosure: This file was largely generated with Claude Code (Claude Opus 5.5).
 */
package org.eclipse.rdf4j.benchmarks.jmh;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import org.eclipse.rdf4j.benchmarks.core.result.LoadRecord;
import org.eclipse.rdf4j.benchmarks.core.result.Measurement;
import org.eclipse.rdf4j.benchmarks.core.result.RunMetadata;
import org.eclipse.rdf4j.benchmarks.core.result.RunReport;
import org.eclipse.rdf4j.benchmarks.core.result.ValidationRecord;
import org.eclipse.rdf4j.benchmarks.core.target.BenchmarkTarget;
import org.eclipse.rdf4j.benchmarks.core.target.LoadStats;
import org.eclipse.rdf4j.benchmarks.core.target.LoadedTarget;
import org.eclipse.rdf4j.benchmarks.core.target.TargetProvider;
import org.eclipse.rdf4j.benchmarks.core.target.Targets;
import org.eclipse.rdf4j.benchmarks.core.validate.Validator;
import org.eclipse.rdf4j.benchmarks.core.workload.DatasetCache;
import org.eclipse.rdf4j.benchmarks.core.workload.QuerySpec;
import org.eclipse.rdf4j.benchmarks.core.workload.Workload;
import org.eclipse.rdf4j.benchmarks.core.workload.WorkloadProvider;
import org.eclipse.rdf4j.benchmarks.core.workload.Workloads;
import org.eclipse.rdf4j.benchmarks.report.Comparison;
import org.openjdk.jmh.results.BenchmarkResult;
import org.openjdk.jmh.results.IterationResult;
import org.openjdk.jmh.results.Result;
import org.openjdk.jmh.results.RunResult;
import org.openjdk.jmh.results.format.ResultFormatType;
import org.openjdk.jmh.runner.Runner;
import org.openjdk.jmh.runner.RunnerException;
import org.openjdk.jmh.runner.options.ChainedOptionsBuilder;
import org.openjdk.jmh.runner.options.OptionsBuilder;
import org.openjdk.jmh.runner.options.TimeValue;

/** Command-line entry point of {@code rdf4j-benchmarks.jar}. */
public final class Main {

	private static final Set<String> FLAGS = Set.of("load", "no-validate", "allow-invalid", "fail-on-invalid",
			"no-store-cache", "help");

	private static final String USAGE = """
			Usage: java -jar rdf4j-benchmarks.jar <command> [options]

			Commands:
			  list      [--workloads W]          Workloads, variants, targets; with --workloads also the query ids
			  validate  --targets T --workloads W [--queries Q] [--query-timeout S] [--out FILE]
			            Load the data into every target and check every query's result
			  run       --targets T --workloads W [--queries Q] [options]
			            Validate, then measure with JMH, then write a JSON report and a Markdown comparison
			  compare   FILE... [--baseline COLUMN] [--out FILE.md]
			            Compare targets within one report, or runs (e.g. RDF4J versions) across reports
			  load      --targets T --workloads W [--repeat N] [--out FILE]
			            Bulk-load each workload's data into fresh stores; time load, commit, readiness, reopen
			  mix       --targets T --workloads W [--mix IDS] [--clients 1,4] [--warmup N] [--runs N] [--out FILE]
			            Run query mixes (e.g. BSBM) with concurrent clients in this JVM and report QMpH

			Specs:
			  targets    memory | native | lmdb, with setter options: lmdb?forceSync=true&tripleIndexes=spoc,posc
			  workloads  themes:library | datagovbe | bsbm-explore:bsbm-100?instances=20 | bsbm-explore:file?path=...
			             bsbm-bi:bsbm-100 | bsbm-explore-update:file?path=dataset.nt&updates=dataset_update.nt
			  Separate several specs with ',' or ';' (use ';' after a spec with options).
			  The first target is the reference for cross-target result validation.
			  --queries  default (default) | all | ids, e.g. q1,q2 or q* (applies to every workload)

			run options:
			  --out FILE            JSON report (default results/run-<timestamp>.json; a .md is written next to it)
			  --label NAME          Label of the run, used as column prefix by compare
			  --forks N             JMH forks (default 1)
			  --warmup N            Warmup iterations (default 5)       --warmup-time T  (default 2s)
			  --iterations N        Measurement iterations (default 5)  --time T         (default 2s)
			  --heap SIZE           -Xms/-Xmx of the forked JVMs (default 4g)
			  --jvm-args "ARGS"     Extra JVM arguments for the forked JVMs
			  --load                Also measure bulk loading (single-shot, fresh store per iteration)
			  --query-timeout S     Per-query timeout during validation in seconds (default 120, 0 = none)
			  --no-validate         Skip result validation (not recommended)
			  --allow-invalid       Also measure queries that failed validation (default: skip them)
			  --fail-on-invalid     Measure nothing if any query fails validation
			  --store-cache DIR     Reuse loaded on-disk stores across trials and runs
			                        (default <cache>/stores; --no-store-cache to disable)

			load options:
			  --repeat N            Loads per target and workload (default 3); never uses the store cache

			mix options:
			  --mix IDS             Mixes to run (default: every mix of the workload), e.g. explore, bi
			  --clients N,...       Concurrent clients; one run per count (default 1)
			  --warmup N            Unmeasured mixes before measuring (default 50, as BSBM)
			  --runs N              Measured mixes (default 500, as BSBM)
			  --query-timeout S     Per-operation timeout in seconds (default 120, 0 = none)
			  --label, --out, --store-cache, --no-store-cache as for run
			  Mixes that modify data run on a private copy of the loaded store. Set the heap with java -Xmx.

			Data is downloaded into ~/.cache/rdf4j-benchmarks (override: -Drdf4j.benchmarks.cache=DIR).
			""";

	private Main() {
	}

	public static void main(String[] argv) throws Exception {
		if (argv.length == 0 || argv[0].equals("--help") || argv[0].equals("help")) {
			System.out.println(USAGE);
			return;
		}
		String command = argv[0];
		Args args = new Args(java.util.Arrays.copyOfRange(argv, 1, argv.length), FLAGS);
		int exit = switch (command) {
		case "list" -> list(args);
		case "validate" -> validateCommand(args);
		case "run" -> run(args);
		case "compare" -> compare(args);
		case "load" -> ScenarioCommands.load(args);
		case "mix" -> ScenarioCommands.mix(args);
		default -> {
			System.err.println("Unknown command '" + command + "'\n\n" + USAGE);
			yield 64;
		}
		};
		System.exit(exit);
	}

	private static int list(Args args) {
		List<String> workloads = args.list("workloads");
		args.rejectUnknown();
		if (!workloads.isEmpty()) {
			for (String spec : workloads) {
				Workload w = Workloads.create(spec);
				System.out.println(w.id() + " — " + w.description());
				for (QuerySpec q : w.queries()) {
					System.out.printf("  %-48s %-14s %s%s%n", q.id(), q.group(), q.name(),
							q.enabledByDefault() ? "" : "  [only when selected]");
				}
			}
			return 0;
		}
		System.out.println("Workloads:");
		for (WorkloadProvider p : Workloads.providers().values()) {
			System.out.println("  " + p.name() + " — " + p.description());
			System.out.println("      variants: " + String.join(", ", p.variants()) + " (default " + p.variants()
					.get(0) + ")");
		}
		System.out.println("Targets:");
		for (TargetProvider p : Targets.providers().values()) {
			System.out.println("  " + p.name() + " — " + p.description());
		}
		return 0;
	}

	/** Shared state of validate and run. */
	private static final class Session {
		final List<String> targets;
		final List<String> workloads;
		final List<String> querySelection;
		final List<LoadRecord> loads = new ArrayList<>();
		final List<ValidationRecord> validations = new ArrayList<>();
		final Map<String, Map<String, String>> targetConfigs = new LinkedHashMap<>();
		final int queryTimeout;

		Session(Args args) {
			queryTimeout = args.integer("query-timeout", 120);
			targets = args.list("targets");
			workloads = args.list("workloads").stream().map(Workloads::canonical).toList();
			querySelection = args.list("queries");
			if (targets.isEmpty() || workloads.isEmpty()) {
				throw new IllegalArgumentException("--targets and --workloads are required");
			}
			checkSpecs();
		}

		/**
		 * Resolves every target, workload and query selection before anything is loaded, so that a mistyped spec
		 * fails at once rather than after earlier workloads have run. Workloads are cached, so this adds no work.
		 */
		private void checkSpecs() {
			for (String target : targets) {
				try (BenchmarkTarget t = Targets.create(target)) {
					// creating the target checks its options; nothing is prepared yet
				}
			}
			for (String workload : workloads) {
				Workloads.create(workload).select(querySelection);
			}
		}
	}

	static void configureStoreCache(Args args) {
		String dir = args.get("store-cache", null);
		if (args.flag("no-store-cache")) {
			System.clearProperty(LoadedTarget.STORE_CACHE_PROPERTY);
		} else if (dir != null) {
			System.setProperty(LoadedTarget.STORE_CACHE_PROPERTY, dir);
		} else if (System.getProperty(LoadedTarget.STORE_CACHE_PROPERTY) == null) {
			System.setProperty(LoadedTarget.STORE_CACHE_PROPERTY,
					DatasetCache.cacheRoot().resolve("stores").toString());
		}
	}

	private static int validateCommand(Args args) throws IOException {
		Session session = new Session(args);
		configureStoreCache(args);
		Path out = Path.of(args.get("out", defaultOut("validate")));
		args.rejectUnknown();
		validate(session);
		RunReport report = new RunReport(RunReport.SCHEMA_VERSION,
				RunMetadata.collect("validate", settings(args)), session.loads, session.validations, List.of());
		report.write(out);
		System.out.println("Wrote " + out);
		return report.hasValidationFailures() ? 2 : 0;
	}

	private static void validate(Session session) {
		for (String workloadId : session.workloads) {
			Workload workload = Workloads.create(workloadId);
			List<QuerySpec> queries = workload.select(session.querySelection);
			if (queries.isEmpty()) {
				log("Workload " + workloadId + " has no queries to validate (its mixes run with the mix command)");
				continue;
			}
			Map<String, Map<String, Validator.Outcome>> outcomes = new LinkedHashMap<>();
			for (String target : session.targets) {
				log("Validating " + workloadId + " on " + target + " (" + queries.size() + " queries)");
				try (LoadedTarget loaded = LoadedTarget.open(target, workload.dataset())) {
					String targetId = loaded.target().id();
					session.targetConfigs.put(target, loaded.target().config());
					LoadStats s = loaded.loadStats();
					session.loads.add(new LoadRecord(target, loaded.target().config(), workloadId,
							workload.dataset().id(), workload.dataset().fingerprint(), s == null,
							s == null ? -1 : s.statements(), s == null ? -1 : s.loadNanos() / 1_000_000,
							s == null ? -1 : s.commitNanos() / 1_000_000, s == null ? -1 : s.sizeOnDiskBytes()));
					if (!targetId.equals(target)) {
						log("  (canonical target id: " + targetId + ")");
					}
					if (s != null) {
						log(String.format("  loaded %,d statements in %,d ms", s.statements(),
								s.totalNanos() / 1_000_000));
					} else {
						log("  reused cached store");
					}
					outcomes.put(target, Validator.run(loaded.target().repository(), queries, session.queryTimeout,
							line -> log("    " + line)));
				}
			}
			List<ValidationRecord> records = Validator.check(workloadId, queries, outcomes);
			session.validations.addAll(records);
			for (ValidationRecord r : records) {
				if (r.status() != ValidationRecord.Status.OK) {
					log("  " + r.status() + " " + workloadId + " " + r.query() + " on " + r.target() + ": "
							+ r.detail());
				}
			}
			long failures = records.stream().filter(r -> r.status().isFailure()).count();
			log("  " + workloadId + ": " + (records.size() - failures) + " of " + records.size()
					+ " checks passed");
		}
	}

	private static int run(Args args) throws IOException, RunnerException {
		Session session = new Session(args);
		configureStoreCache(args);
		Path out = Path.of(args.get("out", defaultOut("run")));
		String label = args.get("label", out.getFileName().toString().replaceFirst("\\.json$", ""));
		boolean validate = !args.flag("no-validate");
		boolean allowInvalid = args.flag("allow-invalid");
		boolean failOnInvalid = args.flag("fail-on-invalid");
		boolean measureLoad = args.flag("load");
		int forks = args.integer("forks", 1);
		int warmup = args.integer("warmup", 5);
		int iterations = args.integer("iterations", 5);
		TimeValue warmupTime = TimeValue.fromString(args.get("warmup-time", "2s"));
		TimeValue time = TimeValue.fromString(args.get("time", "2s"));
		String heap = args.get("heap", "4g");
		String extraJvmArgs = args.get("jvm-args", "");
		Map<String, String> settings = settings(args);
		args.rejectUnknown();

		if (validate) {
			validate(session);
			boolean failed = session.validations.stream().anyMatch(v -> v.status().isFailure());
			if (failed && failOnInvalid) {
				RunReport report = new RunReport(RunReport.SCHEMA_VERSION, RunMetadata.collect(label, settings),
						session.loads, session.validations, List.of());
				report.write(out);
				log("Validation failed; nothing measured (--fail-on-invalid). Report: " + out);
				return 2;
			}
		}

		List<String> jvmArgs = new ArrayList<>(List.of("-Xms" + heap, "-Xmx" + heap));
		if (!extraJvmArgs.isBlank()) {
			jvmArgs.addAll(List.of(extraJvmArgs.trim().split("\\s+")));
		}
		// Forked JVMs do not inherit system properties: pass on the harness settings.
		System.getProperties().forEach((k, v) -> {
			if (k.toString().startsWith("rdf4j.benchmarks.")) {
				jvmArgs.add("-D" + k + "=" + v);
			}
		});

		List<Measurement> measurements = new ArrayList<>();
		Path jmhDir = siblingDir(out, "jmh");
		int skipped = 0;
		for (String workloadId : session.workloads) {
			Workload workload = Workloads.create(workloadId);
			List<QuerySpec> queries = workload.select(session.querySelection);
			Map<String, QuerySpec> byId = new LinkedHashMap<>();
			for (QuerySpec q : queries) {
				boolean invalid = session.validations.stream().anyMatch(v -> v.workload().equals(workloadId)
						&& v.query().equals(q.id()) && v.status().isFailure());
				if (invalid && !allowInvalid) {
					log("Skipping " + workloadId + " " + q.id() + ": failed validation on at least one target");
					skipped++;
				} else {
					byId.put(q.id(), q);
				}
			}
			if (byId.isEmpty()) {
				continue;
			}
			ChainedOptionsBuilder options = new OptionsBuilder()
					.include("^" + QueryBenchmark.class.getName().replace(".", "\\.") + "\\.run$")
					.param("target", session.targets.toArray(String[]::new))
					.param("workload", workloadId)
					.param("query", byId.keySet().toArray(String[]::new))
					.forks(forks)
					.warmupIterations(warmup).warmupTime(warmupTime)
					.measurementIterations(iterations).measurementTime(time)
					.jvmArgsAppend(jvmArgs.toArray(String[]::new))
					.shouldFailOnError(false)
					.resultFormat(ResultFormatType.JSON)
					.result(jmhDir.resolve(safe(workloadId) + ".json").toString());
			Files.createDirectories(jmhDir);
			Collection<RunResult> results = new Runner(options.build()).run();
			for (RunResult rr : results) {
				QuerySpec q = byId.get(rr.getParams().getParam("query"));
				measurements.add(toMeasurement(rr, "query", session, workload, q.id(), q.name(), q.group(),
						q.texts().size(), q.attributes()));
			}
		}
		if (measureLoad) {
			for (String workloadId : session.workloads) {
				Workload workload = Workloads.create(workloadId);
				ChainedOptionsBuilder options = new OptionsBuilder()
						.include("^" + LoadBenchmark.class.getName().replace(".", "\\.") + "\\.load$")
						.param("target", session.targets.toArray(String[]::new))
						.param("workload", workloadId)
						.forks(forks)
						.jvmArgsAppend(jvmArgs.toArray(String[]::new))
						.shouldFailOnError(false)
						.resultFormat(ResultFormatType.JSON)
						.result(jmhDir.resolve(safe(workloadId) + "-load.json").toString());
				for (RunResult rr : new Runner(options.build()).run()) {
					measurements.add(toMeasurement(rr, "load", session, workload, "load", "bulk load", "load", 1,
							Map.of()));
				}
			}
		}

		RunReport report = new RunReport(RunReport.SCHEMA_VERSION, RunMetadata.collect(label, settings),
				session.loads, session.validations, measurements);
		report.write(out);
		String markdown = Comparison.markdown(List.of(new Comparison.NamedReport(label, report)), null);
		Path md = Path.of(out.toString().replaceFirst("\\.json$", "") + ".md");
		Files.writeString(md, markdown);
		System.out.println();
		System.out.println(markdown);
		log("Wrote " + out + " and " + md);
		if (skipped > 0) {
			log(skipped + " quer" + (skipped == 1 ? "y was" : "ies were")
					+ " skipped because validation failed; see the report");
			return 3;
		}
		return 0;
	}

	private static Measurement toMeasurement(RunResult rr, String phase, Session session, Workload workload,
			String query, String name, String group, int textsPerOp, Map<String, String> attributes) {
		String target = rr.getParams().getParam("target");
		Result<?> primary = rr.getPrimaryResult();
		List<Double> samples = new ArrayList<>();
		for (BenchmarkResult br : rr.getBenchmarkResults()) {
			for (IterationResult ir : br.getIterationResults()) {
				samples.add(ir.getPrimaryResult().getScore());
			}
		}
		return new Measurement(phase, target, session.targetConfigs.getOrDefault(target, Map.of()), workload.id(),
				workload.dataset().id(), query, name, group, textsPerOp, rr.getParams().getMode().shortLabel(),
				primary.getScoreUnit(), primary.getScore(), primary.getScoreError(), samples, attributes);
	}

	private static int compare(Args args) throws IOException {
		String baseline = args.get("baseline", null);
		String outFile = args.get("out", null);
		args.rejectUnknown();
		if (args.positional().isEmpty()) {
			throw new IllegalArgumentException("compare needs at least one report file");
		}
		List<Comparison.NamedReport> reports = new ArrayList<>();
		for (String file : args.positional()) {
			RunReport report = RunReport.read(Path.of(file));
			String name = report.run().label() != null ? report.run().label()
					: Path.of(file).getFileName().toString();
			reports.add(new Comparison.NamedReport(name, report));
		}
		String markdown = Comparison.markdown(reports, baseline);
		if (outFile != null) {
			Files.writeString(Path.of(outFile), markdown);
			log("Wrote " + outFile);
		} else {
			System.out.println(markdown);
		}
		return 0;
	}

	static Map<String, String> settings(Args args) {
		Map<String, String> settings = new TreeMap<>(args.all());
		String cache = System.getProperty(LoadedTarget.STORE_CACHE_PROPERTY);
		if (cache != null) {
			settings.put("storeCache", cache);
		}
		return settings;
	}

	static String defaultOut(String prefix) {
		return "results/" + prefix + "-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"))
				+ ".json";
	}

	private static Path siblingDir(Path out, String suffix) {
		String base = out.getFileName().toString().replaceFirst("\\.json$", "");
		Path parent = out.toAbsolutePath().getParent();
		return parent.resolve(base + "-" + suffix);
	}

	private static String safe(String s) {
		return s.replaceAll("[^A-Za-z0-9._-]", "_");
	}

	static void log(String message) {
		System.err.println("[rdf4j-benchmarks] " + message);
	}
}
