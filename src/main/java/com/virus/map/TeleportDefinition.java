package com.virus.map;

/** Named teleport destination stored in {@code teleports.yml} (marker type TELEPORT). */
public record TeleportDefinition(String id, MapLocation destination, String roomId) {
	public TeleportDefinition withDestination(MapLocation newDestination) {
		return new TeleportDefinition(id, newDestination, roomId);
	}

	public TeleportDefinition withRoom(String newRoomId) {
		return new TeleportDefinition(id, destination, newRoomId);
	}
}
