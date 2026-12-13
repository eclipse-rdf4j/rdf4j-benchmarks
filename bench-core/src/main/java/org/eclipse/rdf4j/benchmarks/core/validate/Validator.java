/*
 * Copyright (c) 2026 Eclipse RDF4J contributors.
 * SPDX-License-Identifier: BSD-3-Clause
 * AI Disclosure: This file was largely generated with Claude Code (Claude Opus 5.5).
 */
package org.eclipse.rdf4j.benchmarks.core.validate;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Consumer;
import java.util.regex.Pattern;

import org.eclipse.rdf4j.benchmarks.core.exec.ResultFingerprint;
import org.eclipse.rdf4j.benchmarks.core.result.ValidationRecord;
import org.eclipse.rdf4j.benchmarks.core.result.ValidationRecord.Status;
import org.eclipse.rdf4j.benchmarks.core.workload.Expectation;
import org.eclipse.rdf4j.benchmarks.core.workload.QuerySpec;
import org.eclipse.rdf4j.query.QueryInterruptedException;
import org.eclipse.rdf4j.repository.Repository;
import org.eclipse.rdf4j.repository.RepositoryConnection;

/**
 * Checks query results before anything is measured: each target's result must meet the query's declared expectation
 * and must equal the result of the reference target (the first target given).
 */
public final class Validator {

	private static final Pattern LIMIT_OR_OFFSET = Pattern.compile("(?is).*\\b(LIMIT|OFFSET)\\s+\\d+.*");

	/** The result of running one query once on one target. */
	public record Outcome(ResultFingerprint fingerprint, String error, boolean timedOut, long millis) {
	}

	private Validator() {
	}

	/** Runs every query once on the repository, without a timeout, and fingerprints the results. */
	public static Map<String, Outcome> run(Repository repository, List<QuerySpec> queries) {
		return run(repository, queries, 0, message -> {
		});
	}

	/**
	 * Runs every query once on the repository and fingerprints the results.
	 *
	 * @param timeoutSeconds per query text; enforced through RDF4J's maximum execution time and, as a backstop, by
	 *                       abandoning the evaluating thread. 0 for no timeout.
	 * @param progress       receives one line per query
	 */
	public static Map<String, Outcome> run(Repository repository, List<QuerySpec> queries, int timeoutSeconds,
			Consumer<String> progress) {
		Map<String, Outcome> outcomes = new LinkedHashMap<>();
		for (QuerySpec q : queries) {
			long start = System.nanoTime();
			Callable<ResultFingerprint> task = () -> {
				try (RepositoryConnection connection = repository.getConnection()) {
					return ResultFingerprint.compute(connection, q.texts(), timeoutSeconds);
				}
			};
			Outcome outcome;
			try {
				ResultFingerprint fp;
				if (timeoutSeconds <= 0) {
					fp = task.call();
				} else {
					FutureTask<ResultFingerprint> future = new FutureTask<>(task);
					Thread worker = new Thread(future, "rdf4j-benchmarks-validate-" + q.id());
					worker.setDaemon(true);
					worker.start();
					long budget = (long) timeoutSeconds * q.texts().size() + 30;
					try {
						fp = future.get(budget, TimeUnit.SECONDS);
					} catch (TimeoutException e) {
						future.cancel(true);
						throw new QueryInterruptedException("query did not stop within " + budget
								+ " s; its evaluation thread was abandoned");
					} catch (ExecutionException e) {
						throw e.getCause() instanceof Exception ex ? ex : new RuntimeException(e.getCause());
					}
				}
				outcome = new Outcome(fp, null, false, millisSince(start));
			} catch (QueryInterruptedException e) {
				outcome = new Outcome(null, "timeout after " + timeoutSeconds + " s per query text: "
						+ e.getMessage(), true, millisSince(start));
			} catch (Exception e) {
				long millis = millisSince(start);
				// a query that is stopped by the time limit sometimes fails with a different exception
				boolean timedOut = timeoutSeconds > 0 && millis >= timeoutSeconds * 1000L;
				outcome = new Outcome(null, (timedOut ? "timeout after " + timeoutSeconds + " s per query text: " : "")
						+ e, timedOut, millis);
			}
			outcomes.put(q.id(), outcome);
			progress.accept(String.format("%-40s %8d ms  %s", q.id(), outcome.millis(),
					outcome.fingerprint() != null ? outcome.fingerprint().rows() + " rows"
							: outcome.timedOut() ? "TIMEOUT" : "ERROR " + outcome.error()));
		}
		return outcomes;
	}

