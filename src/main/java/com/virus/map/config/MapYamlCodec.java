package com.virus.map.config;

import com.virus.config.ValidationIssue;
import com.virus.config.ValidationReport;
import com.virus.map.AreaDefinition;
import com.virus.map.BlockBox;
import com.virus.map.DoorDefinition;
import com.virus.map.MapDefinition;
import com.virus.map.MapFile;
import com.virus.map.MapIds;
import com.virus.map.MapLocation;
import com.virus.map.MapPosition;
import com.virus.map.MarkerDefinition;
import com.virus.map.MarkerType;
import com.virus.map.RoomDefinition;
import com.virus.map.TeleportDefinition;
import com.virus.map.TerminalType;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.snakeyaml.engine.v2.api.Dump;
import org.snakeyaml.engine.v2.api.DumpSettings;
import org.snakeyaml.engine.v2.api.Load;
import org.snakeyaml.engine.v2.api.LoadSettings;
import org.snakeyaml.engine.v2.common.FlowStyle;
import org.snakeyaml.engine.v2.exceptions.YamlEngineException;

/**
 * Reads and writes the six map files. Reading never throws: an invalid entry is reported and
 * skipped, so the rest of the map stays usable for editing and debugging.
 */
public final class MapYamlCodec {
	private static final int MAX_FILE_CODE_POINTS = 2 * 1024 * 1024;

	public MapLoadResult parse(String mapId, Map<MapFile, String> sources) {
		List<ValidationIssue> issues = new ArrayList<>();
		MapDefinition base = MapDefinition.empty(mapId);

		String name = base.name();
		String world = base.worldId();
		MapLocation gathering = null;
		Object mapSection = root(MapFile.MAP, sources.get(MapFile.MAP), issues);
		if (mapSection != null) {
			Reader map = new Reader(MapFile.MAP.fileName(), "map", asMap(mapSection, MapFile.MAP.fileName(), "map", issues), issues);
			String declaredId = map.optionalString("id");
			if (declaredId != null && !declaredId.equals(mapId)) {
				issues.add(ValidationIssue.error(MapFile.MAP.fileName(), "map.id",
						"« " + declaredId + " » ne correspond pas au dossier « " + mapId + " »"));
			}
			String declaredName = map.optionalString("name");
			name = declaredName != null ? declaredName : mapId;
			String declaredWorld = map.requiredString("world");
			world = declaredWorld != null ? declaredWorld : world;
			gathering = map.optionalLocation("gathering_point");
			map.reportUnknown(Set.of("id", "name", "world", "gathering_point"));
		}

		List<AreaDefinition> areas = new ArrayList<>();
		for (Reader entry : entries(MapFile.AREAS, sources, issues)) {
			String id = entry.requiredId();
			BlockBox box = entry.requiredBox();
			if (id != null && box != null) {
				areas.add(new AreaDefinition(id, entry.optionalStringOr("name", id), box));
			}
			entry.reportUnknown(Set.of("id", "name", "min", "max"));
		}

		List<RoomDefinition> rooms = new ArrayList<>();
		for (Reader entry : entries(MapFile.ROOMS, sources, issues)) {
			String id = entry.requiredId();
			BlockBox box = entry.requiredBox();
			boolean bedroom = entry.optionalBoolean("bedroom", false);
			MapLocation spawn = entry.optionalLocation("spawn");
			if (id != null && box != null) {
				rooms.add(new RoomDefinition(id, entry.optionalStringOr("name", id), entry.optionalString("area"), box, bedroom, spawn));
			}
			entry.reportUnknown(Set.of("id", "name", "area", "bedroom", "min", "max", "spawn"));
		}

		List<MarkerDefinition> markers = new ArrayList<>();
		for (Reader entry : entries(MapFile.MARKERS, sources, issues)) {
			String id = entry.requiredId();
			MarkerType type = entry.requiredEnum("type", MarkerType.class);
			TerminalType terminalType = null;
			if (type == MarkerType.DOOR || type == MarkerType.TELEPORT) {
				entry.error("type", type + " se déclare dans " + (type == MarkerType.DOOR ? "doors.yml" : "teleports.yml"));
				type = null;
			} else if (type == MarkerType.TERMINAL) {
				terminalType = entry.requiredEnum("terminal_type", TerminalType.class);
				if (terminalType == null) {
					type = null;
				}
			}
			MapLocation location = entry.requiredLocation("location");
			if (id != null && type != null && location != null) {
				markers.add(new MarkerDefinition(id, type, terminalType, location, entry.optionalString("room")));
			}
			entry.reportUnknown(Set.of("id", "type", "terminal_type", "location", "room"));
		}

		List<DoorDefinition> doors = new ArrayList<>();
		for (Reader entry : entries(MapFile.DOORS, sources, issues)) {
			String id = entry.requiredId();
			MapPosition position = entry.requiredPosition("position");
			if (id != null && position != null) {
				doors.add(new DoorDefinition(id, position, entry.optionalString("room")));
			}
			entry.reportUnknown(Set.of("id", "position", "room"));
		}

		List<TeleportDefinition> teleports = new ArrayList<>();
		for (Reader entry : entries(MapFile.TELEPORTS, sources, issues)) {
			String id = entry.requiredId();
			MapLocation destination = entry.requiredLocation("destination");
			if (id != null && destination != null) {
				teleports.add(new TeleportDefinition(id, destination, entry.optionalString("room")));
			}
			entry.reportUnknown(Set.of("id", "destination", "room"));
		}

		MapDefinition map = new MapDefinition(mapId, name, world, gathering, areas, rooms, markers, doors, teleports);
		return new MapLoadResult(map, new ValidationReport(issues));
	}

