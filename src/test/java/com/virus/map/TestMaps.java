package com.virus.map;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Valid map fixtures and a fake world for tests. */
public final class TestMaps {
	private TestMaps() {
	}

	/** A valid map with {@code bedroomCount} bedrooms along the X axis, one door each, and all terminals. */
	public static MapDefinition valid(int bedroomCount) {
		List<RoomDefinition> rooms = new ArrayList<>();
		List<DoorDefinition> doors = new ArrayList<>();
		for (int i = 0; i < bedroomCount; i++) {
			int x = i * 10;
			rooms.add(new RoomDefinition("bedroom_" + i, "Chambre " + i, "house",
					BlockBox.of(new MapPosition(x, 64, 0), new MapPosition(x + 5, 68, 5)), true,
					new MapLocation(x + 2.5, 64, 2.5, 0, 0)));
			doors.add(new DoorDefinition("door_" + i, new MapPosition(x, 64, 3), "bedroom_" + i));
		}
		rooms.add(new RoomDefinition("lab", "Laboratoire", "house",
				BlockBox.of(new MapPosition(0, 64, 20), new MapPosition(10, 68, 30)), false, null));
		List<MarkerDefinition> markers = List.of(
				terminal("lab_pc", TerminalType.LAB, 2, 22),
				terminal("cloning", TerminalType.CLONING_CELL, 4, 22),
				terminal("journalist_pc", TerminalType.JOURNALIST, 6, 22),
				terminal("medical", TerminalType.MEDICAL, 8, 22),
				terminal("monitors", TerminalType.CAMERA_MONITOR, 9, 22),
				new MarkerDefinition("camera_hall", MarkerType.CAMERA, null, new MapLocation(5, 66, 25, 90, 10), "lab"));
		return new MapDefinition("mansion", "Manoir", "minecraft:overworld", new MapLocation(5, 64, 40, 0, 0),
				List.of(new AreaDefinition("house", "Maison", BlockBox.of(new MapPosition(-10, 60, -10), new MapPosition(200, 80, 50)))),
				rooms, markers, doors,
				List.of(new TeleportDefinition("hall", new MapLocation(5, 64, 35, 0, 0), null)));
	}

	private static MarkerDefinition terminal(String id, TerminalType type, int x, int z) {
		return new MarkerDefinition(id, MarkerType.TERMINAL, type, new MapLocation(x, 64, z, 0, 0), "lab");
	}

	/** Overworld from Y -64 to 319, every door position registered as controllable. */
	public static FakeWorld world(MapDefinition map) {
		FakeWorld world = new FakeWorld();
		map.doors().forEach(door -> world.doors.add(door.position()));
		return world;
	}

	public static final class FakeWorld implements WorldInspector {
		public final Set<MapPosition> doors = new HashSet<>();
		public boolean exists = true;

		@Override
		public boolean worldExists(String worldId) {
			return exists && worldId.equals("minecraft:overworld");
		}

		@Override
		public int minY(String worldId) {
			return -64;
		}

		@Override
		public int maxY(String worldId) {
			return 319;
		}

		@Override
		public DoorSupport doorSupport(String worldId, MapPosition position) {
			return doors.contains(position) ? DoorSupport.CONTROLLABLE : DoorSupport.NOT_A_DOOR;
		}
	}
}
