package com.virus.bootstrap;

import com.virus.config.ConfigFileStore;
import com.virus.config.ConfigParser;
import com.virus.config.ConfigService;
import com.virus.core.VirusContext;
import com.virus.core.VirusLog;
import com.virus.core.diagnostics.DiagnosticsService;
import com.virus.persistence.PersistenceProviders;
import java.io.IOException;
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

	public static VirusContext start(PlatformInfo platform, Path configDirectory) {
		LOGGER.info("Starting VIRUS {} (Minecraft {}, Fabric Loader {}, Java {})",
				platform.modVersion(), platform.minecraftVersion(), platform.loaderVersion(), platform.javaVersion());

		ConfigFileStore store = new ConfigFileStore(configDirectory);
		try {
			store.installMissingDefaults();
		} catch (IOException exception) {
			LOGGER.error("Cannot create default configuration in {}", configDirectory, exception);
		}

		// No game engine yet (roadmap phase 3): a reload can never hit an active game.
		ConfigService config = new ConfigService(store, new ConfigParser(), () -> false);
		config.loadInitial();

		PersistenceProviders.Selection persistence = PersistenceProviders.create(config.current().persistence());
		DiagnosticsService diagnostics = new DiagnosticsService(platform, config, () -> persistence);

		if (!platform.voiceChatPresent()) {
			LOGGER.warn("Simple Voice Chat not detected: games cannot be launched until it is installed");
		}
		LOGGER.info("VIRUS started (persistence: {}, config: {})", persistence.provider().type(),
				config.isLaunchable() ? "valid" : "INVALID");
		return new VirusContext(platform, config, persistence, diagnostics);
	}
}