	public Map<MapFile, String> serialize(MapDefinition map) {
		Map<MapFile, String> files = new EnumMap<>(MapFile.class);

		Map<String, Object> header = new LinkedHashMap<>();
		header.put("id", map.id());
		header.put("name", map.name());
		header.put("world", map.worldId());
		if (map.gatheringPoint() != null) {
			header.put("gathering_point", location(map.gatheringPoint()));
		}
		files.put(MapFile.MAP, dump(MapFile.MAP, header));

		files.put(MapFile.AREAS, dump(MapFile.AREAS, map.areas().stream().map(area -> {
			Map<String, Object> out = new LinkedHashMap<>();
			out.put("id", area.id());
			out.put("name", area.name());
			out.put("min", position(area.bounds().min()));
			out.put("max", position(area.bounds().max()));
			return out;
		}).toList()));

		files.put(MapFile.ROOMS, dump(MapFile.ROOMS, map.rooms().stream().map(room -> {
			Map<String, Object> out = new LinkedHashMap<>();
			out.put("id", room.id());
			out.put("name", room.name());
			if (room.areaId() != null) {
				out.put("area", room.areaId());
			}
			out.put("bedroom", room.bedroom());
			out.put("min", position(room.bounds().min()));
			out.put("max", position(room.bounds().max()));
			if (room.spawn() != null) {
				out.put("spawn", location(room.spawn()));
			}
			return out;
		}).toList()));

		files.put(MapFile.MARKERS, dump(MapFile.MARKERS, map.markers().stream().map(marker -> {
			Map<String, Object> out = new LinkedHashMap<>();
			out.put("id", marker.id());
			out.put("type", marker.type().name());
			if (marker.terminalType() != null) {
				out.put("terminal_type", marker.terminalType().name());
			}
			if (marker.roomId() != null) {
				out.put("room", marker.roomId());
			}
			out.put("location", location(marker.location()));
			return out;
		}).toList()));

		files.put(MapFile.DOORS, dump(MapFile.DOORS, map.doors().stream().map(door -> {
			Map<String, Object> out = new LinkedHashMap<>();
			out.put("id", door.id());
			if (door.roomId() != null) {
				out.put("room", door.roomId());
			}
			out.put("position", position(door.position()));
			return out;
		}).toList()));

		files.put(MapFile.TELEPORTS, dump(MapFile.TELEPORTS, map.teleports().stream().map(teleport -> {
			Map<String, Object> out = new LinkedHashMap<>();
			out.put("id", teleport.id());
			if (teleport.roomId() != null) {
				out.put("room", teleport.roomId());
			}
			out.put("destination", location(teleport.destination()));
			return out;
		}).toList()));
		return files;
	}

