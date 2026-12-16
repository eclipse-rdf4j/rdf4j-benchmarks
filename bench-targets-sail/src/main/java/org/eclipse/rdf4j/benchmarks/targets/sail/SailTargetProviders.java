/*
 * Copyright (c) 2026 Eclipse RDF4J contributors.
 * SPDX-License-Identifier: BSD-3-Clause
 * AI Disclosure: This file was largely generated with Claude Code (Claude Opus 5.5).
 */
package org.eclipse.rdf4j.benchmarks.targets.sail;

import java.nio.file.Path;
import java.util.Map;

import org.eclipse.rdf4j.benchmarks.core.target.BenchmarkTarget;
import org.eclipse.rdf4j.benchmarks.core.target.TargetProvider;
import org.eclipse.rdf4j.sail.Sail;
import org.eclipse.rdf4j.sail.lmdb.LmdbStore;
import org.eclipse.rdf4j.sail.lmdb.config.LmdbStoreConfig;
import org.eclipse.rdf4j.sail.memory.MemoryStore;
import org.eclipse.rdf4j.sail.nativerdf.NativeStore;

/**
 * Providers for {@code memory}, {@code native} and {@code lmdb}. Options are store setter names, e.g.
 * {@code native?tripleIndexes=spoc,posc,opsc&forceSync=true} or {@code lmdb?tripleIndexes=spoc,posc}.
 */
public final class SailTargetProviders {

	private SailTargetProviders() {
	}

	public static final class Memory implements TargetProvider {

		@Override
		public String name() {
			return "memory";
		}

		@Override
		public String description() {
			return "MemoryStore (in-memory, not persisted); options: MemoryStore setters";
		}

		@Override
		public BenchmarkTarget create(String id, Map<String, String> options) {
			BeanOptions.apply(new MemoryStore(), options, id); // fail fast on unknown options
			return new SailTarget(id, options) {
				@Override
				protected Sail createSail(Path workDir) {
					MemoryStore store = new MemoryStore();
					BeanOptions.apply(store, options, id);
					return store;
				}

				@Override
				protected Object configBean(Sail sail) {
					return sail;
				}

				@Override
				public boolean isPersistent() {
					return false;
				}
			};
		}
	}

	public static final class Native implements TargetProvider {

		@Override
		public String name() {
			return "native";
		}

		@Override
		public String description() {
			return "NativeStore (on disk); options: NativeStore setters, e.g. tripleIndexes, forceSync";
		}

		@Override
		public BenchmarkTarget create(String id, Map<String, String> options) {
			BeanOptions.apply(new NativeStore(), options, id);
			return new SailTarget(id, options) {
				@Override
				protected Sail createSail(Path workDir) {
					NativeStore store = new NativeStore(workDir.toFile());
					BeanOptions.apply(store, options, id);
					return store;
				}

				@Override
				protected Object configBean(Sail sail) {
					return sail;
				}

				@Override
				public boolean isPersistent() {
					return true;
				}
			};
		}
	}

	public static final class Lmdb implements TargetProvider {

		@Override
		public String name() {
			return "lmdb";
		}

		@Override
		public String description() {
			return "LmdbStore (on disk); options: LmdbStoreConfig setters, e.g. tripleIndexes, forceSync";
		}

		@Override
		public BenchmarkTarget create(String id, Map<String, String> options) {
			BeanOptions.apply(new LmdbStoreConfig(), options, id);
			return new SailTarget(id, options) {
				private LmdbStoreConfig config;

				@Override
				protected Sail createSail(Path workDir) {
					config = new LmdbStoreConfig();
					BeanOptions.apply(config, options, id);
					return new LmdbStore(workDir.toFile(), config);
				}

				@Override
				protected Object configBean(Sail sail) {
					return config;
				}

				@Override
				public boolean isPersistent() {
					return true;
				}
			};
		}
	}
}
