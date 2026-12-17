/*
 * Copyright (c) 2026 Eclipse RDF4J contributors.
 * SPDX-License-Identifier: BSD-3-Clause
 * AI Disclosure: This file was largely generated with Claude Code (Claude Opus 5.5).
 */
package org.eclipse.rdf4j.benchmarks.scenario;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.eclipse.rdf4j.benchmarks.core.result.LoadRecord;
import org.eclipse.rdf4j.benchmarks.core.target.BenchmarkTarget;
import org.eclipse.rdf4j.benchmarks.core.target.LoadStats;
import org.eclipse.rdf4j.benchmarks.core.target.LoadedTarget;
import org.eclipse.rdf4j.benchmarks.core.target.Targets;
import org.eclipse.rdf4j.benchmarks.core.workload.Dataset;

/**
 * Measures one bulk load into an empty store, never using the store cache: the time to add the statements, to commit,
 * and until the store reports ready ({@link BenchmarkTarget#awaitReady()}). For persistent stores, the store is then
 * closed and reopened, and the time until it is ready again is measured (cold start). If the store cannot be reopened,
 * the reopen time is -1 and the reason is logged.
 */
public final class LoadScenario {

	private LoadScenario() {
	}

	public static LoadRecord run(String targetSpec, String workloadId, Dataset dataset) {
		Path dir;
		try {
			dir = Files.createTempDirectory("rdf4j-benchmarks-load-");
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
		try {
			BenchmarkTarget target = Targets.create(targetSpec);
			LoadStats stats;
			long readyNanos;
			boolean persistent;
			try {
				target.prepare(dir);
				stats = target.load(dataset);
				long begin = System.nanoTime();
				target.awaitReady();
				readyNanos = System.nanoTime() - begin;
				persistent = target.isPersistent();
			} finally {
				target.close();
			}
			long size = persistent ? LoadedTarget.sizeOf(dir) : -1;
			long reopenMillis = -1;
			if (persistent) {
				long begin = System.nanoTime();
				try (BenchmarkTarget reopened = Targets.create(targetSpec)) {
					reopened.prepare(dir);
					reopened.awaitReady();
					reopenMillis = (System.nanoTime() - begin) / 1_000_000;
				} catch (RuntimeException e) {
					System.err.println("[rdf4j-benchmarks] " + targetSpec + " could not reopen the loaded store: " + e);
				}
			}
			return new LoadRecord(target.id(), target.config(), workloadId, dataset.id(), dataset.fingerprint(),
					false, stats.statements(), stats.loadNanos() / 1_000_000, stats.commitNanos() / 1_000_000, size,
					readyNanos / 1_000_000, reopenMillis);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		} finally {
			try {
				LoadedTarget.deleteRecursively(dir);
			} catch (IOException e) {
				System.err.println("[rdf4j-benchmarks] Could not delete " + dir + ": " + e);
			}
		}
	}
}
