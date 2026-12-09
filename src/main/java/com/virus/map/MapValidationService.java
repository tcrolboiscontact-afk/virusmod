package com.virus.map;

import com.virus.config.ValidationIssue;
import com.virus.config.ValidationReport;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Map checks of MAP_SPECIFICATION §10. Errors block game launch, warnings are shown to the host.
 * Player-count dependent checks (enough bedrooms for the players present) are done at launch.
 */
public final class MapValidationService {
	/** GAME_CONFIGURATION §8: at least 8 players, so at least 8 bedrooms. */
	public static final int MIN_BEDROOMS = 8;
	/** GAME_CONFIGURATION §8: up to 12 players. */
	public static final int MAX_BEDROOMS_NEEDED = 12;

	private static final String MAP = MapFile.MAP.fileName();
	private static final String AREAS = MapFile.AREAS.fileName();
	private static final String ROOMS = MapFile.ROOMS.fileName();
	private static final String MARKERS = MapFile.MARKERS.fileName();
	private static final String DOORS = MapFile.DOORS.fileName();
	private static final String TELEPORTS = MapFile.TELEPORTS.fileName();

	public ValidationReport validate(MapDefinition map, WorldInspector world) {
		List<ValidationIssue> issues = new ArrayList<>();

		boolean worldOk = world.worldExists(map.worldId());
		if (!worldOk) {
			issues.add(ValidationIssue.error(MAP, "map.world", "monde introuvable : " + map.worldId()));
		}
		if (map.gatheringPoint() == null) {
			issues.add(ValidationIssue.error(MAP, "map.gathering_point", "point de rassemblement non configuré"));
		}

		checkDuplicateIds(map, issues);
		checkReferences(map, issues);
		checkBedrooms(map, world, worldOk, issues);
		checkTerminals(map, issues);
		if (worldOk) {
			checkCoordinates(map, world, issues);
		}
		checkOverlapsAndHierarchy(map, issues);
		return new ValidationReport(issues);
	}

	private static void checkDuplicateIds(MapDefinition map, List<ValidationIssue> issues) {
		Set<String> seen = new HashSet<>();
		Set<String> reported = new HashSet<>();
		map.allIds().forEach(id -> {
			if (!seen.add(id) && reported.add(id)) {
				issues.add(ValidationIssue.error(MAP, "", "identifiant en double : " + id));
			}
		});
	}

	private static void checkReferences(MapDefinition map, List<ValidationIssue> issues) {
		for (RoomDefinition room : map.rooms()) {
			if (room.areaId() == null) {
				issues.add(ValidationIssue.warning(ROOMS, room.id(), "pièce sans zone"));
			} else if (map.area(room.areaId()).isEmpty()) {
				issues.add(ValidationIssue.error(ROOMS, room.id() + ".area", "zone inconnue : " + room.areaId()));
			}
		}
		for (MarkerDefinition marker : map.markers()) {
			requireKnownRoom(map, MARKERS, marker.id(), marker.roomId(), issues);
		}
		for (DoorDefinition door : map.doors()) {
			if (door.roomId() == null) {
				issues.add(ValidationIssue.warning(DOORS, door.id(), "porte rattachée à aucune pièce (inutilisée)"));
			}
			requireKnownRoom(map, DOORS, door.id(), door.roomId(), issues);
		}
		for (TeleportDefinition teleport : map.teleports()) {
			requireKnownRoom(map, TELEPORTS, teleport.id(), teleport.roomId(), issues);
		}
	}

	private static void requireKnownRoom(MapDefinition map, String file, String id, String roomId, List<ValidationIssue> issues) {
		if (roomId != null && map.room(roomId).isEmpty()) {
			issues.add(ValidationIssue.error(file, id + ".room", "pièce inconnue : " + roomId));
		}
	}

	private static void checkBedrooms(MapDefinition map, WorldInspector world, boolean worldOk, List<ValidationIssue> issues) {
		List<RoomDefinition> bedrooms = map.bedrooms();
		if (bedrooms.size() < MIN_BEDROOMS) {
			issues.add(ValidationIssue.error(ROOMS, "", "chambres insuffisantes : " + bedrooms.size()
					+ " (minimum " + MIN_BEDROOMS + ")"));
		} else if (bedrooms.size() < MAX_BEDROOMS_NEEDED) {
			issues.add(ValidationIssue.warning(ROOMS, "", bedrooms.size() + " chambres : parties limitées à "
					+ bedrooms.size() + " joueurs"));
		}
		for (RoomDefinition bedroom : bedrooms) {
			if (bedroom.spawn() == null) {
				issues.add(ValidationIssue.error(ROOMS, bedroom.id() + ".spawn", "spawn de chambre manquant"));
			} else if (!bedroom.bounds().contains(bedroom.spawn().blockPosition())) {
				issues.add(ValidationIssue.warning(ROOMS, bedroom.id() + ".spawn", "spawn hors des limites de la chambre"));
			}
			List<DoorDefinition> doors = map.doorsOf(bedroom.id());
			if (doors.isEmpty()) {
				issues.add(ValidationIssue.error(ROOMS, bedroom.id(), "chambre sans porte contrôlable"));
			}
			if (worldOk) {
				for (DoorDefinition door : doors) {
					if (world.doorSupport(map.worldId(), door.position()) != WorldInspector.DoorSupport.CONTROLLABLE) {
						issues.add(ValidationIssue.error(DOORS, door.id(), "porte de chambre non contrôlable en "
								+ format(door.position()) + " (porte, trappe ou portillon vanilla attendu)"));
					}
				}
			}
		}
	}

