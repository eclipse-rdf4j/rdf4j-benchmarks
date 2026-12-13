/*
 * Copyright (c) 2026 Eclipse RDF4J contributors.
 * SPDX-License-Identifier: BSD-3-Clause
 * AI Disclosure: This file was largely generated with Claude Code (Claude Opus 5.5).
 */
package org.eclipse.rdf4j.benchmarks.jmh;

import java.util.List;
import java.util.concurrent.TimeUnit;

import org.eclipse.rdf4j.benchmarks.core.exec.QueryExecution;
import org.eclipse.rdf4j.benchmarks.core.target.LoadedTarget;
import org.eclipse.rdf4j.benchmarks.core.workload.Workload;
import org.eclipse.rdf4j.benchmarks.core.workload.Workloads;
import org.eclipse.rdf4j.repository.RepositoryConnection;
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
import org.openjdk.jmh.infra.Blackhole;

/**
 * Measures one query of one workload on one target. One operation opens a connection and executes all query texts of
 * the query (e.g. all instances of a BSBM template), consuming every result value.
 * <p>
 * The parameters are set by the runner ({@link Main}); the defaults only make the class runnable on its own.
 */
@State(Scope.Benchmark)
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MILLISECONDS)
@Warmup(iterations = 5, time = 2)
@Measurement(iterations = 5, time = 2)
@Fork(1)
public class QueryBenchmark {

	@Param("memory")
	public String target;

	@Param("themes:library")
	public String workload;

	@Param("q0")
	public String query;

	private LoadedTarget loaded;
	private List<String> texts;

	@Setup(Level.Trial)
	public void setUp() {
		Workload w = Workloads.create(workload);
		texts = w.query(query).texts();
		loaded = LoadedTarget.open(target, w.dataset());
	}

	@Benchmark
	public long run(Blackhole blackhole) {
		long rows = 0;
		try (RepositoryConnection connection = loaded.target().repository().getConnection()) {
			for (String text : texts) {
				rows += QueryExecution.execute(connection, text, blackhole::consume);
			}
		}
		return rows;
	}

	@TearDown(Level.Trial)
	public void tearDown() {
		if (loaded != null) {
			loaded.close();
			loaded = null;
		}
	}
}
