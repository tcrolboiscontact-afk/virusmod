package com.virus.core;

import com.virus.bootstrap.PlatformInfo;
import com.virus.config.ConfigService;
import com.virus.core.diagnostics.DiagnosticsService;
import com.virus.core.event.EventBus;
import com.virus.game.GameEngine;
import com.virus.game.roles.MapRoleWorld;
import com.virus.lobby.LaunchService;
import com.virus.lobby.LobbyService;
import com.virus.map.MapEditor;
import com.virus.map.MapService;
import com.virus.persistence.PersistenceProviders;
import com.virus.persistence.game.GameSaves;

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
		LaunchService launch,
		EventBus events,
		GameEngine engine,
		MapRoleWorld roleWorld,
		GameSaves saves) {

	public void close() {
		persistence.provider().close();
	}
}
