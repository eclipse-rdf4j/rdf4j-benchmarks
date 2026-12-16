/*
 * Copyright (c) 2026 Eclipse RDF4J contributors.
 * SPDX-License-Identifier: BSD-3-Clause
 * AI Disclosure: This file was largely generated with Claude Code (Claude Opus 5.5).
 */
package org.eclipse.rdf4j.benchmarks.core.workload;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.GZIPInputStream;

import org.eclipse.rdf4j.rio.RDFFormat;
import org.eclipse.rdf4j.rio.RDFHandler;
import org.eclipse.rdf4j.rio.RDFParser;
import org.eclipse.rdf4j.rio.Rio;

/** A dataset read from a local RDF file, optionally gzip-compressed. The format is taken from the file name. */
public final class FileDataset implements Dataset {

	private static final String BASE_URI = "urn:rdf4j-benchmarks:base:";

	private final String id;
	private final Path file;
	private final String fingerprint;
	private final RDFFormat format;

	public FileDataset(String id, Path file, String fingerprint) {
		this.id = id;
		this.file = file;
		this.fingerprint = fingerprint;
		String name = file.getFileName().toString();
		String formatName = name.endsWith(".gz") ? name.substring(0, name.length() - 3) : name;
		this.format = Rio.getParserFormatForFileName(formatName)
				.orElseThrow(() -> new IllegalArgumentException("Unknown RDF format for file " + file));
	}

	/** A file dataset whose fingerprint is the SHA-256 checksum of the file. */
	public static FileDataset ofLocalFile(String id, Path file) throws IOException {
		return new FileDataset(id, file, "sha256:" + Checksums.sha256(file));
	}

	@Override
	public String id() {
		return id;
	}

	@Override
	public String fingerprint() {
		return fingerprint;
	}

	public Path file() {
		return file;
	}

	@Override
	public void stream(RDFHandler handler) throws IOException {
		try (InputStream in = open()) {
			RDFParser parser = Rio.createParser(format);
			parser.setRDFHandler(handler);
			parser.parse(in, BASE_URI);
		}
	}

	private InputStream open() throws IOException {
		InputStream in = new BufferedInputStream(Files.newInputStream(file), 1 << 16);
		if (file.getFileName().toString().endsWith(".gz")) {
			return new GZIPInputStream(in, 1 << 16);
		}
		return in;
	}

	@Override
	public String toString() {
		return id + " (" + file + ")";
	}
}
