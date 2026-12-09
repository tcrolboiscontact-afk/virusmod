package com.virus.map.config;

import com.virus.config.ValidationReport;
import com.virus.map.MapDefinition;

/** Parsed map (invalid entries skipped) and the issues found while reading the files. */
public record MapLoadResult(MapDefinition map, ValidationReport report) {
}
