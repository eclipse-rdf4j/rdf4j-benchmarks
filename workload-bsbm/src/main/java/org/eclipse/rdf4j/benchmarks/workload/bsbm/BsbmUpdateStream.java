/*
 * Copyright (c) 2026 Eclipse RDF4J contributors.
 * SPDX-License-Identifier: BSD-3-Clause
 * AI Disclosure: This file was largely generated with Claude Code (Claude Opus 5.5).
 */
package org.eclipse.rdf4j.benchmarks.workload.bsbm;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Supplier;

/**
 * Reads the update dataset of the BSBM data generator ({@code -ud}): N-Triples blocks, one per update transaction,
 * separated by lines {@code #__SEP__}. Each {@link #get()} returns the next block.
 */
final class BsbmUpdateStream implements Supplier<String>, AutoCloseable {

	static final String SEPARATOR = "#__SEP__";

	private final Path file;
	private final BufferedReader reader;
	private int transactions;

	BsbmUpdateStream(Path file) {
		this.file = file;
		try {
			this.reader = Files.newBufferedReader(file, StandardCharsets.UTF_8);
		} catch (IOException e) {
			throw new UncheckedIOException("Cannot read BSBM update data " + file, e);
		}
	}

	@Override
	public String get() {
		StringBuilder sb = new StringBuilder();
		boolean any = false;
		try {
			String line;
			while ((line = reader.readLine()) != null) {
				if (line.equals(SEPARATOR)) {
					any = true;
					break;
				}
				if (!line.isBlank()) {
					sb.append(line).append('\n');
					any = true;
				}
			}
		} catch (IOException e) {
			throw new UncheckedIOException("Cannot read BSBM update data " + file, e);
		}
		if (!any || sb.isEmpty()) {
			throw new IllegalStateException("BSBM update data " + file + " has only " + transactions
					+ " transactions; generate more with -tc, or run fewer mixes");
		}
		transactions++;
		return sb.toString();
	}

	/** Counts the non-empty transactions of an update dataset. */
	static long countTransactions(Path file) {
		try (BufferedReader r = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
			long count = 0;
			boolean content = false;
			String line;
			while ((line = r.readLine()) != null) {
				if (line.equals(SEPARATOR)) {
					if (content) {
						count++;
					}
					content = false;
				} else if (!line.isBlank()) {
					content = true;
				}
			}
			return content ? count + 1 : count;
		} catch (IOException e) {
			throw new UncheckedIOException("Cannot read BSBM update data " + file, e);
		}
	}

	@Override
	public void close() {
		try {
			reader.close();
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}
}