	private static String dump(MapFile file, Object content) {
		Map<String, Object> root = new LinkedHashMap<>();
		root.put(file.rootKey(), content);
		DumpSettings settings = DumpSettings.builder().setDefaultFlowStyle(FlowStyle.BLOCK).setIndent(2).build();
		return "# VIRUS — " + file.fileName() + " (docs/04-gameplay-systems/MAP_SPECIFICATION.md)\n"
				+ new Dump(settings).dumpToString(root);
	}

	private static Map<String, Object> position(MapPosition position) {
		Map<String, Object> out = new LinkedHashMap<>();
		out.put("x", position.x());
		out.put("y", position.y());
		out.put("z", position.z());
		return out;
	}

	private static Map<String, Object> location(MapLocation location) {
		Map<String, Object> out = new LinkedHashMap<>();
		out.put("x", round(location.x()));
		out.put("y", round(location.y()));
		out.put("z", round(location.z()));
		out.put("yaw", (double) Math.round(location.yaw() * 10f) / 10.0);
		out.put("pitch", (double) Math.round(location.pitch() * 10f) / 10.0);
		return out;
	}

	private static double round(double value) {
		return Math.round(value * 1000.0) / 1000.0;
	}

	private static Object root(MapFile file, String text, List<ValidationIssue> issues) {
		String name = file.fileName();
		if (text == null) {
			issues.add(ValidationIssue.error(name, "", "fichier de carte absent"));
			return null;
		}
		Object document;
		try {
			LoadSettings settings = LoadSettings.builder()
					.setLabel(name)
					.setAllowDuplicateKeys(false)
					.setMaxAliasesForCollections(10)
					.setCodePointLimit(MAX_FILE_CODE_POINTS)
					.build();
			document = new Load(settings).loadFromString(text);
		} catch (YamlEngineException exception) {
			String message = exception.getMessage() == null ? "erreur inconnue" : exception.getMessage().split("\n", 2)[0];
			issues.add(ValidationIssue.error(name, "", "syntaxe YAML invalide : " + message));
			return null;
		}
		if (!(document instanceof Map<?, ?> top) || !top.containsKey(file.rootKey())) {
			issues.add(ValidationIssue.error(name, "", "le fichier doit contenir la section « " + file.rootKey() + " »"));
			return null;
		}
		Object section = top.get(file.rootKey());
		return section == null ? List.of() : section;
	}

	private static List<Reader> entries(MapFile file, Map<MapFile, String> sources, List<ValidationIssue> issues) {
		Object section = root(file, sources.get(file), issues);
		if (section == null) {
			return List.of();
		}
		if (!(section instanceof List<?> list)) {
			issues.add(ValidationIssue.error(file.fileName(), file.rootKey(), "liste attendue"));
			return List.of();
		}
		List<Reader> readers = new ArrayList<>();
		for (int index = 0; index < list.size(); index++) {
			String path = file.rootKey() + "[" + index + "]";
			Map<String, Object> values = asMap(list.get(index), file.fileName(), path, issues);
			if (values != null) {
				readers.add(new Reader(file.fileName(), path, values, issues));
			}
		}
		return readers;
	}

	private static Map<String, Object> asMap(Object raw, String file, String path, List<ValidationIssue> issues) {
		if (!(raw instanceof Map<?, ?> map)) {
			issues.add(ValidationIssue.error(file, path, "section attendue"));
			return null;
		}
		Map<String, Object> result = new LinkedHashMap<>();
		map.forEach((key, value) -> result.put(String.valueOf(key), value));
		return result;
	}

	/** Path-aware accessors over one YAML mapping. */
	private static final class Reader {
		private final String file;
		private final String path;
		private final Map<String, Object> values;
		private final List<ValidationIssue> issues;

		Reader(String file, String path, Map<String, Object> values, List<ValidationIssue> issues) {
			this.file = file;
			this.path = path;
			this.values = values == null ? Map.of() : values;
			this.issues = issues;
		}

		private String at(String key) {
			return path + "." + key;
		}

		void error(String key, String message) {
			issues.add(ValidationIssue.error(file, at(key), message));
		}

		void reportUnknown(Set<String> known) {
			for (String key : values.keySet()) {
				if (!known.contains(key)) {
					issues.add(ValidationIssue.warning(file, at(key), "clé inconnue, ignorée"));
				}
			}
		}

