/*
 * Copyright (c) 2026 Eclipse RDF4J contributors.
 * SPDX-License-Identifier: BSD-3-Clause
 * AI Disclosure: This file was largely generated with Claude Code (Claude Opus 5.5).
 */
package org.eclipse.rdf4j.benchmarks.workload.bsbm;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A BSBM query template with the parameter type of each placeholder, as given by the template's
 * {@code query<N>desc.txt} (lines {@code QueryType=Select} and {@code <placeholder>=<parameter type>}).
 *
 * @param useCase    resource directory: {@code explore}, {@code bi} or {@code update}
 * @param number     template number within the use case
 * @param queryType  {@code Select}, {@code Construct}, {@code Describe} or {@code Update}
 * @param paramTypes parameter type by placeholder name, e.g. {@code ProductType -> ProductTypeURI}
 */
record BsbmTemplate(String useCase, int number, String text, String queryType, Map<String, String> paramTypes) {

	boolean isUpdate() {
		return queryType.equalsIgnoreCase("Update");
	}

	static BsbmTemplate load(String useCase, int number) {
		String text = resource(useCase + "/query" + number + ".txt");
		String queryType = "Select";
		Map<String, String> types = new LinkedHashMap<>();
		for (String line : resource(useCase + "/query" + number + "desc.txt").split("\n")) {
			String l = line.trim();
			int eq = l.indexOf('=');
			if (l.isEmpty() || eq < 0) {
				continue;
			}
			String key = l.substring(0, eq).trim();
			String value = l.substring(eq + 1).trim();
			if (key.equals("QueryType")) {
				queryType = value;
			} else {
				types.put(key, value);
			}
		}
		return new BsbmTemplate(useCase, number, text, queryType, Map.copyOf(types));
	}

	/** The template numbers of one query mix of the use case, in order. */
	static List<Integer> mix(String useCase) {
		return Arrays.stream(resource(useCase + "/querymix.txt").trim().split("\\s+"))
				.map(Integer::valueOf)
				.toList();
	}

	static String resource(String name) {
		try (InputStream in = BsbmTemplate.class.getResourceAsStream(name)) {
			if (in == null) {
				throw new IllegalStateException("Missing resource " + name);
			}
			return new String(in.readAllBytes(), StandardCharsets.UTF_8);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}
}
