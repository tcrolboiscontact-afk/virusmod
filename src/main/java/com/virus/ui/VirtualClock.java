package com.virus.ui;

import com.virus.game.GamePhase;

/**
 * Virtual hour shown on the HUD (UI_UX_SPECIFICATION §3): the day runs from 08:00 to 20:00,
 * the announcements stand at 20:00 and the night runs from 20:00 to 08:00.
 */
public final class VirtualClock {
	static final int DAY_START_MINUTES = 8 * 60;
	static final int DAY_END_MINUTES = 20 * 60;

	private VirtualClock() {
	}

	/** {@code progress} is the elapsed fraction of the phase, from 0 to 1. Empty text outside the cycle. */
	public static String format(GamePhase phase, double progress) {
		double p = Math.max(0, Math.min(1, progress));
		int minutes = switch (phase) {
			case DAY -> DAY_START_MINUTES + (int) ((DAY_END_MINUTES - DAY_START_MINUTES) * p);
			case ANNOUNCEMENTS -> DAY_END_MINUTES;
			case NIGHT -> DAY_END_MINUTES + (int) (12 * 60 * p);
			default -> -1;
		};
		if (minutes < 0) {
			return "";
		}
		minutes = (minutes / 5) * 5 % (24 * 60);
		return String.format("%02d:%02d", minutes / 60, minutes % 60);
	}
}
