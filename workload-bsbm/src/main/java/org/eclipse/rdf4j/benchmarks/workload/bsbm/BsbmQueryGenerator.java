/*
 * Copyright (c) 2026 Eclipse RDF4J contributors.
 * SPDX-License-Identifier: BSD-3-Clause
 * AI Disclosure: This file was largely generated with Claude Code (Claude Opus 5.5).
 */
package org.eclipse.rdf4j.benchmarks.workload.bsbm;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.eclipse.rdf4j.model.IRI;

/**
 * Instantiates BSBM Explore query templates by replacing their {@code %Placeholder%}s with values drawn from a
 * seeded random stream, following the rules of the original BSBM test driver:
 * <ul>
 * <li>{@code %ProductType%}: a leaf product type, uniformly;</li>
 * <li>{@code %ProductFeatureN%}: distinct features of that type. The original driver draws from the features the
 * generator assigned to the type and its ancestors; here the pool is the features that occur on products of the
 * type, so that the pool can be derived from the data;</li>
 * <li>{@code %x%}, {@code %y%}: integers from 1 to 500, uniformly;</li>
 * <li>{@code %ProductXYZ%}, {@code %OfferXYZ%}, {@code %ReviewXYZ%}: a product, offer or review, uniformly;</li>
 * <li>{@code %currentDate%}: the generator's fixed date, {@code "2008-06-20T00:00:00"^^xsd:dateTime};</li>
 * <li>{@code %word1%}: a word from a product label, uniformly.</li>
 * </ul>
 * The random stream is {@link java.util.Random}, so drawn values differ from those of the original driver for the
 * same seed; they are stable across runs and stores.
 */
final class BsbmQueryGenerator {

	static final String CURRENT_DATE = "\"2008-06-20T00:00:00\"^^<http://www.w3.org/2001/XMLSchema#dateTime>";
	static final int MAX_NUMERIC = 500;

	private static final Pattern PLACEHOLDER = Pattern.compile("%([A-Za-z0-9]+)%");

	private final BsbmDataIndex index;
	private final Random random;

	BsbmQueryGenerator(BsbmDataIndex index, long seed) {
		this.index = index;
		this.random = new Random(seed);
	}

	String instantiate(String template) {
		List<String> names = new ArrayList<>();
		Matcher m = PLACEHOLDER.matcher(template);
		while (m.find()) {
			if (!names.contains(m.group(1))) {
				names.add(m.group(1));
			}
		}
		Map<String, String> values = new LinkedHashMap<>();
		long featureCount = names.stream().filter(n -> n.startsWith("ProductFeature")).count();
		IRI productType = null;
		if (names.contains("ProductType")) {
			productType = pickProductType((int) featureCount);
			values.put("ProductType", "<" + productType + ">");
		}
		for (String name : names) {
			switch (name) {
			case "ProductType" -> {
			}
			case "x", "y" -> values.put(name, Integer.toString(1 + random.nextInt(MAX_NUMERIC)));
			case "ProductXYZ" -> values.put(name, "<" + pick(index.products) + ">");
			case "OfferXYZ" -> values.put(name, "<" + pick(index.offers) + ">");
			case "ReviewXYZ" -> values.put(name, "<" + pick(index.reviews) + ">");
			case "currentDate" -> values.put(name, CURRENT_DATE);
			case "word1" -> values.put(name, pick(index.words));
			default -> {
				if (!name.startsWith("ProductFeature")) {
					throw new IllegalArgumentException("Unknown BSBM placeholder %" + name + "%");
				}
			}
			}
		}
		if (featureCount > 0) {
			if (productType == null) {
				throw new IllegalArgumentException("Template uses product features without %ProductType%");
			}
			List<IRI> pool = new ArrayList<>(index.featuresByLeafType.get(productType));
			for (String name : names) {
				if (name.startsWith("ProductFeature")) {
					values.put(name, "<" + pool.remove(random.nextInt(pool.size())) + ">");
				}
			}
		}
		StringBuilder sb = new StringBuilder();
		Matcher r = PLACEHOLDER.matcher(template);
		while (r.find()) {
			r.appendReplacement(sb, Matcher.quoteReplacement(values.get(r.group(1))));
		}
		r.appendTail(sb);
		return sb.toString();
	}

	private IRI pickProductType(int featuresNeeded) {
		for (int attempt = 0; attempt < 1000; attempt++) {
			IRI type = pick(index.leafTypes);
			if (index.featuresByLeafType.get(type).size() >= featuresNeeded) {
				return type;
			}
		}
		throw new IllegalStateException("No leaf product type with at least " + featuresNeeded + " features");
	}

	private <T> T pick(List<T> list) {
		return list.get(random.nextInt(list.size()));
	}
}
