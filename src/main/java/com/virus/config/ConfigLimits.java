package com.virus.config;

/**
 * Bounds and fixed values taken from the documentation. Do not change a value here without
 * changing the referenced document first.
 */
public final class ConfigLimits {
	private ConfigLimits() {
	}

	/** ADR-004: a single active game per server. */
	public static final int MAX_ACTIVE_SESSIONS = 1;

	/** GAME_CONFIGURATION §8: 8 to 12 players, not editable by the host. */
	public static final int MIN_PLAYERS = 8;
	public static final int MAX_PLAYERS = 12;

	/** GAME_CONFIGURATION §8: day 5 to 7 minutes. */
	public static final int DAY_MIN_SECONDS = 300;
	public static final int DAY_MAX_SECONDS = 420;

	/** GAME_CONFIGURATION §8: night 30 seconds to 3 minutes. */
	public static final int NIGHT_MIN_SECONDS = 30;
	public static final int NIGHT_MAX_SECONDS = 180;

	/** GAME_CONFIGURATION §8: announcements last 15 s, fixed. */
	public static final int ANNOUNCEMENT_SECONDS = 15;

	/** GAME_CONFIGURATION §8: role reveal confirmation timeout 30 to 120 seconds. */
	public static final int REVEAL_CONFIRMATION_MIN_SECONDS = 30;
	public static final int REVEAL_CONFIRMATION_MAX_SECONDS = 120;

	/** GAME_CONFIGURATION §8: proximity voice range 16 blocks, fixed. */
	public static final int PROXIMITY_RANGE_BLOCKS = 16;

	/** GAME_CONFIGURATION §11 / DECISION_REGISTER: clock snapshot every 30 s. */
	public static final int DECIDED_SNAPSHOT_INTERVAL_SECONDS = 30;

	/** GAMEPLAY_SYSTEMS §18 (request of 2026-12-18): a list of 12 roleplay skins, one per player. */
	public static final int SKIN_COUNT = 12;
}
