package com.virus.core;

import com.virus.bootstrap.PlatformInfo;
import com.virus.config.ConfigService;
import com.virus.core.diagnostics.DiagnosticsService;
import com.virus.persistence.PersistenceProviders;

/**
 * Services wired at bootstrap. Systems receive what they need through this context (direct
 * calls), never through static state other than {@code VirusMod#context()}.
 */
public record VirusContext(
		PlatformInfo platform,
		ConfigService config,
		PersistenceProviders.Selection persistence,
		DiagnosticsService diagnostics) {

	public void close() {
		persistence.provider().close();
	}
}
