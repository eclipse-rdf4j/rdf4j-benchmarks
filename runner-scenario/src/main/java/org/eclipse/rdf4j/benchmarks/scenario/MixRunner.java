/*
 * Copyright (c) 2026 Eclipse RDF4J contributors.
 * SPDX-License-Identifier: BSD-3-Clause
 * AI Disclosure: This file was largely generated with Claude Code (Claude Opus 5.5).
 */
package org.eclipse.rdf4j.benchmarks.scenario;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.function.Consumer;

import org.eclipse.rdf4j.benchmarks.core.exec.QueryExecution;
import org.eclipse.rdf4j.benchmarks.core.exec.ResultFingerprint;
import org.eclipse.rdf4j.benchmarks.core.result.MixRecord.OperationStats;
import org.eclipse.rdf4j.benchmarks.core.workload.MixSpec;
import org.eclipse.rdf4j.benchmarks.core.workload.Operation;
import org.eclipse.rdf4j.query.QueryInterruptedException;
import org.eclipse.rdf4j.repository.Repository;
import org.eclipse.rdf4j.repository.RepositoryConnection;

/**
 * Runs a query mix the way the BSBM test driver does: first {@code warmupMixes} unmeasured mixes, then
 * {@code mixes} measured mixes. {@code clients} threads, each with its own connection, take the next mix from one
 * shared generator until the phase's mixes are used up, and execute its operations in order. Query mixes per hour
 * (QMpH) are measured mixes per hour of wall-clock time of the measured phase.
 * <p>
 * Every result is read completely. A failed or timed-out operation is counted and the run continues.
 */
public final class MixRunner {

	/**
	 * @param timeoutSeconds maximum execution time per operation (RDF4J {@code setMaxExecutionTime}), 0 for none
	 */
	public record Settings(int clients, int warmupMixes, int mixes, int timeoutSeconds) {
		public Settings {
			if (clients < 1 || mixes < 1 || warmupMixes < 0 || timeoutSeconds < 0) {
				throw new IllegalArgumentException("Need clients >= 1, mixes >= 1, warmup >= 0 and timeout >= 0");
			}
		}
	}

	/**
	 * @param status {@code OK}, or {@code FAILED} if any measured or warmup operation failed or timed out
	 */
	public record Result(long wallMillis, double qmph, String status, String detail,
			List<OperationStats> operations) {
	}

	private MixRunner() {
	}

	public static Result run(Repository repository, MixSpec mix, Settings settings, Consumer<String> log) {
		long needed = (long) settings.warmupMixes() + settings.mixes();
		if (mix.maxMixes() > 0 && needed > mix.maxMixes()) {
			throw new IllegalArgumentException("Mix " + mix.id() + " can produce at most " + mix.maxMixes()
					+ " mixes, but warmup + mixes = " + needed);
		}
		try (MixSpec.Generator generator = mix.newGenerator()) {
			Source source = new Source(generator);
			Phase warmup = new Phase(source, settings.warmupMixes(), settings, repository);
			if (settings.warmupMixes() > 0) {
				log.accept("warmup: " + settings.warmupMixes() + " mixes");
				warmup.run();
			}
			log.accept("measuring: " + settings.mixes() + " mixes, " + settings.clients() + " client(s)");
			Phase measured = new Phase(source, settings.mixes(), settings, repository);
			long wallNanos = measured.run();
			long wallMillis = Math.max(1, wallNanos / 1_000_000);
			double qmph = settings.mixes() * 3_600_000.0 / (wallNanos / 1_000_000.0);
			List<OperationStats> stats = measured.statistics(source.templateOrder, wallNanos);
			long failures = warmup.failures() + measured.failures();
			String status = failures == 0 ? "OK" : "FAILED";
			String detail = failures == 0 ? null
					: failures + " operation(s) failed or timed out" + (warmup.failures() > 0
							? " (" + warmup.failures() + " during warmup)"
							: "") + "; first: " + firstNonNull(warmup.firstError, measured.firstError);
			return new Result(wallMillis, qmph, status, detail, stats);
		}
	}

	/**
	 * The store's content as {@code <statements> statements, <hash>}, independent of statement order and blank node
	 * labels; used to check that mixes with updates leave every target in the same state.
	 */
	public static String stateFingerprint(Repository repository) {
		try (RepositoryConnection connection = repository.getConnection()) {
			ResultFingerprint fp = ResultFingerprint.compute(connection,
					List.of("SELECT ?s ?p ?o WHERE { ?s ?p ?o }"));
			return fp.rows() + " statements, " + fp.unorderedHash();
		}
	}

	private static String firstNonNull(String a, String b) {
		return a != null ? a : b;
	}

	/** Hands out mixes from the shared generator. */
	private static final class Source {
		private final MixSpec.Generator generator;
		private List<String> templateOrder;

		Source(MixSpec.Generator generator) {
			this.generator = generator;
		}

		synchronized List<Operation> next() {
			List<Operation> ops = generator.nextMix();
			if (templateOrder == null) {
				templateOrder = ops.stream().map(Operation::query).distinct().toList();
			}
			return ops;
		}
	}

	/** One phase: a fixed number of mixes executed by all clients. */
	private static final class Phase {
		private final Source source;
		private final Settings settings;
		private final Repository repository;
		private int remaining;
		private final List<Recorder> recorders = new ArrayList<>();
		private volatile String firstError;

		Phase(Source source, int mixes, Settings settings, Repository repository) {
			this.source = source;
			this.remaining = mixes;
			this.settings = settings;
			this.repository = repository;
		}

		private synchronized List<Operation> take() {
			if (remaining <= 0) {
				return null;
			}
			remaining--;
			return source.next();
		}

