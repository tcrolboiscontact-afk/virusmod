package com.virus.game;

import com.virus.config.VirusConfig;

/** Durations frozen at launch: the host cannot change them during a game (GAME_CONFIGURATION §10). */
public record GameSettings(
		long revealMinimumMillis,
		long revealTimeoutMillis,
		long introductionMillis,
		long nightMillis,
		long dayMillis,
		long announcementMillis) {

	/** GAME_FLOW §9: final screen of 15 seconds. */
	public static final long FINAL_SCREEN_MILLIS = 15_000;

	public static GameSettings from(VirusConfig.GameplayConfig gameplay) {
		return new GameSettings(
				gameplay.roleReveal().minimumSeconds() * 1000L,
				gameplay.roleReveal().confirmationTimeoutSeconds() * 1000L,
				gameplay.publicIntroductionSeconds() * 1000L,
				gameplay.nightDurationSeconds() * 1000L,
				gameplay.dayDurationSeconds() * 1000L,
				gameplay.announcementDurationSeconds() * 1000L);
	}

	public long durationOf(GamePhase phase) {
		return switch (phase) {
			case REVEAL -> revealTimeoutMillis;
			case INTRODUCTION -> introductionMillis;
			case NIGHT -> nightMillis;
			case DAY -> dayMillis;
			case ANNOUNCEMENTS -> announcementMillis;
			case FINISHED -> FINAL_SCREEN_MILLIS;
		};
	}
}
