/*
 * Copyright (c) 2026 Eclipse RDF4J contributors.
 * SPDX-License-Identifier: BSD-3-Clause
 * AI Disclosure: This file was largely generated with Claude Code (Claude Opus 5.5).
 */
package org.eclipse.rdf4j.benchmarks.core.result;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.json.JsonWriteFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;

/**
 * The results of one run: metadata, loads, validation outcomes and measurements. Serialized as JSON; see
 * {@code docs/results-schema.md}.
 */
public record RunReport(int schemaVersion, RunMetadata run, List<LoadRecord> loads,
		List<ValidationRecord> validations, List<Measurement> measurements, List<MixRecord> mixRuns) {

	public RunReport {
		loads = loads == null ? List.of() : List.copyOf(loads);
		validations = validations == null ? List.of() : List.copyOf(validations);
		measurements = measurements == null ? List.of() : List.copyOf(measurements);
		mixRuns = mixRuns == null ? List.of() : List.copyOf(mixRuns);
	}

	public RunReport(int schemaVersion, RunMetadata run, List<LoadRecord> loads, List<ValidationRecord> validations,
			List<Measurement> measurements) {
		this(schemaVersion, run, loads, validations, measurements, List.of());
	}

	public static final int SCHEMA_VERSION = 1;

	private static final ObjectMapper MAPPER = JsonMapper.builder()
			.enable(SerializationFeature.INDENT_OUTPUT)
			.disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
			.enable(JsonWriteFeature.WRITE_NAN_AS_STRINGS)
			.enable(JsonParser.Feature.ALLOW_NON_NUMERIC_NUMBERS)
			.build();

	public void write(Path file) throws IOException {
		if (file.getParent() != null) {
			Files.createDirectories(file.getParent());
		}
		MAPPER.writeValue(file.toFile(), this);
	}

	public static RunReport read(Path file) throws IOException {
		RunReport report = MAPPER.readValue(file.toFile(), RunReport.class);
		if (report.schemaVersion() > SCHEMA_VERSION) {
			throw new IOException(file + " uses results schema " + report.schemaVersion()
					+ ", this tool supports up to " + SCHEMA_VERSION);
		}
		return report;
	}

	public boolean hasValidationFailures() {
		return validations.stream().anyMatch(v -> v.status().isFailure());
	}

	public boolean hasMixFailures() {
		return mixRuns.stream().anyMatch(m -> !"OK".equals(m.status()));
	}
}