		String requiredId() {
			String id = requiredString("id");
			if (id != null && !MapIds.isValid(id)) {
				error("id", "identifiant invalide « " + id + " » : " + MapIds.RULE);
				return null;
			}
			return id;
		}

		String requiredString(String key) {
			Object value = values.get(key);
			if (value == null) {
				error(key, "valeur obligatoire absente");
				return null;
			}
			if (!(value instanceof String text) || text.isBlank()) {
				error(key, "texte attendu, reçu : " + value);
				return null;
			}
			return text;
		}

		String optionalString(String key) {
			Object value = values.get(key);
			if (value == null) {
				return null;
			}
			if (!(value instanceof String text) || text.isBlank()) {
				error(key, "texte attendu, reçu : " + value);
				return null;
			}
			return text;
		}

		String optionalStringOr(String key, String fallback) {
			String value = optionalString(key);
			return value == null ? fallback : value;
		}

		boolean optionalBoolean(String key, boolean fallback) {
			Object value = values.get(key);
			if (value == null) {
				return fallback;
			}
			if (value instanceof Boolean bool) {
				return bool;
			}
			error(key, "true ou false attendu, reçu : " + value);
			return fallback;
		}

		<E extends Enum<E>> E requiredEnum(String key, Class<E> type) {
			String text = requiredString(key);
			if (text == null) {
				return null;
			}
			for (E constant : type.getEnumConstants()) {
				if (constant.name().equals(text)) {
					return constant;
				}
			}
			StringBuilder allowed = new StringBuilder();
			for (E constant : type.getEnumConstants()) {
				allowed.append(allowed.isEmpty() ? "" : ", ").append(constant.name());
			}
			error(key, "valeur inconnue « " + text + " », valeurs possibles : " + allowed);
			return null;
		}

		BlockBox requiredBox() {
			MapPosition min = requiredPosition("min");
			MapPosition max = requiredPosition("max");
			return min == null || max == null ? null : BlockBox.of(min, max);
		}

		MapPosition requiredPosition(String key) {
			Reader child = child(key, true);
			if (child == null) {
				return null;
			}
			Integer x = child.integer("x");
			Integer y = child.integer("y");
			Integer z = child.integer("z");
			child.reportUnknown(Set.of("x", "y", "z"));
			return x == null || y == null || z == null ? null : new MapPosition(x, y, z);
		}

		MapLocation requiredLocation(String key) {
			Reader child = child(key, true);
			return child == null ? null : child.location();
		}

		MapLocation optionalLocation(String key) {
			Reader child = child(key, false);
			return child == null ? null : child.location();
		}

		private MapLocation location() {
			Double x = decimal("x", true);
			Double y = decimal("y", true);
			Double z = decimal("z", true);
			Double yaw = decimal("yaw", false);
			Double pitch = decimal("pitch", false);
			reportUnknown(Set.of("x", "y", "z", "yaw", "pitch"));
			if (x == null || y == null || z == null) {
				return null;
			}
			return new MapLocation(x, y, z, yaw == null ? 0f : yaw.floatValue(), pitch == null ? 0f : pitch.floatValue());
		}

		private Reader child(String key, boolean required) {
			Object value = values.get(key);
			if (value == null) {
				if (required) {
					error(key, "valeur obligatoire absente");
				}
				return null;
			}
			Map<String, Object> map = asMap(value, file, at(key), issues);
			return map == null ? null : new Reader(file, at(key), map, issues);
		}

		private Integer integer(String key) {
			Object value = values.get(key);
			if (value instanceof Integer || value instanceof Long) {
				long number = ((Number) value).longValue();
				if (Math.abs(number) <= MapIds.MAX_HORIZONTAL_COORDINATE) {
					return (int) number;
				}
			}
			error(key, value == null ? "valeur obligatoire absente" : "coordonnée entière invalide : " + value);
			return null;
		}

		private Double decimal(String key, boolean required) {
			Object value = values.get(key);
			if (value == null) {
				if (required) {
					error(key, "valeur obligatoire absente");
				}
				return null;
			}
			if (value instanceof Number number && Double.isFinite(number.doubleValue())
					&& Math.abs(number.doubleValue()) <= MapIds.MAX_HORIZONTAL_COORDINATE) {
				return number.doubleValue();
			}
			error(key, "nombre invalide : " + value);
			return null;
		}
	}
}
