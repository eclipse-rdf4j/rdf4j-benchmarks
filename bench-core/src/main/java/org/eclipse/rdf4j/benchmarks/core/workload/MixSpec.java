/*
 * Copyright (c) 2026 Eclipse RDF4J contributors.
 * SPDX-License-Identifier: BSD-3-Clause
 * AI Disclosure: This file was largely generated with Claude Code (Claude Opus 5.5).
 */
package org.eclipse.rdf4j.benchmarks.core.workload;

import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * A query mix: a sequence of operations that a scenario runner executes repeatedly, possibly from several clients,
 * e.g. the BSBM Explore mix of 25 queries.
 * <p>
 * Every call of {@link #newGenerator()} starts the same deterministic sequence of mixes, so that every target (and
 * every client count) executes the same operations. Clients draw mixes from one shared generator in turn.
 *
 * @param id               id within the workload, e.g. {@code explore}
 * @param name             display name
 * @param operationsPerMix operations in one mix
 * @param modifiesData     whether the mix contains updates; such mixes run on a private copy of the loaded store
 * @param maxMixes         most mixes the generator can produce (e.g. limited by the update data), or 0 if unlimited
 * @param attributes       recorded with every result, e.g. the template sequence
 * @param generators       creates a generator positioned at the first mix
 */
public record MixSpec(String id, String name, int operationsPerMix, boolean modifiesData, long maxMixes,
		Map<String, String> attributes, Supplier<Generator> generators) {

	/** Produces mixes in a fixed order. Not thread-safe: runners synchronize calls. */
	public interface Generator extends AutoCloseable {

		List<Operation> nextMix();

		@Override
		default void close() {
		}
	}

	public MixSpec {
		attributes = Map.copyOf(attributes);
		if (operationsPerMix < 1) {
			throw new IllegalArgumentException("A mix needs at least one operation: " + id);
		}
	}

	public Generator newGenerator() {
		return generators.get();
	}
}