		/** Runs the phase and returns its wall-clock time in nanoseconds. */
		long run() {
			int clients = settings.clients();
			CountDownLatch ready = new CountDownLatch(clients);
			CountDownLatch start = new CountDownLatch(1);
			List<Thread> threads = new ArrayList<>();
			List<Throwable> crashes = new ArrayList<>();
			for (int c = 0; c < clients; c++) {
				Recorder recorder = new Recorder();
				recorders.add(recorder);
				Thread t = new Thread(() -> {
					boolean counted = false;
					try (RepositoryConnection connection = repository.getConnection()) {
						ready.countDown();
						counted = true;
						start.await();
						List<Operation> ops;
						while ((ops = take()) != null) {
							for (Operation op : ops) {
								execute(connection, op, recorder);
							}
						}
					} catch (Throwable e) {
						synchronized (crashes) {
							crashes.add(e);
						}
					} finally {
						if (!counted) {
							ready.countDown();
						}
					}
				}, "rdf4j-benchmarks-client-" + c);
				threads.add(t);
				t.start();
			}
			try {
				ready.await();
				long begin = System.nanoTime();
				start.countDown();
				for (Thread t : threads) {
					t.join();
				}
				long wall = System.nanoTime() - begin;
				if (!crashes.isEmpty()) {
					throw new IllegalStateException("A client failed", crashes.get(0));
				}
				return wall;
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
				throw new IllegalStateException("Interrupted", e);
			}
		}

		private void execute(RepositoryConnection connection, Operation op, Recorder recorder) {
			long begin = System.nanoTime();
			try {
				long rows = 0;
				if (op.kind() == Operation.Kind.UPDATE) {
					QueryExecution.update(connection, op.text(), settings.timeoutSeconds());
				} else {
					rows = QueryExecution.execute(connection, op.text(), settings.timeoutSeconds(), v -> {
					});
				}
				recorder.ok(op, System.nanoTime() - begin, rows);
			} catch (RuntimeException e) {
				long elapsed = System.nanoTime() - begin;
				boolean timedOut = e instanceof QueryInterruptedException || settings.timeoutSeconds() > 0
						&& elapsed >= settings.timeoutSeconds() * 1_000_000_000L;
				String message = op.query() + (timedOut ? " timed out: " : " failed: ") + e;
				recorder.failed(op, timedOut, message);
				if (firstError == null) {
					firstError = message;
				}
			}
		}

		long failures() {
			return recorders.stream().mapToLong(r -> r.failures).sum();
		}

		List<OperationStats> statistics(List<String> order, long wallNanos) {
			Map<String, Recorder.Entry> merged = new LinkedHashMap<>();
			if (order != null) {
				for (String q : order) {
					merged.put(q, null);
				}
			}
			for (Recorder r : recorders) {
				r.entries.forEach((q, e) -> merged.merge(q, e, (a, b) -> a == null ? b.copy() : a.merge(b)));
			}
			List<OperationStats> stats = new ArrayList<>();
			merged.forEach((q, e) -> {
				if (e != null) {
					stats.add(e.toStats(q, wallNanos));
				}
			});
			return stats;
		}
	}

	/** Per-client latencies, so that clients do not contend on shared state. */
	private static final class Recorder {
		final Map<String, Entry> entries = new LinkedHashMap<>();
		long failures;

		void ok(Operation op, long nanos, long rows) {
			Entry e = entry(op);
			e.add(nanos);
			e.rows += rows;
		}

		void failed(Operation op, boolean timedOut, String message) {
			Entry e = entry(op);
			if (e.firstError == null) {
				e.firstError = message;
			}
			if (timedOut) {
				e.timeouts++;
			} else {
				e.errors++;
			}
			failures++;
		}

		private Entry entry(Operation op) {
			return entries.computeIfAbsent(op.query(), q -> new Entry(op.kind()));
		}

		static final class Entry {
			final Operation.Kind kind;
			long[] nanos = new long[64];
			int ok;
			long timeouts;
			long errors;
			long rows;
			String firstError;

			Entry(Operation.Kind kind) {
				this.kind = kind;
			}

			void add(long n) {
				if (ok == nanos.length) {
					nanos = Arrays.copyOf(nanos, ok * 2);
				}
				nanos[ok++] = n;
			}

			Entry copy() {
				Entry e = new Entry(kind);
				return e.merge(this);
			}

			Entry merge(Entry other) {
				for (int i = 0; i < other.ok; i++) {
					add(other.nanos[i]);
				}
				timeouts += other.timeouts;
				errors += other.errors;
				rows += other.rows;
				if (firstError == null) {
					firstError = other.firstError;
				}
				return this;
			}

			OperationStats toStats(String query, long wallNanos) {
				long[] sorted = Arrays.copyOf(nanos, ok);
				Arrays.sort(sorted);
				long count = ok + timeouts + errors;
				double mean = ok == 0 ? Double.NaN : Arrays.stream(sorted).average().orElse(0) / 1e6;
				return new OperationStats(query, kind.name(), count, ok, timeouts, errors, rows, mean,
						millis(sorted, 0.0), percentile(sorted, 0.50), percentile(sorted, 0.95),
						percentile(sorted, 0.99), millis(sorted, 1.0), count / (wallNanos / 1e9), firstError);
			}

			private static double millis(long[] sorted, double position) {
				if (sorted.length == 0) {
					return Double.NaN;
				}
				return sorted[position == 0.0 ? 0 : sorted.length - 1] / 1e6;
			}

			/** Nearest-rank percentile. */
			private static double percentile(long[] sorted, double p) {
				if (sorted.length == 0) {
					return Double.NaN;
				}
				int rank = (int) Math.ceil(p * sorted.length);
				return sorted[Math.max(0, rank - 1)] / 1e6;
			}
		}
	}
}
