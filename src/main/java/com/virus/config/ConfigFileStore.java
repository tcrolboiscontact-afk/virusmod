package com.virus.config;

import com.virus.core.VirusLog;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.Map;
import org.slf4j.Logger;

/** Reads and installs the YAML files of {@code config/virus/} on disk. */
public final class ConfigFileStore {
	private static final Logger LOGGER = VirusLog.get("config");

	private final Path directory;

	public ConfigFileStore(Path directory) {
		this.directory = directory;
	}

	public Path directory() {
		return directory;
	}

	/** Copies each bundled default file that does not exist yet. Never overwrites a host file. */
	public void installMissingDefaults() throws IOException {
		Files.createDirectories(directory);
		for (ConfigFile file : ConfigFile.values()) {
			Path target = directory.resolve(file.fileName());
			if (Files.exists(target)) {
				continue;
			}
			try (InputStream in = ConfigFileStore.class.getResourceAsStream(file.defaultResource())) {
				if (in == null) {
					throw new IOException("Bundled default missing: " + file.defaultResource());
				}
				Files.copy(in, target);
				LOGGER.info("Default configuration file created: {}", target);
			}
		}
	}

	/** Reads every configuration file; a file that is absent or unreadable is left out of the map. */
	public Map<ConfigFile, String> readAll() {
		Map<ConfigFile, String> sources = new EnumMap<>(ConfigFile.class);
		for (ConfigFile file : ConfigFile.values()) {
			Path path = directory.resolve(file.fileName());
			if (!Files.isRegularFile(path)) {
				continue;
			}
			try {
				sources.put(file, Files.readString(path, StandardCharsets.UTF_8));
			} catch (IOException exception) {
				LOGGER.error("Cannot read configuration file {}", path, exception);
			}
		}
		return sources;
	}

	/** Reads the bundled default files from the mod jar. */
	public static Map<ConfigFile, String> readBundledDefaults() throws IOException {
		Map<ConfigFile, String> sources = new EnumMap<>(ConfigFile.class);
		for (ConfigFile file : ConfigFile.values()) {
			try (InputStream in = ConfigFileStore.class.getResourceAsStream(file.defaultResource())) {
				if (in == null) {
					throw new IOException("Bundled default missing: " + file.defaultResource());
				}
				sources.put(file, new String(in.readAllBytes(), StandardCharsets.UTF_8));
			}
		}
		return sources;
	}
}
