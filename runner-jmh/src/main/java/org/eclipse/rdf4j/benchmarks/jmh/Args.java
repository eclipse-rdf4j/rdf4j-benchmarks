/*
 * Copyright (c) 2026 Eclipse RDF4J contributors.
 * SPDX-License-Identifier: BSD-3-Clause
 * AI Disclosure: This file was largely generated with Claude Code (Claude Opus 5.5).
 */
package org.eclipse.rdf4j.benchmarks.jmh;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/** Minimal parser for {@code --key value}, {@code --key=value} and {@code --flag} arguments. */
final class Args {

	private final Map<String, String> values = new LinkedHashMap<>();
	private final List<String> positional = new ArrayList<>();
	private final Set<String> used = new HashSet<>();

	Args(String[] args, Set<String> flags) {
		for (int i = 0; i < args.length; i++) {
			String a = args[i];
			if (a.startsWith("--")) {
				String key = a.substring(2);
				int eq = key.indexOf('=');
				if (eq >= 0) {
					values.put(key.substring(0, eq), key.substring(eq + 1));
				} else if (flags.contains(key)) {
					values.put(key, "true");
				} else {
					if (i + 1 >= args.length) {
						throw new IllegalArgumentException("Missing value for --" + key);
					}
					values.put(key, args[++i]);
				}
			} else {
				positional.add(a);
			}
		}
	}

	String get(String key, String defaultValue) {
		used.add(key);
		return values.getOrDefault(key, defaultValue);
	}

	boolean flag(String key) {
		return Boolean.parseBoolean(get(key, "false"));
	}

	int integer(String key, int defaultValue) {
		String v = get(key, null);
		return v == null ? defaultValue : Integer.parseInt(v);
	}

	/** Comma-separated list. Target and workload specs may contain commas inside options, so ';' also separates. */
	List<String> list(String key) {
		String v = get(key, null);
		if (v == null || v.isBlank()) {
			return List.of();
		}
		return splitSpecs(v);
	}

	List<String> positional() {
		return positional;
	}

	Map<String, String> all() {
		return values;
	}

	void rejectUnknown() {
		Set<String> unknown = new TreeSet<>(values.keySet());
		unknown.removeAll(used);
		if (!unknown.isEmpty()) {
			throw new IllegalArgumentException("Unknown option(s): " + unknown);
		}
	}

	/**
	 * Splits on ';', and on ',' unless the comma is inside the options part of a spec (after '?'), so that
	 * {@code memory,native?tripleIndexes=spoc,posc} gives two specs. Use ';' to separate specs after one with
	 * options.
	 */
	static List<String> splitSpecs(String text) {
		List<String> result = new ArrayList<>();
		for (String group : text.split(";")) {
			StringBuilder current = new StringBuilder();
			boolean inOptions = false;
			for (char c : group.toCharArray()) {
				if (c == ',' && !inOptions) {
					add(result, current);
					current.setLength(0);
					continue;
				}
				if (c == '?') {
					inOptions = true;
				}
				current.append(c);
			}
			add(result, current);
		}
		return result;
	}

	private static void add(List<String> result, StringBuilder current) {
		String s = current.toString().trim();
		if (!s.isEmpty()) {
			result.add(s);
		}
	}

	@Override
	public String toString() {
		return Arrays.toString(values.entrySet().toArray());
	}
}
