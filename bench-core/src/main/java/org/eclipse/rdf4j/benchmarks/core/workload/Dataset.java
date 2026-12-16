/*
 * Copyright (c) 2026 Eclipse RDF4J contributors.
 * SPDX-License-Identifier: BSD-3-Clause
 * AI Disclosure: This file was largely generated with Claude Code (Claude Opus 5.5).
 */
package org.eclipse.rdf4j.benchmarks.core.workload;

import java.io.IOException;

import org.eclipse.rdf4j.rio.RDFHandler;

/**
 * An RDF dataset that a workload runs on. Implementations must be deterministic: streaming the same dataset twice
 * produces the same statements, and {@link #fingerprint()} identifies exactly that content.
 */
public interface Dataset {

	/** Short identifier, e.g. {@code bsbm-100} or {@code theme-library}. */
	String id();

	/**
	 * Identifies the content: a SHA-256 checksum for files, or generator name, version and configuration for
	 * generated data. Used for result metadata and to key cached stores.
	 */
	String fingerprint();

	/** Streams all statements to the handler (startRDF/endRDF included). */
	void stream(RDFHandler handler) throws IOException;
}