	private static void checkTerminals(MapDefinition map, List<ValidationIssue> issues) {
		Set<TerminalType> present = EnumSet.noneOf(TerminalType.class);
		boolean camera = false;
		for (MarkerDefinition marker : map.markers()) {
			if (marker.type() == MarkerType.TERMINAL) {
				present.add(marker.terminalType());
			}
			camera |= marker.type() == MarkerType.CAMERA;
		}
		for (TerminalType required : List.of(TerminalType.LAB, TerminalType.CLONING_CELL)) {
			if (!present.contains(required)) {
				issues.add(ValidationIssue.error(MARKERS, "", "terminal " + required + " obligatoire absent"));
			}
		}
		for (TerminalType optional : List.of(TerminalType.JOURNALIST, TerminalType.MEDICAL, TerminalType.CAMERA_MONITOR)) {
			if (!present.contains(optional)) {
				issues.add(ValidationIssue.warning(MARKERS, "", "terminal " + optional + " absent"));
			}
		}
		if (!camera) {
			issues.add(ValidationIssue.warning(MARKERS, "", "aucune caméra posée"));
		}
		if (camera && !present.contains(TerminalType.CAMERA_MONITOR)) {
			issues.add(ValidationIssue.warning(MARKERS, "", "caméras sans moniteur (CAMERA_MONITOR)"));
		}
	}

	private static void checkCoordinates(MapDefinition map, WorldInspector world, List<ValidationIssue> issues) {
		int minY = world.minY(map.worldId());
		int maxY = world.maxY(map.worldId());
		if (map.gatheringPoint() != null) {
			checkY(MAP, "map.gathering_point", map.gatheringPoint().blockPosition(), minY, maxY, issues);
		}
		map.areas().forEach(area -> checkBox(AREAS, area.id(), area.bounds(), minY, maxY, issues));
		map.rooms().forEach(room -> {
			checkBox(ROOMS, room.id(), room.bounds(), minY, maxY, issues);
			if (room.spawn() != null) {
				checkY(ROOMS, room.id() + ".spawn", room.spawn().blockPosition(), minY, maxY, issues);
			}
		});
		map.markers().forEach(marker -> checkY(MARKERS, marker.id(), marker.location().blockPosition(), minY, maxY, issues));
		map.doors().forEach(door -> checkY(DOORS, door.id(), door.position(), minY, maxY, issues));
		map.teleports().forEach(teleport -> checkY(TELEPORTS, teleport.id(), teleport.destination().blockPosition(), minY, maxY, issues));
	}

	private static void checkBox(String file, String id, BlockBox box, int minY, int maxY, List<ValidationIssue> issues) {
		checkY(file, id + ".min", box.min(), minY, maxY, issues);
		checkY(file, id + ".max", box.max(), minY, maxY, issues);
	}

	private static void checkY(String file, String path, MapPosition position, int minY, int maxY, List<ValidationIssue> issues) {
		if (position.y() < minY || position.y() > maxY) {
			issues.add(ValidationIssue.error(file, path, "coordonnée Y hors du monde (" + minY + " à " + maxY
					+ ") : " + position.y()));
		}
	}

	private static void checkOverlapsAndHierarchy(MapDefinition map, List<ValidationIssue> issues) {
		List<RoomDefinition> rooms = map.rooms();
		for (int i = 0; i < rooms.size(); i++) {
			for (int j = i + 1; j < rooms.size(); j++) {
				if (rooms.get(i).bounds().intersects(rooms.get(j).bounds())) {
					issues.add(ValidationIssue.warning(ROOMS, rooms.get(i).id(),
							"chevauche la pièce " + rooms.get(j).id()));
				}
			}
			RoomDefinition room = rooms.get(i);
			if (room.areaId() != null) {
				map.area(room.areaId()).filter(area -> !area.bounds().contains(room.bounds())).ifPresent(area ->
						issues.add(ValidationIssue.warning(ROOMS, room.id(), "dépasse les limites de la zone " + area.id())));
			}
		}
		List<AreaDefinition> areas = map.areas();
		for (int i = 0; i < areas.size(); i++) {
			for (int j = i + 1; j < areas.size(); j++) {
				if (areas.get(i).bounds().intersects(areas.get(j).bounds())) {
					issues.add(ValidationIssue.warning(AREAS, areas.get(i).id(), "chevauche la zone " + areas.get(j).id()));
				}
			}
		}
	}

	static String format(MapPosition position) {
		return position.x() + " " + position.y() + " " + position.z();
	}
}
