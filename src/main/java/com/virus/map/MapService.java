package com.virus.map;

import com.virus.config.ValidationReport;
import com.virus.core.VirusLog;
import com.virus.map.config.MapConfigurationRepository;
import com.virus.map.config.MapLoadResult;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import java.util.function.UnaryOperator;
import org.slf4j.Logger;

/**
 * Owns the map configuration in memory (MAP_SPECIFICATION §8): edit commands change it, validate
 * checks it, save writes it with a backup, reload returns to the last saved version. Map changes
 * are refused while a game is active.
 */
public final class MapService {
	private static final Logger LOGGER = VirusLog.get("map");

	private final MapConfigurationRepository repository;
	private final MapValidationService validator;
	private final BooleanSupplier gameActive;
	private final String mapId;

	private MapDefinition current;
	private ValidationReport fileReport = ValidationReport.empty();
	private boolean dirty;

	public MapService(MapConfigurationRepository repository, MapValidationService validator, BooleanSupplier gameActive, String mapId) {
		this.repository = Objects.requireNonNull(repository);
		this.validator = Objects.requireNonNull(validator);
		this.gameActive = Objects.requireNonNull(gameActive);
		this.mapId = Objects.requireNonNull(mapId);
		this.current = MapDefinition.empty(mapId);
	}

	/** Startup: creates the folder if needed, then loads it. */
	public ValidationReport loadInitial() {
		try {
			repository.installIfMissing(mapId);
		} catch (IOException exception) {
			LOGGER.error("Cannot create map folder for {}", mapId, exception);
		}
		MapLoadResult result = repository.load(mapId);
		current = result.map();
		fileReport = result.report();
		dirty = false;
		fileReport.errors().forEach(issue -> LOGGER.error(issue.describe()));
		LOGGER.info("Map '{}' loaded: {} room(s), {} bedroom(s), {} marker(s), {} door(s), {} teleport(s)",
				mapId, current.rooms().size(), current.bedrooms().size(), current.markers().size(),
				current.doors().size(), current.teleports().size());
		return fileReport;
	}

	public String mapId() {
		return mapId;
	}

	public MapDefinition current() {
		return current;
	}

	public boolean isDirty() {
		return dirty;
	}

	public Path directory() {
		return repository.directory(mapId);
	}

	/** File problems of the last load plus the map checks. */
	public ValidationReport validate(WorldInspector world) {
		return fileReport.merge(validator.validate(current, world));
	}

	public EditResult edit(UnaryOperator<MapDefinition> change) {
		if (gameActive.getAsBoolean()) {
			return EditResult.refused("Modification de carte interdite pendant une partie.");
		}
		current = change.apply(current);
		dirty = true;
		return EditResult.ok();
	}

	public EditResult save() {
		if (gameActive.getAsBoolean()) {
			return EditResult.refused("Sauvegarde de carte interdite pendant une partie.");
		}
		try {
			Path backup = repository.save(current);
			dirty = false;
			fileReport = ValidationReport.empty();
			LOGGER.info("Map '{}' saved (backup: {})", mapId, backup);
			return EditResult.ok(backup == null ? "Carte sauvegardée." : "Carte sauvegardée, backup : " + backup.getFileName());
		} catch (IOException exception) {
			LOGGER.error("Cannot save map {}", mapId, exception);
			return EditResult.refused("Échec de la sauvegarde : " + exception.getMessage());
		}
	}

	/**
	 * @param discardChanges required when there are unsaved changes, so they are not lost by mistake
	 */
	public EditResult reload(boolean discardChanges) {
		if (gameActive.getAsBoolean()) {
			return EditResult.refused("Rechargement de carte interdit pendant une partie.");
		}
		if (dirty && !discardChanges) {
			return EditResult.refused("Modifications non sauvegardées : « /virus map save » pour les garder, "
					+ "ou « /virus map reload confirm » pour les abandonner.");
		}
		MapLoadResult result = repository.load(mapId);
		current = result.map();
		fileReport = result.report();
		dirty = false;
		return EditResult.ok("Carte rechargée depuis le disque.");
	}

	/** Outcome of an edit, save or reload. */
	public record EditResult(boolean success, String message) {
		public static EditResult ok() {
			return new EditResult(true, "");
		}

		public static EditResult ok(String message) {
			return new EditResult(true, message);
		}

		public static EditResult refused(String message) {
			return new EditResult(false, message);
		}
	}

	/** Replaces the element with the same id, or appends it. */
	static <T> List<T> upsert(List<T> list, T value, java.util.function.Function<T, String> id) {
		List<T> result = new ArrayList<>();
		boolean replaced = false;
		for (T existing : list) {
			if (id.apply(existing).equals(id.apply(value))) {
				result.add(value);
				replaced = true;
			} else {
				result.add(existing);
			}
		}
		if (!replaced) {
			result.add(value);
		}
		return result;
	}
}
