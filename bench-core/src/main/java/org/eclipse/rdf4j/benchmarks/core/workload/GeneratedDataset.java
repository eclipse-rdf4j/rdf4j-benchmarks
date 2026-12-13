/*
 * Copyright (c) 2026 Eclipse RDF4J contributors.
 * SPDX-License-Identifier: BSD-3-Clause
 * AI Disclosure: This file was largely generated with Claude Code (Claude Opus 5.5).
 */
package org.eclipse.rdf4j.benchmarks.core.workload;

import java.io.IOException;

import org.eclipse.rdf4j.rio.RDFHandler;

/** A dataset produced by a deterministic generator. */
public final class GeneratedDataset implements Dataset {

	@FunctionalInterface
	public interface Generator {
		void generate(RDFHandler handler) throws IOException;
	}

	private final String id;
	private final String fingerprint;
	private final Generator generator;

	/**
	 * @param fingerprint must change whenever the generated content changes, e.g. {@code themes/LIBRARY/v1}
	 */
	public GeneratedDataset(String id, String fingerprint, Generator generator) {
		this.id = id;
		this.fingerprint = fingerprint;
		this.generator = generator;
	}

	@Override
	public String id() {
		return id;
	}

	@Override
	public String fingerprint() {
		return fingerprint;
	}

	@Override
	public void stream(RDFHandler handler) throws IOException {
		generator.generate(handler);
	}

	@Override
	public String toString() {
		return id + " (generated, " + fingerprint + ")";
	}
}
