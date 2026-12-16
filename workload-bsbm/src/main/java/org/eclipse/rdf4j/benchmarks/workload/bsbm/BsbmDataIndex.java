/*
 * Copyright (c) 2026 Eclipse RDF4J contributors.
 * SPDX-License-Identifier: BSD-3-Clause
 * AI Disclosure: This file was largely generated with Claude Code (Claude Opus 5.5).
 */
package org.eclipse.rdf4j.benchmarks.workload.bsbm;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import org.eclipse.rdf4j.benchmarks.core.workload.Dataset;
import org.eclipse.rdf4j.model.IRI;
import org.eclipse.rdf4j.model.Resource;
import org.eclipse.rdf4j.model.Statement;
import org.eclipse.rdf4j.model.Value;
import org.eclipse.rdf4j.model.vocabulary.RDF;
import org.eclipse.rdf4j.model.vocabulary.RDFS;
import org.eclipse.rdf4j.rio.helpers.AbstractRDFHandler;

/**
 * The parameter pools of the BSBM Explore queries, collected from the dataset itself.
 * <p>
 * The original BSBM test driver reads these pools from the generator's {@code td_data} files. Deriving them from the
 * data instead works for any BSBM dataset, including the pinned ones. All pools are sorted, so that the drawn
 * parameters depend only on the data and the seed.
 */
final class BsbmDataIndex {

	static final String VOCABULARY = "http://www4.wiwiss.fu-berlin.de/bizer/bsbm/v01/vocabulary/";
	static final String INSTANCES = "http://www4.wiwiss.fu-berlin.de/bizer/bsbm/v01/instances/";
	static final String REV = "http://purl.org/stuff/rev#";

	private static final Comparator<IRI> BY_STRING = Comparator.comparing(IRI::stringValue);

	/** Leaf product types that have products, with the features that occur on their products. */
	final Map<IRI, List<IRI>> featuresByLeafType;
	final List<IRI> leafTypes;
	final List<IRI> products;
	final List<IRI> offers;
	final List<IRI> reviews;
	/** Distinct words of product labels. */
	final List<String> words;

	private BsbmDataIndex(Map<IRI, List<IRI>> featuresByLeafType, List<IRI> products, List<IRI> offers,
			List<IRI> reviews, List<String> words) {
		this.featuresByLeafType = featuresByLeafType;
		this.leafTypes = featuresByLeafType.keySet().stream().sorted(BY_STRING).toList();
		this.products = products;
		this.offers = offers;
		this.reviews = reviews;
		this.words = words;
	}

	static BsbmDataIndex build(Dataset dataset) {
		Collector collector = new Collector();
		try {
			dataset.stream(collector);
		} catch (IOException e) {
			throw new UncheckedIOException("Cannot read BSBM dataset " + dataset.id(), e);
		}
		return collector.toIndex(dataset.id());
	}

	private static final class Collector extends AbstractRDFHandler {
		private final IRI productTypeClass = iri("ProductType");
		private final IRI productClass = iri("Product");
		private final IRI offerClass = iri("Offer");
		private final IRI reviewClass = iri("Review");
		/** The class of reviews in data from the bsbmtools 0.2 generator; older BSBM data uses bsbm:Review. */
		private final IRI revReviewClass = org.eclipse.rdf4j.model.util.Values.iri(REV + "Review");
		private final IRI productFeature = iri("productFeature");

		private final Set<IRI> productTypes = new HashSet<>();
		private final Set<Value> superTypes = new HashSet<>();
		private final Set<IRI> products = new HashSet<>();
		private final Set<IRI> offers = new HashSet<>();
		private final Set<IRI> reviews = new HashSet<>();
		private final Map<Resource, List<IRI>> instanceTypes = new HashMap<>();
		private final Map<Resource, List<IRI>> features = new HashMap<>();
		private final Map<Resource, String> labels = new HashMap<>();

		@Override
		public void handleStatement(Statement st) {
			IRI p = st.getPredicate();
			Resource s = st.getSubject();
			Value o = st.getObject();
			if (RDF.TYPE.equals(p) && o instanceof IRI type) {
				if (type.equals(productTypeClass) && s instanceof IRI t) {
					productTypes.add(t);
				} else if (type.equals(productClass) && s instanceof IRI i) {
					products.add(i);
				} else if (type.equals(offerClass) && s instanceof IRI i) {
					offers.add(i);
				} else if ((type.equals(reviewClass) || type.equals(revReviewClass)) && s instanceof IRI i) {
					reviews.add(i);
				} else if (type.stringValue().startsWith(INSTANCES + "ProductType")) {
					instanceTypes.computeIfAbsent(s, k -> new ArrayList<>(4)).add(type);
				}
			} else if (RDFS.SUBCLASSOF.equals(p)) {
				superTypes.add(o);
			} else if (productFeature.equals(p) && o instanceof IRI f) {
				features.computeIfAbsent(s, k -> new ArrayList<>()).add(f);
			} else if (RDFS.LABEL.equals(p)) {
				labels.put(s, o.stringValue());
			}
		}

		BsbmDataIndex toIndex(String datasetId) {
			Map<IRI, Set<IRI>> byLeaf = new HashMap<>();
			Set<String> words = new TreeSet<>();
			for (IRI product : products) {
				for (IRI type : instanceTypes.getOrDefault(product, List.of())) {
					if (productTypes.contains(type) && !superTypes.contains(type)) {
						byLeaf.computeIfAbsent(type, k -> new HashSet<>())
								.addAll(features.getOrDefault(product, List.of()));
					}
				}
				String label = labels.get(product);
				if (label != null) {
					for (String word : label.split("\\s+")) {
						if (word.matches("[\\p{L}\\p{N}]+")) {
							words.add(word);
						}
					}
				}
			}
			Map<IRI, List<IRI>> featuresByLeaf = new HashMap<>();
			byLeaf.forEach((type, fs) -> featuresByLeaf.put(type, fs.stream().sorted(BY_STRING).toList()));
			if (products.isEmpty() || offers.isEmpty() || reviews.isEmpty() || featuresByLeaf.isEmpty()) {
				throw new IllegalArgumentException("Dataset " + datasetId + " does not look like BSBM data: "
						+ products.size() + " products, " + offers.size() + " offers, " + reviews.size()
						+ " reviews, " + featuresByLeaf.size() + " leaf product types with products");
			}
			return new BsbmDataIndex(featuresByLeaf, sorted(products), sorted(offers), sorted(reviews),
					List.copyOf(words));
		}

		private static List<IRI> sorted(Set<IRI> iris) {
			return iris.stream().sorted(BY_STRING).toList();
		}

		private static IRI iri(String localName) {
			return org.eclipse.rdf4j.model.util.Values.iri(VOCABULARY, localName);
		}
	}
}
