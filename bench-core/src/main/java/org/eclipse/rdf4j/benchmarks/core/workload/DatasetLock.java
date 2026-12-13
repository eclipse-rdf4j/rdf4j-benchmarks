/*
 * Copyright (c) 2026 Eclipse RDF4J contributors.
 * SPDX-License-Identifier: BSD-3-Clause
 * AI Disclosure: This file was largely generated with Claude Code (Claude Opus 5.5).
 */
package org.eclipse.rdf4j.benchmarks.core.workload;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * The pinned external datasets from {@code datasets.lock} at the repository root (bundled into bench-core). Each
 * entry has an id, a SHA-256 checksum and a download URL.
 */
public final class DatasetLock {

	public record Entry(String id, String sha256, URI uri) {

		/** File name from the last URL path segment. */
		public String fileName() {
			String path = uri.getPath();
			return path.substring(path.lastIndexOf('/') + 1);
		}
	}

	private static final String RESOURCE = "/org/eclipse/rdf4j/benchmarks/core/datasets.lock";
	private static volatile Map<String, Entry> entries;

	private DatasetLock() {
	}

	public static Optional<Entry> find(String id) {
		return Optional.ofNullable(all().get(id));
	}

	public static Entry get(String id) {
		return find(id).orElseThrow(
				() -> new IllegalArgumentException("Dataset '" + id + "' is not in datasets.lock; known: "
						+ all().keySet()));
	}

	public static Map<String, Entry> all() {
		Map<String, Entry> result = entries;
		if (result == null) {
			synchronized (DatasetLock.class) {
				result = entries;
				if (result == null) {
					result = entries = Collections.unmodifiableMap(load());
				}
			}
		}
		return result;
	}

	static Map<String, Entry> parse(BufferedReader reader) throws IOException {
		Map<String, Entry> map = new LinkedHashMap<>();
		String line;
		int lineNumber = 0;
		while ((line = reader.readLine()) != null) {
			lineNumber++;
			String trimmed = line.strip();
			if (trimmed.isEmpty() || trimmed.startsWith("#")) {
				continue;
			}
			String[] parts = trimmed.split("\\s+");
			if (parts.length != 3 || !parts[1].matches("[0-9a-f]{64}")) {
				throw new IllegalStateException("datasets.lock line " + lineNumber + ": expected 'id sha256 url'");
			}
			if (map.put(parts[0], new Entry(parts[0], parts[1], URI.create(parts[2]))) != null) {
				throw new IllegalStateException("datasets.lock: duplicate id " + parts[0]);
			}
		}
		return map;
	}

	private static Map<String, Entry> load() {
		try (InputStream in = DatasetLock.class.getResourceAsStream(RESOURCE)) {
			if (in == null) {
				throw new IllegalStateException("Missing resource " + RESOURCE);
			}
			return parse(new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8)));
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}
}
