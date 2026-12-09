package com.virus.game;

import static org.junit.jupiter.api.Assertions.*;

import com.virus.map.DoorDefinition;
import com.virus.map.MapDefinition;
import com.virus.map.MapPosition;
import com.virus.map.TestMaps;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class DoorLockPolicyTest {
	@Test
	void onlyBedroomDoorsAreLocked() {
		MapDefinition map = TestMaps.valid(8);
		List<DoorDefinition> doors = new ArrayList<>(map.doors());
		doors.add(new DoorDefinition("lab_door", new MapPosition(0, 64, 25), "lab"));
		doors.add(new DoorDefinition("loose", new MapPosition(1, 64, 25), null));
		var locked = DoorLockPolicy.bedroomDoors(map.withDoors(doors));
		assertEquals(8, locked.size());
		assertFalse(locked.contains(new MapPosition(0, 64, 25)));
	}

	@Test
	void doorsAreLockedOnlyAtNight() {
		assertFalse(DoorLockPolicy.doorsLocked(null));
	}
}
