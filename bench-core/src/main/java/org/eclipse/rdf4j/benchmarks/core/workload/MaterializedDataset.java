/*
 * Copyright (c) 2026 Eclipse RDF4J contributors.
 * SPDX-License-Identifier: BSD-3-Clause
 * AI Disclosure: This file was largely generated with Claude Code (Claude Opus 5.5).
 */
package org.eclipse.rdf4j.benchmarks.core.workload;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import org.eclipse.rdf4j.model.Statement;
import org.eclipse.rdf4j.rio.RDFHandler;
import org.eclipse.rdf4j.rio.helpers.AbstractRDFHandler;

/**
 * A dataset held in memory, so that load measurements cover only inserting into the store and not parsing or
 * generating the data.
 */
public final class MaterializedDataset implements Dataset {

	private final Dataset source;
	private final List<Statement> statements;

	private MaterializedDataset(Dataset source, List<Statement> statements) {
		this.source = source;
		this.statements = statements;
	}

	public static MaterializedDataset of(Dataset source) throws IOException {
		List<Statement> statements = new ArrayList<>();
		source.stream(new AbstractRDFHandler() {
			@Override
			public void handleStatement(Statement st) {
				statements.add(st);
			}
		});
		return new MaterializedDataset(source, List.copyOf(statements));
	}

	public int size() {
		return statements.size();
	}

	@Override
	public String id() {
		return source.id();
	}

	@Override
	public String fingerprint() {
		return source.fingerprint();
	}

	@Override
	public void stream(RDFHandler handler) {
		handler.startRDF();
		for (Statement st : statements) {
			handler.handleStatement(st);
		}
		handler.endRDF();
	}
}
