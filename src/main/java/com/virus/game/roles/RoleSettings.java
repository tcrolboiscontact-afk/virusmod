package com.virus.game.roles;

/** Fixed values of the role mechanics (phase 5). */
public final class RoleSettings {
	/** Distance to a terminal to use it and to keep a timed action running, in blocks. */
	public static final double TERMINAL_RANGE = 3.0;
	/** Distance between two players for a DNA sample or a sample transfer, in blocks. */
	public static final double PLAYER_RANGE = 3.0;
	/** Length of the journalist's investigation (ROLES_SPECIFICATION §4: 3 to 5 s; 4 s decided 2026-12-09). */
	public static final long TIMED_ACTION_MILLIS = 4_000;

	private RoleSettings() {
	}
}
