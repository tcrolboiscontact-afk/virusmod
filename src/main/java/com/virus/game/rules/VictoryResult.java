package com.virus.game.rules;

import java.util.Set;

/** Victories acquired by the same event (they may coexist), or a draw when {@code winners} is empty. */
public record VictoryResult(Set<Winner> winners) {
	public VictoryResult {
		winners = Set.copyOf(winners);
	}

	public boolean draw() {
		return winners.isEmpty();
	}
}
