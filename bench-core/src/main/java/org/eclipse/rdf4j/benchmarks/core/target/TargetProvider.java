/*
 * Copyright (c) 2026 Eclipse RDF4J contributors.
 * SPDX-License-Identifier: BSD-3-Clause
 * AI Disclosure: This file was largely generated with Claude Code (Claude Opus 5.5).
 */
package org.eclipse.rdf4j.benchmarks.core.target;

import java.util.Map;

/** Contributes one kind of target. Registered via {@link java.util.ServiceLoader}. */
public interface TargetProvider {

	/** The spec name, e.g. {@code memory}. */
	String name();

	String description();

	/** Creates an unprepared target. Must reject unknown options. */
	BenchmarkTarget create(String id, Map<String, String> options);
}
