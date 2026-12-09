package com.virus.game;

import static org.junit.jupiter.api.Assertions.*;

import com.virus.lobby.LobbyMember;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class RoleAssignmentServiceTest {
	static List<LobbyMember> members(int count) {
		List<LobbyMember> members = new ArrayList<>();
		for (int i = 0; i < count; i++) {
			members.add(new LobbyMember(UUID.randomUUID(), "p" + i, false, i));
		}
		return members;
	}

	static Map<UUID, String> bedrooms(List<LobbyMember> members) {
		Map<UUID, String> bedrooms = new HashMap<>();
		for (int i = 0; i < members.size(); i++) {
			bedrooms.put(members.get(i).id(), "bedroom_" + i);
		}
		return bedrooms;
	}

	@Test
	void compositionTableMatchesTheRules() {
		int[][] expected = {
				// players, terrorists, citizens, researchers, journalist, vigilante, fanatic
				{8, 2, 2, 2, 1, 1, 0}, {9, 2, 2, 2, 1, 1, 1}, {10, 2, 3, 2, 1, 1, 1}, {11, 2, 4, 2, 1, 1, 1}, {12, 2, 5, 2, 1, 1, 1}};
		for (int[] row : expected) {
			Map<Role, Integer> composition = RoleComposition.forPlayers(row[0]);
			assertEquals(row[1], composition.get(Role.TERRORIST));
			assertEquals(row[2], composition.get(Role.ORDINARY_CITIZEN));
			assertEquals(row[3], composition.get(Role.RESEARCHER));
			assertEquals(row[4], composition.get(Role.JOURNALIST));
			assertEquals(row[5], composition.get(Role.VIGILANTE));
			assertEquals(row[6], composition.get(Role.FANATIC));
			assertEquals(row[0], composition.values().stream().mapToInt(Integer::intValue).sum());
		}
		assertThrows(IllegalArgumentException.class, () -> RoleComposition.forPlayers(13));
	}

	@Test
	void everyPlayerGetsARoleAUniqueNumberAndTheirBedroom() {
		for (int count = 8; count <= 12; count++) {
			List<LobbyMember> members = members(count);
			List<SessionPlayer> players = new RoleAssignmentService(new Random(count)).assign(members, bedrooms(members));
			assertEquals(count, players.size());
			Set<Integer> numbers = players.stream().map(SessionPlayer::number).collect(Collectors.toSet());
			assertEquals(count, numbers.size());
			assertTrue(numbers.stream().allMatch(n -> n >= 1 && n <= players.size()));

			Map<Role, Integer> counted = new EnumMap<>(Role.class);
			players.forEach(p -> counted.merge(p.role(), 1, Integer::sum));
			Map<Role, Integer> expected = new EnumMap<>(RoleComposition.forPlayers(count));
			expected.values().removeIf(v -> v == 0);
			assertEquals(expected, counted);

			List<SessionPlayer> carriers = players.stream().filter(SessionPlayer::antibodyCarrier).toList();
			assertEquals(1, carriers.size());
			assertEquals(Role.ORDINARY_CITIZEN, carriers.get(0).role());
			players.forEach(p -> assertTrue(p.bedroomId().startsWith("bedroom_")));
			assertTrue(players.stream().allMatch(p -> p.alive() && p.connected() && !p.revealConfirmed()));
		}
	}

	@Test
	void developmentGamesBelowEightKeepTheCoreRoles() {
		List<LobbyMember> members = members(3);
		List<SessionPlayer> players = new RoleAssignmentService(new Random(1)).assign(members, bedrooms(members));
		assertEquals(Set.of(Role.TERRORIST, Role.ORDINARY_CITIZEN, Role.RESEARCHER),
				players.stream().map(SessionPlayer::role).collect(Collectors.toSet()));
	}
}
