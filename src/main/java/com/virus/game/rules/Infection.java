package com.virus.game.rules;

import java.util.UUID;

/**
 * One infection of one player (GAME_RULES §5).
 *
 * @param createdDay day J: propagation at the start of J+1, death at the start of J+2
 * @param propagated true once its propagation was resolved
 * @param treated    true once an antidote prevented its death
 */
public record Infection(int id, UUID targetId, int createdDay, boolean propagated, boolean treated) {
	public Infection markPropagated() {
		return new Infection(id, targetId, createdDay, true, treated);
	}

	public Infection markTreated() {
		return new Infection(id, targetId, createdDay, propagated, true);
	}
}
