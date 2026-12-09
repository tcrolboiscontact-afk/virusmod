package com.virus.map.config;

import com.virus.core.VirusLog;
import com.virus.map.MapDefinition;
import com.virus.map.MapFile;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Clock;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.EnumMap;
import java.util.Map;
import org.slf4j.Logger;

/**
 * Stores the map files in {@code config/virus/maps/<id>/}. Saving first copies the current files
 * to {@code backups/<timestamp>/}, then writes each file atomically.
 */
public final class MapConfigurationRepository {
	private static final Logger LOGGER = VirusLog.get("map");
	private static final DateTimeFormatter BACKUP_NAME = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS").withZone(ZoneOffset.UTC);
	/** Older backups beyond this count are deleted. */
	static final int MAX_BACKUPS = 20;

	private final Path mapsDirectory;
	private final MapYamlCodec codec;
	private final Clock clock;

	public MapConfigurationRepository(Path mapsDirectory, MapYamlCodec codec, Clock clock) {
		this.mapsDirectory = mapsDirectory;
		this.codec = codec;
		this.clock = clock;
	}

	public Path directory(String mapId) {
		return mapsDirectory.resolve(mapId);
	}

	/** Creates an empty map skeleton when the map folder does not exist yet. */
	public void installIfMissing(String mapId) throws IOException {
		Path directory = directory(mapId);
		if (Files.isDirectory(directory)) {
			return;
		}
		Files.createDirectories(directory);
		write(directory, codec.serialize(MapDefinition.empty(mapId)));
		LOGGER.info("Empty map configuration created: {}", directory);
	}

	public MapLoadResult load(String mapId) {
		Path directory = directory(mapId);
		Map<MapFile, String> sources = new EnumMap<>(MapFile.class);
		for (MapFile file : MapFile.values()) {
			Path path = directory.resolve(file.fileName());
			if (Files.isRegularFile(path)) {
				try {
					sources.put(file, Files.readString(path, StandardCharsets.UTF_8));
				} catch (IOException exception) {
					LOGGER.error("Cannot read map file {}", path, exception);
				}
			}
		}
		return codec.parse(mapId, sources);
	}

	/** @return the backup folder, or null when there was nothing to back up */
	public Path save(MapDefinition map) throws IOException {
		Path directory = directory(map.id());
		Files.createDirectories(directory);
		Path backup = backup(directory);
		write(directory, codec.serialize(map));
		pruneBackups(directory.resolve("backups"));
		return backup;
	}

	private Path backup(Path directory) throws IOException {
		boolean hasFiles = false;
		for (MapFile file : MapFile.values()) {
			hasFiles |= Files.isRegularFile(directory.resolve(file.fileName()));
		}
		if (!hasFiles) {
			return null;
		}
		Path backup = directory.resolve("backups").resolve(BACKUP_NAME.format(clock.instant()));
		Files.createDirectories(backup);
		for (MapFile file : MapFile.values()) {
			Path source = directory.resolve(file.fileName());
			if (Files.isRegularFile(source)) {
				Files.copy(source, backup.resolve(file.fileName()), StandardCopyOption.REPLACE_EXISTING);
			}
		}
		return backup;
	}

	private static void write(Path directory, Map<MapFile, String> files) throws IOException {
		for (Map.Entry<MapFile, String> entry : files.entrySet()) {
			Path target = directory.resolve(entry.getKey().fileName());
			Path temporary = directory.resolve(entry.getKey().fileName() + ".tmp");
			Files.writeString(temporary, entry.getValue(), StandardCharsets.UTF_8);
			try {
				Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
			} catch (IOException atomicNotSupported) {
				Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
			}
		}
	}

	private static void pruneBackups(Path backups) throws IOException {
		if (!Files.isDirectory(backups)) {
			return;
		}
		try (var stream = Files.list(backups)) {
			var sorted = stream.filter(Files::isDirectory).sorted().toList();
			for (int i = 0; i < sorted.size() - MAX_BACKUPS; i++) {
				deleteRecursively(sorted.get(i));
			}
		}
	}

	private static void deleteRecursively(Path path) throws IOException {
		try (var walk = Files.walk(path)) {
			for (Path entry : walk.sorted((a, b) -> b.getNameCount() - a.getNameCount()).toList()) {
				Files.deleteIfExists(entry);
			}
		}
	}
}
