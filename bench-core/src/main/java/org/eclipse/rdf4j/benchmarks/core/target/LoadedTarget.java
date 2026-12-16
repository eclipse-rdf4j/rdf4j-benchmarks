/*
 * Copyright (c) 2026 Eclipse RDF4J contributors.
 * SPDX-License-Identifier: BSD-3-Clause
 * AI Disclosure: This file was largely generated with Claude Code (Claude Opus 5.5).
 */
package org.eclipse.rdf4j.benchmarks.core.target;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Comparator;
import java.util.stream.Stream;

import org.eclipse.rdf4j.benchmarks.core.Versions;
import org.eclipse.rdf4j.benchmarks.core.workload.Checksums;
import org.eclipse.rdf4j.benchmarks.core.workload.Dataset;

/**
 * A target with a dataset loaded, ready for queries.
 * <p>
 * If a store cache directory is configured (system property {@code rdf4j.benchmarks.storeCache}) and the target is
 * persistent, the loaded store is kept there and reused by later runs with the same target configuration, dataset
 * fingerprint and RDF4J version. Queries must not modify the data. When testing changes to a store's file format with
 * the same SNAPSHOT version, clear the cache.
 */
public final class LoadedTarget implements AutoCloseable {

	public static final String STORE_CACHE_PROPERTY = "rdf4j.benchmarks.storeCache";
	private static final String COMPLETE_MARKER = ".rdf4j-benchmarks-complete";

	private final BenchmarkTarget target;
	private final Path workDir;
	private final boolean deleteOnClose;
	private final LoadStats loadStats;

	private LoadedTarget(BenchmarkTarget target, Path workDir, boolean deleteOnClose, LoadStats loadStats) {
		this.target = target;
		this.workDir = workDir;
		this.deleteOnClose = deleteOnClose;
		this.loadStats = loadStats;
	}

	public static LoadedTarget open(String targetSpec, Dataset dataset) {
		String cache = System.getProperty(STORE_CACHE_PROPERTY);
		return open(targetSpec, dataset, cache == null || cache.isBlank() ? null : Path.of(cache));
	}

	public static LoadedTarget open(String targetSpec, Dataset dataset, Path storeCache) {
		BenchmarkTarget target = Targets.create(targetSpec);
		try {
			if (storeCache != null && target.isPersistent()) {
				String key = Checksums.sha256(target.id() + "|" + dataset.fingerprint() + "|"
						+ Versions.rdf4jVersion()).substring(0, 16);
				String safeName = (target.id() + "-" + dataset.id()).replaceAll("[^A-Za-z0-9._-]", "_");
				Path dir = storeCache.resolve(safeName + "-" + key);
				if (Files.exists(dir.resolve(COMPLETE_MARKER))) {
					try {
						target.prepare(dir);
						target.awaitReady();
						return new LoadedTarget(target, dir, false, null);
					} catch (RuntimeException e) {
						System.err.println("[rdf4j-benchmarks] Cannot reopen cached store " + dir + " (" + e
								+ "); loading it again");
						target.close();
						target = Targets.create(targetSpec);
					}
				}
				deleteRecursively(dir);
				Files.createDirectories(dir);
				target.prepare(dir);
				LoadStats stats = withSize(target.load(dataset), dir);
				target.awaitReady();
				Files.writeString(dir.resolve(COMPLETE_MARKER),
						target.id() + "\n" + dataset.fingerprint() + "\n" + Versions.rdf4jVersion() + "\n");
				return new LoadedTarget(target, dir, false, stats);
			}
			Path dir = Files.createTempDirectory("rdf4j-benchmarks-");
			target.prepare(dir);
			LoadStats stats = target.load(dataset);
			if (target.isPersistent()) {
				stats = withSize(stats, dir);
			}
			target.awaitReady();
			return new LoadedTarget(target, dir, true, stats);
		} catch (IOException e) {
			target.close();
			throw new UncheckedIOException(e);
		} catch (RuntimeException | Error e) {
			target.close();
			throw e;
		}
	}

