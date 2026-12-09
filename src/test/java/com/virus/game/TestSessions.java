package com.virus.game;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Builds sessions with fixed roles: player i (0-based) gets number i + 1. */
public final class TestSessions {
	private TestSessions() {
	}

	public static GameSession of(int carrierIndex, Role... roles) {
		List<SessionPlayer> players = new ArrayList<>();
		for (int i = 0; i < roles.length; i++) {
			players.add(new SessionPlayer(UUID.randomUUID(), "p" + (i + 1), i + 1, roles[i], i == carrierIndex,
					"bedroom_" + i, LifeState.ALIVE, ConnectionState.CONNECTED, true));
		}
		return new GameSession(UUID.randomUUID(), new GameSettings(10_000, 60_000, 30_000, 60_000, 360_000, 15_000), players, List.of());
	}

	/** Standard 9-player table: T, T, C(carrier), C, R, R, J, V, F in number order. */
	public static GameSession standard() {
		return of(2, Role.TERRORIST, Role.TERRORIST, Role.ORDINARY_CITIZEN, Role.ORDINARY_CITIZEN, Role.RESEARCHER,
				Role.RESEARCHER, Role.JOURNALIST, Role.VIGILANTE, Role.FANATIC);
	}

	public static UUID id(GameSession session, int number) {
		return session.playerByNumber(number).orElseThrow().id();
	}

	public static boolean alive(GameSession session, int number) {
		return session.playerByNumber(number).orElseThrow().alive();
	}

	/** Moves the session to {@code phase} of {@code day}. */
	public static void at(GameSession session, GamePhase phase, int day) {
		session.setPhase(phase, day);
	}

	public static void disconnect(GameSession session, int number) {
		session.update(session.playerByNumber(number).orElseThrow().withConnection(ConnectionState.DISCONNECTED));
	}
}
