/*
 * Copyright (c) 2026 Eclipse RDF4J contributors.
 * SPDX-License-Identifier: BSD-3-Clause
 * AI Disclosure: This file was largely generated with Claude Code (Claude Opus 5.5).
 */
package org.eclipse.rdf4j.benchmarks.jmh;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

import org.eclipse.rdf4j.benchmarks.core.target.BenchmarkTarget;
import org.eclipse.rdf4j.benchmarks.core.target.LoadedTarget;
import org.eclipse.rdf4j.benchmarks.core.target.Targets;
import org.eclipse.rdf4j.benchmarks.core.workload.MaterializedDataset;
import org.eclipse.rdf4j.benchmarks.core.workload.Workloads;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Level;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Param;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.TearDown;
import org.openjdk.jmh.annotations.Warmup;

/**
 * Measures loading a workload's dataset into an empty store, including the commit. The dataset is held in memory
 * beforehand, so parsing and generating the data are not measured. Each iteration uses a fresh store.
 */
@State(Scope.Benchmark)
@BenchmarkMode(Mode.SingleShotTime)
@OutputTimeUnit(TimeUnit.MILLISECONDS)
@Warmup(iterations = 1)
@Measurement(iterations = 3)
@Fork(1)
public class LoadBenchmark {

	@Param("memory")
	public String target;

	@Param("themes:library")
	public String workload;

	private MaterializedDataset dataset;
	private BenchmarkTarget store;
	private Path dir;

	@Setup(Level.Trial)
	public void setUpTrial() throws IOException {
		dataset = MaterializedDataset.of(Workloads.create(workload).dataset());
	}

	@Setup(Level.Iteration)
	public void setUpIteration() throws IOException {
		dir = Files.createTempDirectory("rdf4j-benchmarks-load-");
		store = Targets.create(target);
		store.prepare(dir);
	}

	@Benchmark
	public long load() {
		return store.load(dataset).statements();
	}

	@TearDown(Level.Iteration)
	public void tearDownIteration() throws IOException {
		if (store != null) {
			store.close();
			store = null;
		}
		LoadedTarget.deleteRecursively(dir);
	}
}