	/**
	 * Opens a private, writable copy of the loaded store, for workloads that modify data. With a store cache, the
	 * cached store is loaded (or reused) and its files are copied into a temporary directory, which is deleted on
	 * {@link #close()}; otherwise the data is loaded into a fresh temporary store. {@link #loadStats()} is that of the
	 * underlying load, or {@code null} if the cached store was reused.
	 */
	public static LoadedTarget openCopy(String targetSpec, Dataset dataset) {
		String cache = System.getProperty(STORE_CACHE_PROPERTY);
		Path storeCache = cache == null || cache.isBlank() ? null : Path.of(cache);
		boolean persistent;
		try (BenchmarkTarget probe = Targets.create(targetSpec)) {
			persistent = probe.isPersistent();
		}
		if (storeCache == null || !persistent) {
			return open(targetSpec, dataset, null);
		}
		Path source;
		LoadStats stats;
		try (LoadedTarget cached = open(targetSpec, dataset, storeCache)) {
			source = cached.workDir;
			stats = cached.loadStats;
		}
		BenchmarkTarget target = Targets.create(targetSpec);
		Path dir = null;
		try {
			dir = Files.createTempDirectory("rdf4j-benchmarks-copy-");
			copyRecursively(source, dir);
			Files.deleteIfExists(dir.resolve(COMPLETE_MARKER));
		} catch (IOException e) {
			target.close();
			deleteQuietly(dir);
			throw new UncheckedIOException(e);
		}
		try {
			target.prepare(dir);
			target.awaitReady();
			return new LoadedTarget(target, dir, true, stats);
		} catch (RuntimeException e) {
			// e.g. a store that cannot reopen its own files; fall back to loading a fresh copy
			System.err.println("[rdf4j-benchmarks] Cannot open a copy of cached store " + source + " (" + e
					+ "); loading the data into a fresh store");
			target.close();
			deleteQuietly(dir);
			return open(targetSpec, dataset, null);
		} catch (Error e) {
			target.close();
			deleteQuietly(dir);
			throw e;
		}
	}

	private static void copyRecursively(Path source, Path target) throws IOException {
		try (Stream<Path> files = Files.walk(source)) {
			for (Path p : files.toList()) {
				Path dest = target.resolve(source.relativize(p).toString());
				if (Files.isDirectory(p)) {
					Files.createDirectories(dest);
				} else {
					Files.copy(p, dest, StandardCopyOption.REPLACE_EXISTING);
				}
			}
		}
	}

	private static void deleteQuietly(Path dir) {
		if (dir != null) {
			try {
				deleteRecursively(dir);
			} catch (IOException e) {
				System.err.println("[rdf4j-benchmarks] Could not delete " + dir + ": " + e);
			}
		}
	}

	/** The directory holding the store's files. */
	public Path workDir() {
		return workDir;
	}

	public BenchmarkTarget target() {
		return target;
	}

	/** Load statistics, or {@code null} if a cached store was reused. */
	public LoadStats loadStats() {
		return loadStats;
	}

	public boolean reused() {
		return loadStats == null;
	}

	@Override
	public void close() {
		try {
			target.close();
		} finally {
			if (deleteOnClose) {
				try {
					deleteRecursively(workDir);
				} catch (IOException e) {
					System.err.println("[rdf4j-benchmarks] Could not delete " + workDir + ": " + e);
				}
			}
		}
	}

	static LoadStats withSize(LoadStats stats, Path dir) throws IOException {
		return new LoadStats(stats.statements(), stats.loadNanos(), stats.commitNanos(), sizeOf(dir));
	}

	public static long sizeOf(Path dir) throws IOException {
		try (Stream<Path> files = Files.walk(dir)) {
			return files.filter(Files::isRegularFile).mapToLong(p -> {
				try {
					return Files.size(p);
				} catch (IOException e) {
					return 0;
				}
			}).sum();
		}
	}

	public static void deleteRecursively(Path dir) throws IOException {
		if (!Files.exists(dir)) {
			return;
		}
		try (Stream<Path> files = Files.walk(dir)) {
			for (Path p : files.sorted(Comparator.reverseOrder()).toList()) {
				Files.deleteIfExists(p);
			}
		}
	}
}
