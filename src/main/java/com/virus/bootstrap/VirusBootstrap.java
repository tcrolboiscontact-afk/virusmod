package com.virus.bootstrap;

import com.virus.config.ConfigFileStore;
import com.virus.config.ConfigParser;
import com.virus.config.ConfigService;
import com.virus.core.VirusContext;
import com.virus.core.VirusLog;
import com.virus.core.diagnostics.DiagnosticsService;
import com.virus.persistence.PersistenceProviders;
import com.virus.persistence.game.GameSaves;
import com.virus.core.event.EventBus;
import com.virus.game.GameEngine;
import com.virus.game.roles.MapRoleWorld;
import com.virus.game.RoleAssignmentService;
import com.virus.game.TimeSource;
import com.virus.game.rules.RulesEngine;
import com.virus.lobby.BedroomAssignmentService;
import com.virus.lobby.LaunchService;
import com.virus.lobby.LobbyService;
import com.virus.map.MapEditor;
import com.virus.map.MapService;
import com.virus.map.MapValidationService;
import com.virus.map.config.MapConfigurationRepository;
import com.virus.map.config.MapYamlCodec;
import java.io.IOException;
import java.security.SecureRandom;
import java.time.Clock;
import java.nio.file.Path;
import org.slf4j.Logger;

/**
 * Wires the core services. Independent from Fabric so it can be exercised by unit tests.
 * Startup never fails because of a bad configuration: errors are logged and will block game launch.
 */
public final class VirusBootstrap {
	private static final Logger LOGGER = VirusLog.get("bootstrap");

	private VirusBootstrap() {
	}

	/** The server directory, two levels above {@code config/virus}. */
	static Path serverDirectory(Path configDirectory) {
		Path absolute = configDirectory.toAbsolutePath();
		Path config = absolute.getParent();
		Path root = config == null ? null : config.getParent();
		return root != null ? root : absolute;
	}

	public static VirusContext start(PlatformInfo platform, Path configDirectory) {
		LOGGER.info("Starting VIRUS {} (Minecraft {}, Fabric Loader {}, Java {})",
				platform.modVersion(), platform.minecraftVersion(), platform.loaderVersion(), platform.javaVersion());

		ConfigFileStore store = new ConfigFileStore(configDirectory);
		try {
			store.installMissingDefaults();
		} catch (IOException exception) {
			LOGGER.error("Cannot create default configuration in {}", configDirectory, exception);
		}

		// Until the session arrives (roadmap phase 3), a locked lobby is the active game.
		LobbyService lobby = new LobbyService();
		ConfigService config = new ConfigService(store, new ConfigParser(), lobby::isLocked);
		config.loadInitial();

		MapConfigurationRepository mapRepository = new MapConfigurationRepository(
				configDirectory.resolve("maps"), new MapYamlCodec(), Clock.systemUTC());
		MapService map = new MapService(mapRepository, new MapValidationService(), lobby::isLocked,
				config.current().server().map());
		map.loadInitial();
		EventBus events = new EventBus();
		SecureRandom random = new SecureRandom();
		GameEngine engine = new GameEngine(events, TimeSource.system(), new RoleAssignmentService(random), random,
				RulesEngine.ReinfectionPolicy.IGNORE_WHILE_ACTIVE);
		MapRoleWorld roleWorld = new MapRoleWorld(map::current);
		engine.setRoleWorld(roleWorld);
		LaunchService launch = new LaunchService(lobby, config, map,
				new BedroomAssignmentService(random), platform::voiceChatPresent, engine);

		PersistenceProviders.Selection persistence = PersistenceProviders.create(config.current().persistence(), serverDirectory(configDirectory));
		DiagnosticsService diagnostics = new DiagnosticsService(platform, config, () -> persistence);
		GameSaves saves = new GameSaves(engine, persistence.provider().games(), persistence.provider().isDurable(), events,
				TimeSource.system(), config.current().persistence().sqlite().snapshotIntervalSeconds(), () -> map.current().worldId());

		if (!platform.voiceChatPresent()) {
			LOGGER.warn("Simple Voice Chat not detected: games cannot be launched until it is installed");
		}
		LOGGER.info("VIRUS started (persistence: {}, config: {})", persistence.provider().type(),
				config.isLaunchable() ? "valid" : "INVALID");
		return new VirusContext(platform, config, persistence, diagnostics, map, new MapEditor(map), lobby, launch, events, engine, roleWorld, saves);
	}
}
