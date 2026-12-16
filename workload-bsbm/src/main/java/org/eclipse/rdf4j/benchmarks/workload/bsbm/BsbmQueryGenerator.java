/*
 * Copyright (c) 2026 Eclipse RDF4J contributors.
 * SPDX-License-Identifier: BSD-3-Clause
 * AI Disclosure: This file was largely generated with Claude Code (Claude Opus 5.5).
 */
package org.eclipse.rdf4j.benchmarks.workload.bsbm;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.eclipse.rdf4j.model.IRI;

/**
 * Instantiates BSBM query templates by replacing their {@code %Placeholder%}s with values drawn from a seeded random
 * stream. The parameter type of each placeholder comes from the template's description file; values follow the rules
 * of the original BSBM test driver:
 * <ul>
 * <li>{@code ProductTypeURI}: a leaf product type, uniformly;</li>
 * <li>{@code ProductFeatureURI}: distinct features of that type. The original driver draws from the features the
 * generator assigned to the type and its ancestors; here the pool is the features that occur on products of the
 * type, so that the pool can be derived from the data;</li>
 * <li>{@code ProductPropertyNumericValue}: an integer from 1 to 500, uniformly;</li>
 * <li>{@code ProductURI}, {@code OfferURI}, {@code ReviewURI}, {@code ProducerURI}: uniformly;</li>
 * <li>{@code CurrentDate}: the generator's fixed date, {@code "2008-06-20T00:00:00"^^xsd:dateTime};</li>
 * <li>{@code Dictionary1}: a word from a product label, uniformly;</li>
 * <li>{@code CountryURI}: a country, weighted by how often it occurs as {@code bsbm:country} (the original driver
 * uses the generator's country distribution, which the data follows);</li>
 * <li>{@code ConsecutiveMonth_<n>}: a date drawn once per query, uniformly from 2007-06-20 plus 0 to 309 days, plus
 * {@code 28 × n} days, as {@code yyyy-MM-dd};</li>
 * <li>{@code ProductTypeRangeURI_<min>_<max>[_lvleq]}: a product type from the given levels of the type hierarchy
 * (min: first level, or counted from the deepest if negative; max: last level, 0 for the deepest, or counted back from
 * the deepest if negative). With {@code lvleq}, a level is drawn first, then a type of that level;</li>
 * <li>{@code UpdateTransactionData}: the next transaction of the update dataset.</li>
 * </ul>
 * The random stream is {@link java.util.Random}, so drawn values differ from those of the original driver for the
 * same seed; they are stable across runs and stores.
 */
final class BsbmQueryGenerator {

	static final String CURRENT_DATE = "\"2008-06-20T00:00:00\"^^<http://www.w3.org/2001/XMLSchema#dateTime>";
	static final int MAX_NUMERIC = 500;
	static final LocalDate PUBLISH_DATE_MIN = LocalDate.of(2007, 6, 20);
	static final int PUBLISH_DATE_DAYS = 309;

	private static final Pattern PLACEHOLDER = Pattern.compile("%([A-Za-z0-9_]+)%");

	private final BsbmDataIndex index;
	private final Random random;
	private final Supplier<String> updateData;

	BsbmQueryGenerator(BsbmDataIndex index, long seed) {
		this(index, seed, null);
	}

	/**
	 * @param updateData supplies the next update transaction (N-Triples), or {@code null} if templates need none
	 */
	BsbmQueryGenerator(BsbmDataIndex index, long seed, Supplier<String> updateData) {
		this.index = index;
		this.random = new Random(seed);
		this.updateData = updateData;
	}

