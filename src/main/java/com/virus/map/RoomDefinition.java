package com.virus.map;

/**
 * {@code ROOM} level of the hierarchy. A bedroom ({@code bedroom = true}) is a personal room that
 * can be assigned to a player; it needs a spawn and at least one controllable door.
 *
 * @param areaId parent area, or null when the room belongs to no area (warning)
 * @param spawn  where its occupant is teleported, required for bedrooms
 */
public record RoomDefinition(String id, String name, String areaId, BlockBox bounds, boolean bedroom, MapLocation spawn) {
	public RoomDefinition withArea(String newAreaId) {
		return new RoomDefinition(id, name, newAreaId, bounds, bedroom, spawn);
	}

	public RoomDefinition withBounds(BlockBox newBounds) {
		return new RoomDefinition(id, name, areaId, newBounds, bedroom, spawn);
	}

	public RoomDefinition withBedroom(boolean newBedroom) {
		return new RoomDefinition(id, name, areaId, bounds, newBedroom, spawn);
	}

	public RoomDefinition withSpawn(MapLocation newSpawn) {
		return new RoomDefinition(id, name, areaId, bounds, bedroom, newSpawn);
	}

	public RoomDefinition withName(String newName) {
		return new RoomDefinition(id, newName, areaId, bounds, bedroom, spawn);
	}
}
