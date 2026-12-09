package com.virus.map;

/**
 * Point marker stored in {@code markers.yml}: TERMINAL, CAMERA, OBJECT or SPAWN.
 *
 * @param terminalType required for TERMINAL, null otherwise
 * @param roomId       room the marker belongs to, optional
 */
public record MarkerDefinition(String id, MarkerType type, TerminalType terminalType, MapLocation location, String roomId) {
	public MarkerDefinition withLocation(MapLocation newLocation) {
		return new MarkerDefinition(id, type, terminalType, newLocation, roomId);
	}

	public MarkerDefinition withRoom(String newRoomId) {
		return new MarkerDefinition(id, type, terminalType, location, newRoomId);
	}
}
