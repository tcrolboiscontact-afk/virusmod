package com.virus.ui;

import com.virus.game.GamePhase;
import com.virus.game.GameSession;
import com.virus.game.SessionPlayer;
import java.util.Optional;
import java.util.UUID;

/**
 * What one player's HUD shows (UI_UX_SPECIFICATION §3): day, virtual hour, phase and a discreet
 * progress. Holds no secret.
 *
 * @param progress       elapsed fraction of the phase, 0 to 1
 * @param phoneAvailable phone usable now (decision 2026-12-09: from the first night, all the time except during a pause)
 */
public record HudSnapshot(int day, String phaseLabel, String virtualTime, double progress, long remainingSeconds,
		boolean paused, boolean spectator, boolean phoneAvailable) {

	public static HudSnapshot of(GameSession session, UUID viewer, long phaseMillis, long remainingMillis, boolean paused) {
		GamePhase phase = session.phase();
		double progress = phaseMillis <= 0 ? 0 : 1.0 - (double) remainingMillis / phaseMillis;
		Optional<SessionPlayer> player = session.player(viewer);
		boolean spectator = player.map(p -> !p.alive()).orElse(true);
		boolean phone = !spectator && !paused
				&& (phase == GamePhase.NIGHT || phase == GamePhase.DAY || phase == GamePhase.ANNOUNCEMENTS);
		return new HudSnapshot(session.day(), label(phase, session.day()), VirtualClock.format(phase, progress),
				Math.max(0, Math.min(1, progress)), (remainingMillis + 999) / 1000, paused, spectator, phone);
	}

	public static String label(GamePhase phase, int day) {
		return switch (phase) {
			case REVEAL -> "Révélation";
			case INTRODUCTION -> "Introduction";
			case NIGHT -> "Nuit " + day;
			case DAY -> "Jour " + day;
			case ANNOUNCEMENTS -> "Annonces";
			case FINISHED -> "Fin de partie";
		};
	}
}
