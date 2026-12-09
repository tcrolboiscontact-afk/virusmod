package com.virus.config;

/** Result of reading and validating the configuration: the typed config (with defaults for invalid parts) and all issues. */
public record ConfigLoadResult(VirusConfig config, ValidationReport report) {
}
