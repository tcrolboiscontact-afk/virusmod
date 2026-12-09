package com.virus.game.roles;

import java.util.Optional;
import java.util.UUID;

/** Where an online player stands in the game map's world; empty when offline or in another world. */
@FunctionalInterface
public interface PlayerLocator {
	PlayerLocator NONE = playerId -> Optional.empty();

	Optional<Point> locate(UUID playerId);
}
