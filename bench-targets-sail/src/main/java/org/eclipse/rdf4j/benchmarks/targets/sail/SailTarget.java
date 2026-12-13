/*
 * Copyright (c) 2026 Eclipse RDF4J contributors.
 * SPDX-License-Identifier: BSD-3-Clause
 * AI Disclosure: This file was largely generated with Claude Code (Claude Opus 5.5).
 */
package org.eclipse.rdf4j.benchmarks.targets.sail;

import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;

import org.eclipse.rdf4j.benchmarks.core.target.BenchmarkTarget;
import org.eclipse.rdf4j.benchmarks.core.target.LoadStats;
import org.eclipse.rdf4j.benchmarks.core.target.RepositoryLoader;
import org.eclipse.rdf4j.benchmarks.core.workload.Dataset;
import org.eclipse.rdf4j.repository.Repository;
import org.eclipse.rdf4j.repository.sail.SailRepository;
import org.eclipse.rdf4j.sail.Sail;

/** An in-process Sail wrapped in a {@link SailRepository}. */
abstract class SailTarget implements BenchmarkTarget {

	private final String id;
	protected final Map<String, String> options;
	private SailRepository repository;
	private Map<String, String> effectiveConfig = Map.of();

	SailTarget(String id, Map<String, String> options) {
		this.id = id;
		this.options = Map.copyOf(options);
	}

	/** Creates the configured, uninitialized Sail. */
	protected abstract Sail createSail(Path workDir);

	/** The object whose properties describe the effective configuration (the Sail or its config). */
	protected abstract Object configBean(Sail sail);

	@Override
	public String id() {
		return id;
	}

	@Override
	public Map<String, String> config() {
		return effectiveConfig;
	}

	@Override
	public void prepare(Path workDir) {
		if (repository != null) {
			throw new IllegalStateException("Target " + id + " already prepared");
		}
		Sail sail = createSail(workDir);
		repository = new SailRepository(sail);
		repository.init();
		Map<String, String> cfg = new TreeMap<>(BeanOptions.describe(configBean(sail)));
		cfg.put("sail", sail.getClass().getName());
		effectiveConfig = Map.copyOf(cfg);
	}

	@Override
	public LoadStats load(Dataset dataset) {
		return RepositoryLoader.load(repository(), dataset);
	}

	@Override
	public Repository repository() {
		if (repository == null) {
			throw new IllegalStateException("Target " + id + " not prepared");
		}
		return repository;
	}

	@Override
	public void close() {
		if (repository != null) {
			repository.shutDown();
			repository = null;
		}
	}
}
