package com.virus.game;

/** Phases of a game (GAME_FLOW §3 to §8). Night N comes before day N. */
public enum GamePhase {
	/** Private role reveal, until everyone confirmed or the timeout expired. */
	REVEAL,
	/** Public introduction, can be skipped by a host. */
	INTRODUCTION,
	NIGHT,
	DAY,
	/** End-of-day announcements, then the next night. */
	ANNOUNCEMENTS,
	/** Final screen after a victory (GAME_FLOW §9: 15 s), then cleanup and return to the lobby. */
	FINISHED
}