	private static long millisSince(long start) {
		return (System.nanoTime() - start) / 1_000_000;
	}

	/**
	 * @param outcomesByTarget outcomes per target, in order; the first target is the reference
	 */
	public static List<ValidationRecord> check(String workloadId, List<QuerySpec> queries,
			Map<String, Map<String, Outcome>> outcomesByTarget) {
		List<ValidationRecord> records = new ArrayList<>();
		if (outcomesByTarget.isEmpty()) {
			return records;
		}
		String reference = outcomesByTarget.keySet().iterator().next();
		for (QuerySpec q : queries) {
			Outcome ref = outcomesByTarget.get(reference).get(q.id());
			for (Map.Entry<String, Map<String, Outcome>> entry : outcomesByTarget.entrySet()) {
				String target = entry.getKey();
				Outcome outcome = entry.getValue().get(q.id());
				records.add(evaluate(workloadId, q, target, outcome, target.equals(reference) ? null : reference,
						ref));
			}
		}
		return records;
	}

	private static ValidationRecord evaluate(String workloadId, QuerySpec q, String target, Outcome outcome,
			String reference, Outcome ref) {
		if (outcome == null) {
			return new ValidationRecord(target, workloadId, q.id(), Status.ERROR, "not executed", reference, -1, 0);
		}
		if (outcome.error() != null) {
			return new ValidationRecord(target, workloadId, q.id(), outcome.timedOut() ? Status.TIMEOUT : Status.ERROR,
					outcome.error(), reference, -1, outcome.millis());
		}
		ResultFingerprint fp = outcome.fingerprint();
		Expectation exp = q.expectation();
		List<String> problems = new ArrayList<>();
		if (exp.rows() != null && exp.rows() != fp.rows()) {
			problems.add("expected " + exp.rows() + " rows but got " + fp.rows());
		}
		if (exp.countValue() != null && !Objects.equals(exp.countValue(), fp.countValue())) {
			problems.add("expected ?count = " + exp.countValue() + " but got " + fp.countValue());
		}
		if (!problems.isEmpty()) {
			return new ValidationRecord(target, workloadId, q.id(), Status.EXPECTATION_FAILED,
					String.join("; ", problems), reference, fp.rows(), outcome.millis());
		}
		if (reference != null) {
			if (ref == null || ref.fingerprint() == null) {
				return new ValidationRecord(target, workloadId, q.id(), Status.OK,
						"reference target failed; compared with expectation only", reference, fp.rows(),
						outcome.millis());
			}
			ResultFingerprint rf = ref.fingerprint();
			if (rf.rows() != fp.rows()) {
				return new ValidationRecord(target, workloadId, q.id(), Status.MISMATCH,
						"reference " + reference + " returned " + rf.rows() + " rows, this target " + fp.rows(),
						reference, fp.rows(), outcome.millis());
			}
			if (!rf.unorderedHash().equals(fp.unorderedHash())) {
				boolean limited = q.texts().stream().anyMatch(t -> LIMIT_OR_OFFSET.matcher(t).matches());
				return new ValidationRecord(target, workloadId, q.id(),
						limited ? Status.DIFFERS_UNDER_LIMIT : Status.MISMATCH,
						"same row count, different rows than reference " + reference
								+ (limited ? " (query uses LIMIT/OFFSET; ties may select different rows)" : ""),
						reference, fp.rows(), outcome.millis());
			}
		}
		return new ValidationRecord(target, workloadId, q.id(), Status.OK, null, reference, fp.rows(),
				outcome.millis());
	}
}
