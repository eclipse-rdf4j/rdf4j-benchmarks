/*
 * Copyright (c) 2026 Eclipse RDF4J contributors.
 * SPDX-License-Identifier: BSD-3-Clause
 * AI Disclosure: This file was largely generated with Claude Code (Claude Opus 5.5).
 */
package org.eclipse.rdf4j.benchmarks.core;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

import org.eclipse.rdf4j.repository.Repository;

/** Versions of the RDF4J libraries on the classpath and of this harness. */
public final class Versions {

	private Versions() {
	}

	public static String rdf4jVersion() {
		String v = fromPomProperties(Repository.class, "org.eclipse.rdf4j", "rdf4j-repository-api");
		if (v == null) {
			v = Repository.class.getPackage().getImplementationVersion();
		}
		return v == null ? "unknown" : v;
	}

	public static String harnessVersion() {
		String v = fromPomProperties(Versions.class, "org.eclipse.rdf4j.benchmarks", "rdf4j-benchmarks-core");
		return v == null ? "unknown" : v;
	}

	private static String fromPomProperties(Class<?> anchor, String groupId, String artifactId) {
		String path = "/META-INF/maven/" + groupId + "/" + artifactId + "/pom.properties";
		try (InputStream in = anchor.getResourceAsStream(path)) {
			if (in == null) {
				return null;
			}
			Properties p = new Properties();
			p.load(in);
			return p.getProperty("version");
		} catch (IOException e) {
			return null;
		}
	}
}
