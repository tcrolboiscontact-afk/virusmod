package com.virus.map;

/** Read-only view of the Minecraft worlds, implemented by the Fabric adapter and by test fakes. */
public interface WorldInspector {
	boolean worldExists(String worldId);

	/** Lowest buildable Y of the world (inclusive). */
	int minY(String worldId);

	/** Highest buildable Y of the world (inclusive). */
	int maxY(String worldId);

	DoorSupport doorSupport(String worldId, MapPosition position);

	/** Result of checking whether the mod can open, close and lock a door block. */
	enum DoorSupport {
		/** Vanilla door, trapdoor or fence gate. */
		CONTROLLABLE,
		/** No supported door block at this position. */
		NOT_A_DOOR
	}
}
