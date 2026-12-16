/*
 * Copyright (c) 2026 Eclipse RDF4J contributors.
 * SPDX-License-Identifier: BSD-3-Clause
 * AI Disclosure: This file was largely generated with Claude Code (Claude Opus 5.5).
 */
package org.eclipse.rdf4j.benchmarks.core.target;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;

import org.eclipse.rdf4j.benchmarks.core.workload.Dataset;
import org.eclipse.rdf4j.common.transaction.IsolationLevels;
import org.eclipse.rdf4j.model.Statement;
import org.eclipse.rdf4j.repository.Repository;
import org.eclipse.rdf4j.repository.RepositoryConnection;
import org.eclipse.rdf4j.rio.helpers.AbstractRDFHandler;

/** Loads a dataset through the Repository API in one transaction, in batches. */
public final class RepositoryLoader {

	public static final int DEFAULT_BATCH_SIZE = 100_000;

	private RepositoryLoader() {
	}

	public static LoadStats load(Repository repository, Dataset dataset) {
		return load(repository, dataset, DEFAULT_BATCH_SIZE);
	}

	public static LoadStats load(Repository repository, Dataset dataset, int batchSize) {
		long start = System.nanoTime();
		long[] count = new long[1];
		try (RepositoryConnection connection = repository.getConnection()) {
			connection.begin(IsolationLevels.NONE);
			List<Statement> batch = new ArrayList<>(batchSize);
			try {
				dataset.stream(new AbstractRDFHandler() {
					@Override
					public void handleStatement(Statement st) {
						batch.add(st);
						if (batch.size() >= batchSize) {
							connection.add(batch);
							count[0] += batch.size();
							batch.clear();
						}
					}
				});
			} catch (IOException e) {
				connection.rollback();
				throw new UncheckedIOException("Failed to read dataset " + dataset.id(), e);
			}
			connection.add(batch);
			count[0] += batch.size();
			long beforeCommit = System.nanoTime();
			connection.commit();
			long end = System.nanoTime();
			return new LoadStats(count[0], beforeCommit - start, end - beforeCommit, -1);
		}
	}
}
