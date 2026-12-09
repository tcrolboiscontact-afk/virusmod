package com.virus.lobby;

import static org.junit.jupiter.api.Assertions.*;

import com.virus.map.TestMaps;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class BedroomAssignmentServiceTest {
	private static List<LobbyMember> players(int count) {
		List<LobbyMember> players = new ArrayList<>();
		for (int i = 0; i < count; i++) {
			players.add(new LobbyMember(UUID.randomUUID(), "p" + i, false, i));
		}
		return players;
	}

	@Test
	void everyPlayerGetsADistinctBedroom() {
		Map<UUID, String> assignment = new BedroomAssignmentService(new Random(1)).assign(players(12), TestMaps.valid(12));
		assertEquals(12, assignment.size());
		assertEquals(12, new HashSet<>(assignment.values()).size());
	}

	@Test
	void assignmentIsRandom() {
		List<LobbyMember> players = players(8);
		BedroomAssignmentService service = new BedroomAssignmentService(new Random(7));
		var first = service.assign(players, TestMaps.valid(12));
		boolean changed = false;
		for (int i = 0; i < 20 && !changed; i++) {
			changed = !service.assign(players, TestMaps.valid(12)).equals(first);
		}
		assertTrue(changed);
	}

	@Test
	void refusesWhenBedroomsAreMissing() {
		assertThrows(IllegalStateException.class,
				() -> new BedroomAssignmentService(new Random(1)).assign(players(9), TestMaps.valid(8)));
	}
}
