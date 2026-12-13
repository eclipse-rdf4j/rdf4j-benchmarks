/*
 * Copyright (c) 2026 Eclipse RDF4J contributors.
 * SPDX-License-Identifier: BSD-3-Clause
 * AI Disclosure: This file was largely generated with Claude Code (Claude Opus 5.5).
 */
package org.eclipse.rdf4j.benchmarks.core.spec;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/** Typed access to spec options that reports unknown keys. */
public final class Options {

	private final String owner;
	private final Map<String, String> values;
	private final Set<String> used = new HashSet<>();

	public Options(String owner, Map<String, String> values) {
		this.owner = owner;
		this.values = values;
	}

	public String string(String key, String defaultValue) {
		used.add(key);
		return values.getOrDefault(key, defaultValue);
	}

	public int integer(String key, int defaultValue) {
		String v = string(key, null);
		return v == null ? defaultValue : Integer.parseInt(v.trim());
	}

	public long longValue(String key, long defaultValue) {
		String v = string(key, null);
		return v == null ? defaultValue : Long.parseLong(v.trim());
	}

	/** Fails if an option was given that none of the accessors asked for. */
	public void rejectUnknown() {
		Set<String> unknown = new TreeSet<>(values.keySet());
		unknown.removeAll(used);
		if (!unknown.isEmpty()) {
			throw new IllegalArgumentException(owner + ": unknown option(s) " + unknown + "; supported: "
					+ new TreeSet<>(used));
		}
	}
}