	String instantiate(BsbmTemplate template) {
		String text = template.text();
		List<String> names = new ArrayList<>();
		Matcher m = PLACEHOLDER.matcher(text);
		while (m.find()) {
			if (!names.contains(m.group(1))) {
				names.add(m.group(1));
			}
		}
		Map<String, String> types = new LinkedHashMap<>();
		for (String name : names) {
			String type = template.paramTypes().get(name);
			if (type == null) {
				throw new IllegalArgumentException("No parameter type for %" + name + "% in " + template.useCase()
						+ " query " + template.number());
			}
			types.put(name, type);
		}

		Map<String, String> values = new LinkedHashMap<>();
		long featureCount = types.values().stream().filter("ProductFeatureURI"::equals).count();
		IRI productType = null;
		for (String name : names) {
			if (types.get(name).equals("ProductTypeURI")) {
				productType = pickProductType((int) featureCount);
				values.put(name, "<" + productType + ">");
			}
		}
		LocalDate monthBase = null;
		for (String name : names) {
			String type = types.get(name);
			switch (type) {
			case "ProductTypeURI", "ProductFeatureURI" -> {
			}
			case "ProductPropertyNumericValue" -> values.put(name, Integer.toString(1 + random.nextInt(MAX_NUMERIC)));
			case "ProductURI" -> values.put(name, "<" + pick(index.products) + ">");
			case "OfferURI" -> values.put(name, "<" + pick(index.offers) + ">");
			case "ReviewURI" -> values.put(name, "<" + pick(index.reviews) + ">");
			case "ProducerURI" -> values.put(name, "<" + pick(index.producers) + ">");
			case "CurrentDate" -> values.put(name, CURRENT_DATE);
			case "Dictionary1" -> values.put(name, pick(index.words));
			case "CountryURI" -> values.put(name, "<" + pickCountry() + ">");
			case "UpdateTransactionData" -> {
				if (updateData == null) {
					throw new IllegalStateException("Template " + template.useCase() + "/" + template.number()
							+ " needs update data, but none was given");
				}
				values.put(name, updateData.get());
			}
			default -> {
				if (type.startsWith("ConsecutiveMonth_")) {
					if (monthBase == null) {
						monthBase = PUBLISH_DATE_MIN.plusDays(random.nextInt(PUBLISH_DATE_DAYS + 1));
					}
					int month = Integer.parseInt(type.substring("ConsecutiveMonth_".length()));
					values.put(name, monthBase.plusDays(28L * month).toString());
				} else if (type.startsWith("ProductTypeRangeURI_")) {
					values.put(name, "<" + pickProductTypeInRange(type) + ">");
				} else {
					throw new IllegalArgumentException("Unknown BSBM parameter type " + type + " of %" + name + "%");
				}
			}
			}
		}
		if (featureCount > 0) {
			if (productType == null) {
				throw new IllegalArgumentException("Template uses product features without a product type");
			}
			List<IRI> pool = new ArrayList<>(index.featuresByLeafType.get(productType));
			for (String name : names) {
				if (types.get(name).equals("ProductFeatureURI")) {
					values.put(name, "<" + pool.remove(random.nextInt(pool.size())) + ">");
				}
			}
		}
		StringBuilder sb = new StringBuilder();
		Matcher r = PLACEHOLDER.matcher(text);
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

	/** {@code ProductTypeRangeURI_<min>_<max>[_lvleq]}, following the original driver's level arithmetic. */
	private IRI pickProductTypeInRange(String type) {
		String[] parts = type.split("_");
		if (parts.length < 3) {
			throw new IllegalArgumentException("Bad parameter type " + type);
		}
		int deepest = index.typesByLevel.size() - 1;
		int lo = Integer.parseInt(parts[1]);
		int hi = Integer.parseInt(parts[2]);
		int minLevel = lo > 0 ? lo : lo < 0 ? deepest + lo + 1 : 0;
		int maxLevel = hi < 0 ? deepest + hi : hi > 0 ? hi - 1 : deepest;
		if (minLevel < 0 || maxLevel > deepest || minLevel > maxLevel) {
			throw new IllegalStateException("Product type levels " + minLevel + " to " + maxLevel + " of " + type
					+ " do not exist; the dataset has levels 0 to " + deepest);
		}
		if (parts.length > 3 && parts[3].equals("lvleq")) {
			int level = minLevel + random.nextInt(maxLevel - minLevel + 1);
			return pick(index.typesByLevel.get(level));
		}
		List<IRI> pool = new ArrayList<>();
		for (int l = minLevel; l <= maxLevel; l++) {
			pool.addAll(index.typesByLevel.get(l));
		}
		return pick(pool);
	}

	private IRI pickCountry() {
		if (index.countries.isEmpty()) {
			throw new IllegalStateException("The dataset has no bsbm:country values");
		}
		int total = Arrays.stream(index.countryWeights).sum();
		int r = random.nextInt(total);
		for (int i = 0; i < index.countries.size(); i++) {
			r -= index.countryWeights[i];
			if (r < 0) {
				return index.countries.get(i);
			}
		}
		throw new AssertionError();
	}

	private <T> T pick(List<T> list) {
		if (list.isEmpty()) {
			throw new IllegalStateException("The dataset has no values for a BSBM parameter");
		}
		return list.get(random.nextInt(list.size()));
	}
}
