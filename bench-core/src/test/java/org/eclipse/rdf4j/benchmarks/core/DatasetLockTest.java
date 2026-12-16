/*
 * Copyright (c) 2026 Eclipse RDF4J contributors.
 * SPDX-License-Identifier: BSD-3-Clause
 * AI Disclosure: This file was largely generated with Claude Code (Claude Opus 5.5).
 */
package org.eclipse.rdf4j.benchmarks.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.eclipse.rdf4j.benchmarks.core.workload.Checksums;
import org.eclipse.rdf4j.benchmarks.core.workload.DatasetCache;
import org.eclipse.rdf4j.benchmarks.core.workload.DatasetLock;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DatasetLockTest {

	@Test
	void bundledLockFileHasPinnedDatasets() {
		DatasetLock.Entry bsbm = DatasetLock.get("bsbm-100");
		assertEquals("bsbm-100.ttl.gz", bsbm.fileName());
		assertTrue(bsbm.sha256().matches("[0-9a-f]{64}"));
		assertTrue(DatasetLock.find("datagovbe").isPresent());
		assertFalse(DatasetLock.find("nope").isPresent());
	}

	@Test
	void verifiesChecksumOfLocalOverride(@TempDir Path dir) throws IOException {
		Path file = dir.resolve("bsbm-100.ttl.gz");
		Files.writeString(file, "not the real data");
		String property = "rdf4j.benchmarks.dataset.bsbm-100";
		System.setProperty(property, file.toString());
		try {
			IOException e = assertThrows(IOException.class, () -> DatasetCache.resolve(DatasetLock.get("bsbm-100")));
			assertTrue(e.getMessage().contains("Checksum mismatch"), e.getMessage());
		} finally {
			System.clearProperty(property);
		}
	}

	@Test
	void downloadsFromFileUrlIntoCacheAndVerifies(@TempDir Path dir) throws IOException {
		Path source = dir.resolve("data.nt");
		Files.writeString(source, "<urn:a> <urn:b> <urn:c> .\n");
		DatasetLock.Entry entry = new DatasetLock.Entry("tmp", Checksums.sha256(source), source.toUri());
		System.setProperty("rdf4j.benchmarks.cache", dir.resolve("cache").toString());
		try {
			Path cached = DatasetCache.resolve(entry);
			assertTrue(cached.startsWith(dir.resolve("cache")));
			assertEquals(Files.readString(source), Files.readString(cached));
			assertEquals(cached, DatasetCache.resolve(entry));
		} finally {
			System.clearProperty("rdf4j.benchmarks.cache");
		}
	}
}
