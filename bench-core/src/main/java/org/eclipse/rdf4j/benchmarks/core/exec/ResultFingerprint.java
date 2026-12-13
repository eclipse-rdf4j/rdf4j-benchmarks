/*
 * Copyright (c) 2026 Eclipse RDF4J contributors.
 * SPDX-License-Identifier: BSD-3-Clause
 * AI Disclosure: This file was largely generated with Claude Code (Claude Opus 5.5).
 */
package org.eclipse.rdf4j.benchmarks.core.exec;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;

import org.eclipse.rdf4j.benchmarks.core.workload.Checksums;
import org.eclipse.rdf4j.model.BNode;
import org.eclipse.rdf4j.model.IRI;
import org.eclipse.rdf4j.model.Literal;
import org.eclipse.rdf4j.model.Statement;
import org.eclipse.rdf4j.model.Value;
import org.eclipse.rdf4j.model.vocabulary.XSD;
import org.eclipse.rdf4j.query.BindingSet;
import org.eclipse.rdf4j.query.BooleanQuery;
import org.eclipse.rdf4j.query.GraphQuery;
import org.eclipse.rdf4j.query.GraphQueryResult;
import org.eclipse.rdf4j.query.Query;
import org.eclipse.rdf4j.query.QueryLanguage;
import org.eclipse.rdf4j.query.TupleQuery;
import org.eclipse.rdf4j.query.TupleQueryResult;
import org.eclipse.rdf4j.repository.RepositoryConnection;

/**
 * A store-independent summary of a query result, used to validate results and to compare them across targets.
 * Blank nodes are replaced by a placeholder, so results that differ only in blank node labels match.
 *
 * @param rows          total rows (statements for graph queries) over all query texts
 * @param countValue    the {@code ?count} value of a single-row result of a single query text, else {@code null}
 * @param unorderedHash SHA-256 of the sorted canonical rows (order-insensitive)
 * @param orderedHash   SHA-256 of the canonical rows in result order
 */
public record ResultFingerprint(long rows, Long countValue, String unorderedHash, String orderedHash) {

	public static ResultFingerprint compute(RepositoryConnection connection, List<String> texts) {
		return compute(connection, texts, 0);
	}

	/**
	 * @param timeoutSeconds maximum execution time per query text (RDF4J {@code setMaxExecutionTime}), 0 for none
	 */
	public static ResultFingerprint compute(RepositoryConnection connection, List<String> texts,
			int timeoutSeconds) {
		long rows = 0;
		Long countValue = null;
		MessageDigest unordered = Checksums.sha256Digest();
		MessageDigest ordered = Checksums.sha256Digest();
		for (String text : texts) {
			Single single = single(connection, text, timeoutSeconds);
			rows += single.rows.size();
			if (texts.size() == 1) {
				countValue = single.countValue;
			}
			List<String> sorted = new ArrayList<>(single.rows);
			sorted.sort(null);
			unordered.update(Checksums.sha256(String.join("\n", sorted)).getBytes(StandardCharsets.UTF_8));
			ordered.update(Checksums.sha256(String.join("\n", single.rows)).getBytes(StandardCharsets.UTF_8));
		}
		return new ResultFingerprint(rows, countValue, HexFormat.of().formatHex(unordered.digest()),
				HexFormat.of().formatHex(ordered.digest()));
	}

	private record Single(List<String> rows, Long countValue) {
	}

	private static Single single(RepositoryConnection connection, String sparql, int timeoutSeconds) {
		Query query = connection.prepareQuery(QueryLanguage.SPARQL, sparql);
		if (timeoutSeconds > 0) {
			query.setMaxExecutionTime(timeoutSeconds);
		}
		List<String> rows = new ArrayList<>();
		Long countValue = null;
		if (query instanceof TupleQuery tupleQuery) {
			try (TupleQueryResult result = tupleQuery.evaluate()) {
				List<String> names = new ArrayList<>(result.getBindingNames());
				names.sort(null);
				BindingSet last = null;
				while (result.hasNext()) {
					BindingSet bs = result.next();
					last = bs;
					StringBuilder sb = new StringBuilder();
					for (String name : names) {
						Value v = bs.getValue(name);
						if (v != null) {
							sb.append(name).append('=').append(canonical(v)).append('\t');
						}
					}
					rows.add(sb.toString());
				}
				if (rows.size() == 1 && last.getValue("count") instanceof Literal count) {
					try {
						countValue = count.longValue();
					} catch (NumberFormatException e) {
						countValue = null;
					}
				}
			}
		} else if (query instanceof GraphQuery graphQuery) {
			try (GraphQueryResult result = graphQuery.evaluate()) {
				while (result.hasNext()) {
					Statement st = result.next();
					rows.add(canonical(st.getSubject()) + " " + canonical(st.getPredicate()) + " "
							+ canonical(st.getObject()));
				}
			}
		} else if (query instanceof BooleanQuery booleanQuery) {
			rows.add(Boolean.toString(booleanQuery.evaluate()));
		} else {
			throw new IllegalArgumentException("Unsupported query type: " + query.getClass().getName());
		}
		return new Single(rows, countValue);
	}

	static String canonical(Value v) {
		if (v instanceof BNode) {
			return "_:b";
		}
		if (v instanceof IRI iri) {
			return "<" + iri.stringValue() + ">";
		}
		if (v instanceof Literal literal) {
			String label = "\"" + literal.getLabel().replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n")
					+ "\"";
			if (literal.getLanguage().isPresent()) {
				return label + "@" + literal.getLanguage().get().toLowerCase();
			}
			if (XSD.STRING.equals(literal.getDatatype())) {
				return label;
			}
			return label + "^^<" + literal.getDatatype().stringValue() + ">";
		}
		return v.toString();
	}
}
