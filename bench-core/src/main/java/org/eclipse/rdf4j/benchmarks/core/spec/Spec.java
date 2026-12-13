/*
 * Copyright (c) 2026 Eclipse RDF4J contributors.
 * SPDX-License-Identifier: BSD-3-Clause
 * AI Disclosure: This file was largely generated with Claude Code (Claude Opus 5.5).
 */
package org.eclipse.rdf4j.benchmarks.core.spec;

import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.StringJoiner;
import java.util.TreeMap;

/**
 * A textual reference to a workload or target: {@code name[:variant][?key=value&key=value]}.
 * <p>
 * Examples: {@code themes:library}, {@code bsbm-explore:bsbm-100?instances=20}, {@code lmdb?forceSync=true}.
 */
public record Spec(String name, String variant, Map<String, String> options) {

	public Spec {
		Objects.requireNonNull(name, "name");
		if (name.isBlank()) {
			throw new IllegalArgumentException("Empty name in spec");
		}
		options = Collections.unmodifiableMap(new TreeMap<>(options == null ? Map.of() : options));
	}

	public static Spec parse(String text) {
		Objects.requireNonNull(text, "text");
		String head = text.trim();
		Map<String, String> options = new LinkedHashMap<>();
		int q = head.indexOf('?');
		if (q >= 0) {
			String query = head.substring(q + 1);
			head = head.substring(0, q);
			for (String pair : query.split("&")) {
				if (pair.isEmpty()) {
					continue;
				}
				int eq = pair.indexOf('=');
				String key = eq < 0 ? pair : pair.substring(0, eq);
				String value = eq < 0 ? "true" : pair.substring(eq + 1);
				options.put(decode(key), decode(value));
			}
		}
		String name = head;
		String variant = null;
		int colon = head.indexOf(':');
		if (colon >= 0) {
			name = head.substring(0, colon);
			variant = head.substring(colon + 1);
			if (variant.isEmpty()) {
				variant = null;
			}
		}
		return new Spec(name, variant, options);
	}

	/** Canonical form with sorted options, suitable as a stable identifier. */
	public String canonical() {
		StringBuilder sb = new StringBuilder(name);
		if (variant != null) {
			sb.append(':').append(variant);
		}
		if (!options.isEmpty()) {
			StringJoiner joiner = new StringJoiner("&", "?", "");
			options.forEach((k, v) -> joiner.add(encode(k) + "=" + encode(v)));
			sb.append(joiner);
		}
		return sb.toString();
	}

	@Override
	public String toString() {
		return canonical();
	}

	private static String decode(String s) {
		return URLDecoder.decode(s, StandardCharsets.UTF_8);
	}

	private static String encode(String s) {
		return URLEncoder.encode(s, StandardCharsets.UTF_8).replace("%2C", ",");
	}
}
