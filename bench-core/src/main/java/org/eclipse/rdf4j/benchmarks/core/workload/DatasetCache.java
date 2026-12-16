/*
 * Copyright (c) 2026 Eclipse RDF4J contributors.
 * SPDX-License-Identifier: BSD-3-Clause
 * AI Disclosure: This file was largely generated with Claude Code (Claude Opus 5.5).
 */
package org.eclipse.rdf4j.benchmarks.core.workload;

import java.io.IOException;
import java.io.InputStream;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;

/**
 * Downloads pinned datasets on first use and verifies their checksum.
 * <p>
 * Location: system property {@code rdf4j.benchmarks.cache}, else environment variable
 * {@code RDF4J_BENCHMARKS_CACHE}, else {@code ~/.cache/rdf4j-benchmarks}. Files are stored as
 * {@code datasets/<sha256>/<file name>}. To work offline, set {@code -Drdf4j.benchmarks.dataset.<id>=/path/to/file};
 * that file is verified against the same checksum.
 */
public final class DatasetCache {

	private DatasetCache() {
	}

	public static Path cacheRoot() {
		String configured = System.getProperty("rdf4j.benchmarks.cache");
		if (configured == null || configured.isBlank()) {
			configured = System.getenv("RDF4J_BENCHMARKS_CACHE");
		}
		if (configured != null && !configured.isBlank()) {
			return Path.of(configured);
		}
		return Path.of(System.getProperty("user.home"), ".cache", "rdf4j-benchmarks");
	}

	/** A file dataset for a datasets.lock entry, downloading it if needed. */
	public static FileDataset dataset(String id) {
		DatasetLock.Entry entry = DatasetLock.get(id);
		try {
			return new FileDataset(id, resolve(entry), "sha256:" + entry.sha256());
		} catch (IOException e) {
			throw new IllegalStateException("Cannot obtain dataset " + id + " from " + entry.uri() + ": " + e, e);
		}
	}

	public static Path resolve(DatasetLock.Entry entry) throws IOException {
		String override = System.getProperty("rdf4j.benchmarks.dataset." + entry.id());
		if (override != null && !override.isBlank()) {
			Path file = Path.of(override);
			verify(file, entry);
			return file;
		}
		Path dir = cacheRoot().resolve("datasets").resolve(entry.sha256());
		Path file = dir.resolve(entry.fileName());
		Path verifiedMarker = dir.resolve(".verified");
		if (Files.isRegularFile(file) && Files.exists(verifiedMarker)) {
			return file;
		}
		Files.createDirectories(dir);
		if (!Files.isRegularFile(file)) {
			download(entry, file);
		}
		verify(file, entry);
		Files.writeString(verifiedMarker, entry.uri().toString());
		return file;
	}

	private static void download(DatasetLock.Entry entry, Path target) throws IOException {
		System.err.println("[rdf4j-benchmarks] Downloading dataset " + entry.id() + " from " + entry.uri());
		Path tmp = Files.createTempFile(target.getParent(), entry.fileName(), ".part");
		try {
			if ("file".equals(entry.uri().getScheme())) {
				Files.copy(Path.of(entry.uri()), tmp, StandardCopyOption.REPLACE_EXISTING);
			} else {
				HttpClient client = HttpClient.newBuilder()
						.followRedirects(HttpClient.Redirect.NORMAL)
						.connectTimeout(Duration.ofSeconds(30))
						.build();
				HttpRequest request = HttpRequest.newBuilder(entry.uri()).GET().build();
				HttpResponse<InputStream> response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
				if (response.statusCode() != 200) {
					throw new IOException("HTTP " + response.statusCode() + " for " + entry.uri());
				}
				try (InputStream in = response.body()) {
					Files.copy(in, tmp, StandardCopyOption.REPLACE_EXISTING);
				}
			}
			Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new IOException("Interrupted while downloading " + entry.uri(), e);
		} finally {
			Files.deleteIfExists(tmp);
		}
	}

	private static void verify(Path file, DatasetLock.Entry entry) throws IOException {
		String actual = Checksums.sha256(file);
		if (!actual.equals(entry.sha256())) {
			throw new IOException("Checksum mismatch for dataset " + entry.id() + " (" + file + "): expected "
					+ entry.sha256() + " but was " + actual);
		}
	}
}
