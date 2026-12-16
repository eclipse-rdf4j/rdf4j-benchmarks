/*
 * Copyright (c) 2026 Eclipse RDF4J contributors.
 * SPDX-License-Identifier: BSD-3-Clause
 * AI Disclosure: This file was largely generated with Claude Code (Claude Opus 5.5).
 */
package org.eclipse.rdf4j.benchmarks.core.target;

import java.util.Map;
import java.util.ServiceLoader;
import java.util.TreeMap;

import org.eclipse.rdf4j.benchmarks.core.spec.Spec;

/** Registry of target providers. */
public final class Targets {

	private Targets() {
	}

	public static Map<String, TargetProvider> providers() {
		Map<String, TargetProvider> map = new TreeMap<>();
		for (TargetProvider p : ServiceLoader.load(TargetProvider.class)) {
			if (map.put(p.name(), p) != null) {
				throw new IllegalStateException("Duplicate target provider " + p.name());
			}
		}
		return map;
	}

	public static BenchmarkTarget create(String specText) {
		Spec spec = Spec.parse(specText);
		if (spec.variant() != null) {
			throw new IllegalArgumentException("Target specs have no variant: " + specText);
		}
		TargetProvider provider = providers().get(spec.name());
		if (provider == null) {
			throw new IllegalArgumentException("Unknown target '" + spec.name() + "'; available: "
					+ providers().keySet());
		}
		return provider.create(spec.canonical(), spec.options());
	}
}
