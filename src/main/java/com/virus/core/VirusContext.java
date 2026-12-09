package com.virus.core;

import com.virus.bootstrap.PlatformInfo;
import com.virus.config.ConfigService;
import com.virus.core.diagnostics.DiagnosticsService;
import com.virus.lobby.LaunchService;
import com.virus.lobby.LobbyService;
import com.virus.map.MapEditor;
import com.virus.map.MapService;
import com.virus.persistence.PersistenceProviders;

/**
 * Services wired at bootstrap. Systems receive what they need through this context (direct
 * calls), never through static state other than {@code VirusMod#context()}.
 */
public record VirusContext(
		PlatformInfo platform,
		ConfigService config,
		PersistenceProviders.Selection persistence,
		DiagnosticsService diagnostics,
		MapService map,
		MapEditor mapEditor,
		LobbyService lobby,
		LaunchService launch) {

	public void close() {
		persistence.provider().close();
	}
}
