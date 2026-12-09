package com.virus.map;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Complete configuration of the fixed map (ADR-005). Immutable: edits produce a new instance.
 *
 * @param worldId        dimension id, e.g. {@code minecraft:overworld}
 * @param gatheringPoint explicit gathering point (MAP_SPECIFICATION §4), null until configured
 */
public record MapDefinition(
		String id,
		String name,
		String worldId,
		MapLocation gatheringPoint,
		List<AreaDefinition> areas,
		List<RoomDefinition> rooms,
		List<MarkerDefinition> markers,
		List<DoorDefinition> doors,
		List<TeleportDefinition> teleports) {

	public MapDefinition {
		areas = List.copyOf(areas);
		rooms = List.copyOf(rooms);
		markers = List.copyOf(markers);
		doors = List.copyOf(doors);
		teleports = List.copyOf(teleports);
	}

	public static MapDefinition empty(String id) {
		return new MapDefinition(id, id, "minecraft:overworld", null, List.of(), List.of(), List.of(), List.of(), List.of());
	}

	public Optional<AreaDefinition> area(String areaId) {
		return areas.stream().filter(area -> area.id().equals(areaId)).findFirst();
	}

	public Optional<RoomDefinition> room(String roomId) {
		return rooms.stream().filter(room -> room.id().equals(roomId)).findFirst();
	}

	public Optional<MarkerDefinition> marker(String markerId) {
		return markers.stream().filter(marker -> marker.id().equals(markerId)).findFirst();
	}

	public Optional<DoorDefinition> door(String doorId) {
		return doors.stream().filter(door -> door.id().equals(doorId)).findFirst();
	}

	public Optional<TeleportDefinition> teleport(String teleportId) {
		return teleports.stream().filter(teleport -> teleport.id().equals(teleportId)).findFirst();
	}

	public List<RoomDefinition> bedrooms() {
		return rooms.stream().filter(RoomDefinition::bedroom).toList();
	}

	public List<DoorDefinition> doorsOf(String roomId) {
		return doors.stream().filter(door -> roomId.equals(door.roomId())).toList();
	}

	/** Every identifier used in the map, in file order (duplicates included). */
	public Stream<String> allIds() {
		return Stream.of(
				areas.stream().map(AreaDefinition::id),
				rooms.stream().map(RoomDefinition::id),
				markers.stream().map(MarkerDefinition::id),
				doors.stream().map(DoorDefinition::id),
				teleports.stream().map(TeleportDefinition::id)).flatMap(stream -> stream);
	}

	/**
	 * Destination for a test teleport: a teleport id, a room id (its spawn) or {@code gathering}.
	 */
	public Optional<MapLocation> destinationOf(String targetId) {
		if ("gathering".equals(targetId)) {
			return Optional.ofNullable(gatheringPoint);
		}
		Optional<MapLocation> teleport = teleport(targetId).map(TeleportDefinition::destination);
		if (teleport.isPresent()) {
			return teleport;
		}
		return room(targetId).map(RoomDefinition::spawn);
	}

	public boolean idExists(String candidate) {
		return allIds().anyMatch(candidate::equals);
	}

	public MapDefinition withGatheringPoint(MapLocation location) {
		return new MapDefinition(id, name, worldId, location, areas, rooms, markers, doors, teleports);
	}

	public MapDefinition withAreas(List<AreaDefinition> newAreas) {
		return new MapDefinition(id, name, worldId, gatheringPoint, newAreas, rooms, markers, doors, teleports);
	}

	public MapDefinition withRooms(List<RoomDefinition> newRooms) {
		return new MapDefinition(id, name, worldId, gatheringPoint, areas, newRooms, markers, doors, teleports);
	}

	public MapDefinition withMarkers(List<MarkerDefinition> newMarkers) {
		return new MapDefinition(id, name, worldId, gatheringPoint, areas, rooms, newMarkers, doors, teleports);
	}

	public MapDefinition withDoors(List<DoorDefinition> newDoors) {
		return new MapDefinition(id, name, worldId, gatheringPoint, areas, rooms, markers, newDoors, teleports);
	}

	public MapDefinition withTeleports(List<TeleportDefinition> newTeleports) {
		return new MapDefinition(id, name, worldId, gatheringPoint, areas, rooms, markers, doors, newTeleports);
	}
}
