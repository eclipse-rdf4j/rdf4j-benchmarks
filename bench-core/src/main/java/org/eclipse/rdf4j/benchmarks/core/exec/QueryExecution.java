/*
 * Copyright (c) 2026 Eclipse RDF4J contributors.
 * SPDX-License-Identifier: BSD-3-Clause
 * AI Disclosure: This file was largely generated with Claude Code (Claude Opus 5.5).
 */
package org.eclipse.rdf4j.benchmarks.core.exec;

import java.util.function.Consumer;

import org.eclipse.rdf4j.model.Statement;
import org.eclipse.rdf4j.query.Binding;
import org.eclipse.rdf4j.query.BindingSet;
import org.eclipse.rdf4j.query.BooleanQuery;
import org.eclipse.rdf4j.query.GraphQuery;
import org.eclipse.rdf4j.query.GraphQueryResult;
import org.eclipse.rdf4j.query.Query;
import org.eclipse.rdf4j.query.QueryLanguage;
import org.eclipse.rdf4j.query.TupleQuery;
import org.eclipse.rdf4j.query.TupleQueryResult;
import org.eclipse.rdf4j.query.Update;
import org.eclipse.rdf4j.repository.RepositoryConnection;

/**
 * Executes SPARQL queries and consumes the complete result, so that lazy evaluation cannot skip work. Every bound
 * value (or statement) is passed to the sink, e.g. a JMH {@code Blackhole}.
 */
public final class QueryExecution {

	private QueryExecution() {
	}

	/** Executes the query (preparing it on the connection) and returns the number of rows or statements. */
	public static long execute(RepositoryConnection connection, String sparql, Consumer<Object> sink) {
		return execute(connection, sparql, 0, sink);
	}

	/**
	 * Executes the query with a maximum execution time (RDF4J {@code setMaxExecutionTime}; 0 for none) and returns
	 * the number of rows or statements. A query that exceeds it fails with a
	 * {@link org.eclipse.rdf4j.query.QueryInterruptedException}.
	 */
	public static long execute(RepositoryConnection connection, String sparql, int timeoutSeconds,
			Consumer<Object> sink) {
		Query query = connection.prepareQuery(QueryLanguage.SPARQL, sparql);
		if (timeoutSeconds > 0) {
			query.setMaxExecutionTime(timeoutSeconds);
		}
		if (query instanceof TupleQuery tupleQuery) {
			long rows = 0;
			try (TupleQueryResult result = tupleQuery.evaluate()) {
				while (result.hasNext()) {
					BindingSet bindings = result.next();
					for (Binding binding : bindings) {
						sink.accept(binding.getValue());
					}
					rows++;
				}
			}
			return rows;
		}
		if (query instanceof GraphQuery graphQuery) {
			long statements = 0;
			try (GraphQueryResult result = graphQuery.evaluate()) {
				while (result.hasNext()) {
					Statement st = result.next();
					sink.accept(st);
					statements++;
				}
			}
			return statements;
		}
		if (query instanceof BooleanQuery booleanQuery) {
			sink.accept(booleanQuery.evaluate());
			return 1;
		}
		throw new IllegalArgumentException("Unsupported query type: " + query.getClass().getName());
	}

	/**
	 * Executes a SPARQL update in its own transaction, with a maximum execution time (0 for none). The transaction
	 * is rolled back if the update fails.
	 */
	public static void update(RepositoryConnection connection, String sparql, int timeoutSeconds) {
		Update update = connection.prepareUpdate(QueryLanguage.SPARQL, sparql);
		if (timeoutSeconds > 0) {
			update.setMaxExecutionTime(timeoutSeconds);
		}
		connection.begin();
		try {
			update.execute();
			connection.commit();
		} catch (RuntimeException | Error e) {
			if (connection.isActive()) {
				connection.rollback();
			}
			throw e;
		}
	}
}
