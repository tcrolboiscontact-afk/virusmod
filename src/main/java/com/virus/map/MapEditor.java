package com.virus.map;

import com.virus.map.MapService.EditResult;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Edit operations behind the {@code /virus area|room|marker} commands. Each operation checks its
 * input, then changes the in-memory map through {@link MapService#edit}; nothing is written until
 * {@code /virus map save}.
 */
public final class MapEditor {
	private final MapService service;

	public MapEditor(MapService service) {
		this.service = service;
	}

	private MapDefinition map() {
		return service.current();
	}

	private Optional<String> checkNewId(String id) {
		if (!MapIds.isValid(id)) {
			return Optional.of("Identifiant invalide « " + id + " » : " + MapIds.RULE + ".");
		}
		if (map().idExists(id)) {
			return Optional.of("L'identifiant « " + id + " » existe déjà.");
		}
		return Optional.empty();
	}

	private Optional<String> checkRoom(String roomId) {
		if (roomId != null && map().room(roomId).isEmpty()) {
			return Optional.of("Pièce inconnue : " + roomId + ".");
		}
		return Optional.empty();
	}

	public EditResult setGatheringPoint(MapLocation location) {
		return done(service.edit(map -> map.withGatheringPoint(location)), "Point de rassemblement défini.");
	}

	public EditResult createArea(String id, String name, BlockBox bounds) {
		Optional<String> problem = checkNewId(id);
		if (problem.isPresent()) {
			return EditResult.refused(problem.get());
		}
		AreaDefinition area = new AreaDefinition(id, name == null ? id : name, bounds);
		return done(service.edit(map -> map.withAreas(append(map.areas(), area))), "Zone " + id + " créée.");
	}

	public EditResult createRoom(String id, BlockBox bounds, boolean bedroom) {
		Optional<String> problem = checkNewId(id);
		if (problem.isPresent()) {
			return EditResult.refused(problem.get());
		}
		String areaId = map().areas().stream().filter(area -> area.bounds().contains(bounds))
				.map(AreaDefinition::id).findFirst().orElse(null);
		RoomDefinition room = new RoomDefinition(id, id, areaId, bounds, bedroom, null);
		return done(service.edit(map -> map.withRooms(append(map.rooms(), room))),
				(bedroom ? "Chambre " : "Pièce ") + id + " créée" + (areaId == null ? "." : " dans la zone " + areaId + "."));
	}

	public EditResult editRoom(String id, java.util.function.UnaryOperator<RoomDefinition> change, String message) {
		Optional<RoomDefinition> room = map().room(id);
		if (room.isEmpty()) {
			return EditResult.refused("Pièce inconnue : " + id + ".");
		}
		RoomDefinition updated = change.apply(room.get());
		if (updated.areaId() != null && map().area(updated.areaId()).isEmpty()) {
			return EditResult.refused("Zone inconnue : " + updated.areaId() + ".");
		}
		return done(service.edit(map -> map.withRooms(MapService.upsert(map.rooms(), updated, RoomDefinition::id))), message);
	}

	/**
	 * Creates a marker of any type. DOOR uses {@code block}, every other type uses {@code location}.
	 */
	public EditResult createMarker(MarkerType type, String id, TerminalType terminalType, MapLocation location, MapPosition block) {
		Optional<String> problem = checkNewId(id);
		if (problem.isPresent()) {
			return EditResult.refused(problem.get());
		}
		if (type == MarkerType.TERMINAL && terminalType == null) {
			return EditResult.refused("Un terminal exige un sous-type : JOURNALIST, LAB, MEDICAL, CLONING_CELL ou CAMERA_MONITOR.");
		}
		if (type != MarkerType.TERMINAL && terminalType != null) {
			return EditResult.refused("Seuls les terminaux ont un sous-type.");
		}
		String roomId = roomAt(type == MarkerType.DOOR ? block : location.blockPosition());
		String message = type + " " + id + " créé" + (roomId == null ? "." : " dans la pièce " + roomId + ".");
		return switch (type) {
			case DOOR -> done(service.edit(map -> map.withDoors(append(map.doors(), new DoorDefinition(id, block, roomId)))), message);
			case TELEPORT -> done(service.edit(map -> map.withTeleports(append(map.teleports(),
					new TeleportDefinition(id, location, roomId)))), message);
			default -> done(service.edit(map -> map.withMarkers(append(map.markers(),
					new MarkerDefinition(id, type, terminalType, location, roomId)))), message);
		};
	}

	public EditResult removeMarker(String id) {
		MapDefinition map = map();
		if (map.marker(id).isPresent()) {
			return done(service.edit(m -> m.withMarkers(m.markers().stream().filter(x -> !x.id().equals(id)).toList())), "Marqueur " + id + " supprimé.");
		}
		if (map.door(id).isPresent()) {
			return done(service.edit(m -> m.withDoors(m.doors().stream().filter(x -> !x.id().equals(id)).toList())), "Porte " + id + " supprimée.");
		}
		if (map.teleport(id).isPresent()) {
			return done(service.edit(m -> m.withTeleports(m.teleports().stream().filter(x -> !x.id().equals(id)).toList())), "Téléportation " + id + " supprimée.");
		}
		return EditResult.refused("Marqueur inconnu : " + id + ".");
	}

	/** Moves a marker; DOOR uses {@code block}, every other type uses {@code location}. */
	public EditResult moveMarker(String id, MapLocation location, MapPosition block) {
		MapDefinition map = map();
		if (map.marker(id).isPresent()) {
			return done(service.edit(m -> m.withMarkers(MapService.upsert(m.markers(), m.marker(id).orElseThrow().withLocation(location), MarkerDefinition::id))), "Marqueur " + id + " déplacé.");
		}
		if (map.door(id).isPresent()) {
			return done(service.edit(m -> m.withDoors(MapService.upsert(m.doors(), m.door(id).orElseThrow().withPosition(block), DoorDefinition::id))), "Porte " + id + " déplacée.");
		}
		if (map.teleport(id).isPresent()) {
			return done(service.edit(m -> m.withTeleports(MapService.upsert(m.teleports(), m.teleport(id).orElseThrow().withDestination(location), TeleportDefinition::id))), "Téléportation " + id + " déplacée.");
		}
		return EditResult.refused("Marqueur inconnu : " + id + ".");
	}

	/** @param roomId null to detach */
	public EditResult setMarkerRoom(String id, String roomId) {
		Optional<String> problem = checkRoom(roomId);
		if (problem.isPresent()) {
			return EditResult.refused(problem.get());
		}
		MapDefinition map = map();
		String message = "Marqueur " + id + (roomId == null ? " détaché de sa pièce." : " rattaché à " + roomId + ".");
		if (map.marker(id).isPresent()) {
			return done(service.edit(m -> m.withMarkers(MapService.upsert(m.markers(), m.marker(id).orElseThrow().withRoom(roomId), MarkerDefinition::id))), message);
		}
		if (map.door(id).isPresent()) {
			return done(service.edit(m -> m.withDoors(MapService.upsert(m.doors(), m.door(id).orElseThrow().withRoom(roomId), DoorDefinition::id))), message);
		}
		if (map.teleport(id).isPresent()) {
			return done(service.edit(m -> m.withTeleports(MapService.upsert(m.teleports(), m.teleport(id).orElseThrow().withRoom(roomId), TeleportDefinition::id))), message);
		}
		return EditResult.refused("Marqueur inconnu : " + id + ".");
	}

	/** Smallest room containing the position, or null. */
	public String roomAt(MapPosition position) {
		return map().rooms().stream().filter(room -> room.bounds().contains(position))
				.min((a, b) -> Long.compare(a.bounds().volume(), b.bounds().volume()))
				.map(RoomDefinition::id).orElse(null);
	}

	private static EditResult done(EditResult result, String message) {
		return result.success() ? EditResult.ok(message) : result;
	}

	private static <T> List<T> append(List<T> list, T value) {
		List<T> result = new ArrayList<>(list);
		result.add(value);
		return result;
	}
}
