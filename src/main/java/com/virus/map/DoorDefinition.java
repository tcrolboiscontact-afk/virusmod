package com.virus.map;

/**
 * Door stored in {@code doors.yml} (marker type DOOR).
 *
 * @param position block of the door (lower half for vanilla doors)
 * @param roomId   room the door closes, required for bedroom doors
 */
public record DoorDefinition(String id, MapPosition position, String roomId) {
	public DoorDefinition withPosition(MapPosition newPosition) {
		return new DoorDefinition(id, newPosition, roomId);
	}

	public DoorDefinition withRoom(String newRoomId) {
		return new DoorDefinition(id, position, newRoomId);
	}
}
