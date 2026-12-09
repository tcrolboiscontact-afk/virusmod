package com.virus.game;

import com.virus.lobby.LobbyMember;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.stream.IntStream;

/**
 * GAME_FLOW §2 steps 4 to 7: roles from the fixed table, a secret antibody carrier among the
 * ordinary citizens, random numbers independent from roles, bedrooms from the launch plan.
 */
public final class RoleAssignmentService {
	private final Random random;

	public RoleAssignmentService(Random random) {
		this.random = random;
	}

	public List<SessionPlayer> assign(List<LobbyMember> participants, Map<UUID, String> bedrooms) {
		int count = participants.size();
		List<Role> roles = RoleComposition.roles(count);
		Collections.shuffle(roles, random);

		List<Integer> numbers = new ArrayList<>(IntStream.rangeClosed(1, count).boxed().toList());
		Collections.shuffle(numbers, random);

		List<Integer> citizens = IntStream.range(0, count).filter(i -> roles.get(i) == Role.ORDINARY_CITIZEN).boxed().toList();
		int carrier = citizens.isEmpty() ? -1 : citizens.get(random.nextInt(citizens.size()));

		List<SessionPlayer> players = new ArrayList<>();
		for (int i = 0; i < count; i++) {
			LobbyMember member = participants.get(i);
			players.add(new SessionPlayer(member.id(), member.name(), numbers.get(i), roles.get(i), i == carrier,
					bedrooms.get(member.id()), LifeState.ALIVE, ConnectionState.CONNECTED, false));
		}
		players.sort((a, b) -> Integer.compare(a.number(), b.number()));
		return players;
	}
}
