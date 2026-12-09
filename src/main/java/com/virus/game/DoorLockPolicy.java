package com.virus.game;

import com.virus.map.DoorDefinition;
import com.virus.map.MapDefinition;
import com.virus.map.MapPosition;
import com.virus.map.RoomDefinition;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * GAME_RULES §4: bedroom doors are locked during the night and unlocked when it ends. Exit is
 * manual: doors are closed at nightfall but never opened by the mod.
 */
public final class DoorLockPolicy {
	private DoorLockPolicy() {
	}

	public static Set<MapPosition> bedroomDoors(MapDefinition map) {
		Set<String> bedrooms = map.bedrooms().stream().map(RoomDefinition::id).collect(Collectors.toSet());
		return map.doors().stream().filter(door -> door.roomId() != null && bedrooms.contains(door.roomId()))
				.map(DoorDefinition::position).collect(Collectors.toUnmodifiableSet());
	}

	public static boolean doorsLocked(GameSession session) {
		return session != null && session.phase() == GamePhase.NIGHT;
	}
}
