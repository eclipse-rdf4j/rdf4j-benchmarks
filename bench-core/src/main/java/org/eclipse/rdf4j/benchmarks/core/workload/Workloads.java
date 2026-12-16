/*
 * Copyright (c) 2026 Eclipse RDF4J contributors.
 * SPDX-License-Identifier: BSD-3-Clause
 * AI Disclosure: This file was largely generated with Claude Code (Claude Opus 5.5).
 */
package org.eclipse.rdf4j.benchmarks.core.workload;

import java.util.List;
import java.util.Map;
import java.util.ServiceLoader;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;

import org.eclipse.rdf4j.benchmarks.core.spec.Options;
import org.eclipse.rdf4j.benchmarks.core.spec.Spec;

/** Registry of workload providers; creates (and caches per JVM) workloads from specs. */
public final class Workloads {

	private static final Map<String, Workload> CACHE = new ConcurrentHashMap<>();

	private Workloads() {
	}

	public static Map<String, WorkloadProvider> providers() {
		Map<String, WorkloadProvider> map = new TreeMap<>();
		for (WorkloadProvider p : ServiceLoader.load(WorkloadProvider.class)) {
			if (map.put(p.name(), p) != null) {
				throw new IllegalStateException("Duplicate workload provider " + p.name());
			}
		}
		return map;
	}

	/** Canonical form of a workload spec, with the default variant filled in. */
	public static String canonical(String specText) {
		Spec spec = Spec.parse(specText);
		WorkloadProvider provider = provider(spec.name());
		String variant = spec.variant() != null ? spec.variant() : provider.variants().get(0);
		return new Spec(spec.name(), variant, spec.options()).canonical();
	}

	public static Workload create(String specText) {
		String id = canonical(specText);
		return CACHE.computeIfAbsent(id, Workloads::createUncached);
	}

	private static Workload createUncached(String id) {
		Spec spec = Spec.parse(id);
		WorkloadProvider provider = provider(spec.name());
		List<String> variants = provider.variants();
		if (!variants.contains(spec.variant())) {
			throw new IllegalArgumentException("Workload " + spec.name() + " has no variant '" + spec.variant()
					+ "'; available: " + variants);
		}
		return provider.create(id, spec.variant(), new Options("workload " + id, spec.options()));
	}

	private static WorkloadProvider provider(String name) {
		WorkloadProvider provider = providers().get(name);
		if (provider == null) {
			throw new IllegalArgumentException("Unknown workload '" + name + "'; available: " + providers().keySet());
		}
		return provider;
	}
}
