/*
 * Copyright (c) 2026 Eclipse RDF4J contributors.
 * SPDX-License-Identifier: BSD-3-Clause
 * AI Disclosure: This file was largely generated with Claude Code (Claude Opus 5.5).
 */
package org.eclipse.rdf4j.benchmarks.core.result;

import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.eclipse.rdf4j.benchmarks.core.Versions;

/**
 * Where and with what a run was made. Everything needed to judge whether two runs are comparable.
 */
public record RunMetadata(String id, String label, String startedAt, String harnessVersion, String rdf4jVersion,
		String javaVersion, String javaVm, List<String> jvmArgs, String os, String cpu, int availableProcessors,
		long maxHeapBytes, long totalMemoryBytes, Map<String, String> settings) {

	public static RunMetadata collect(String label, Map<String, String> settings) {
		Runtime rt = Runtime.getRuntime();
		return new RunMetadata(UUID.randomUUID().toString(), label, Instant.now().toString(),
				Versions.harnessVersion(), Versions.rdf4jVersion(),
				System.getProperty("java.version"),
				System.getProperty("java.vm.name") + " " + System.getProperty("java.vm.version"),
				ManagementFactory.getRuntimeMXBean().getInputArguments(),
				System.getProperty("os.name") + " " + System.getProperty("os.version") + " "
						+ System.getProperty("os.arch"),
				cpuModel(), rt.availableProcessors(), rt.maxMemory(), totalMemory(), Map.copyOf(settings));
	}

	private static String cpuModel() {
		Path cpuinfo = Path.of("/proc/cpuinfo");
		if (Files.isReadable(cpuinfo)) {
			try {
				for (String line : Files.readAllLines(cpuinfo)) {
					if (line.startsWith("model name")) {
						return line.substring(line.indexOf(':') + 1).trim();
					}
				}
			} catch (IOException e) {
				// fall through
			}
		}
		return System.getProperty("os.arch");
	}

	private static long totalMemory() {
		if (ManagementFactory.getOperatingSystemMXBean() instanceof com.sun.management.OperatingSystemMXBean os) {
			return os.getTotalMemorySize();
		}
		return -1;
	}
}
