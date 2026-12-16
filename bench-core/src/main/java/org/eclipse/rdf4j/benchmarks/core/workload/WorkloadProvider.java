/*
 * Copyright (c) 2026 Eclipse RDF4J contributors.
 * SPDX-License-Identifier: BSD-3-Clause
 * AI Disclosure: This file was largely generated with Claude Code (Claude Opus 5.5).
 */
package org.eclipse.rdf4j.benchmarks.core.workload;

import java.util.List;

import org.eclipse.rdf4j.benchmarks.core.spec.Options;

/**
 * Contributes workloads of one benchmark suite. Registered via {@link java.util.ServiceLoader}.
 */
public interface WorkloadProvider {

	/** The spec name, e.g. {@code themes} or {@code bsbm-explore}. */
	String name();

	String description();

	/** The variants that can be passed after the colon; the first one is the default. */
	List<String> variants();

	/**
	 * Creates a workload. Implementations must call {@link Options#rejectUnknown()} after reading their options.
	 *
	 * @param id      canonical spec to use as workload id
	 * @param variant a variant from {@link #variants()} (never null)
	 */
	Workload create(String id, String variant, Options options);
}
