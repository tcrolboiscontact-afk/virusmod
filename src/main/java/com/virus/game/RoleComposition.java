package com.virus.game;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Fixed composition table of GAME_RULES §2. Not configurable by the host. */
public final class RoleComposition {
	private RoleComposition() {
	}

	public static Map<Role, Integer> forPlayers(int players) {
		if (players < 8 || players > 12) {
			throw new IllegalArgumentException("No composition for " + players + " players (8 to 12)");
		}
		Map<Role, Integer> composition = new EnumMap<>(Role.class);
		composition.put(Role.TERRORIST, 2);
		composition.put(Role.ORDINARY_CITIZEN, switch (players) {
			case 8, 9 -> 2;
			case 10 -> 3;
			case 11 -> 4;
			default -> 5;
		});
		composition.put(Role.RESEARCHER, 2);
		composition.put(Role.JOURNALIST, 1);
		composition.put(Role.VIGILANTE, 1);
		composition.put(Role.FANATIC, players >= 9 ? 1 : 0);
		return composition;
	}

	/**
	 * Roles for a test game below 8 players (development option only): the 8-player table cut
	 * down in this order of priority, so the core roles stay present.
	 */
	public static List<Role> forDevelopment(int players) {
		List<Role> priority = List.of(Role.TERRORIST, Role.ORDINARY_CITIZEN, Role.RESEARCHER, Role.JOURNALIST,
				Role.VIGILANTE, Role.TERRORIST, Role.RESEARCHER, Role.ORDINARY_CITIZEN);
		return new ArrayList<>(priority.subList(0, Math.max(0, Math.min(players, priority.size()))));
	}

	/** Flat, unshuffled list of the roles for {@code players} players. */
	public static List<Role> roles(int players) {
		if (players < 8) {
			return forDevelopment(players);
		}
		List<Role> roles = new ArrayList<>();
		forPlayers(players).forEach((role, count) -> roles.addAll(Collections.nCopies(count, role)));
		return roles;
	}
}
