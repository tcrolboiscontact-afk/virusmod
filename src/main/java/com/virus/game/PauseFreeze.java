package com.virus.game;

import com.virus.map.MapLocation;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * GAME_FLOW §12: movements are frozen during a pause. Each living participant is anchored at the
 * position where the pause first finds them (players who connect during the pause are anchored on
 * arrival); a player who drifts further than {@link #TOLERANCE_BLOCKS} is sent back to the anchor.
 * Only the position is held: players may still look around. Spectators move freely.
 */
public final class PauseFreeze {
	/** Drift allowed before a correction, in blocks (absorbs rounding and small client jitter). */
	public static final double TOLERANCE_BLOCKS = 0.2;

	private final Map<UUID, MapLocation> anchors = new HashMap<>();

	/** True when {@code playerId} must stay still: game paused and the player is a living participant. */
	public static boolean applies(GameSession session, boolean paused, UUID playerId) {
		return session != null && paused && session.player(playerId).filter(SessionPlayer::alive).isPresent();
	}

	/**
	 * Returns where the player must be sent back to, or empty when they are within the tolerance.
	 * The first call for a player records the anchor. The returned location keeps the current view.
	 */
	public Optional<MapLocation> correction(UUID playerId, MapLocation current) {
		MapLocation anchor = anchors.putIfAbsent(playerId, current);
		if (anchor == null) {
			return Optional.empty();
		}
		double dx = current.x() - anchor.x();
		double dy = current.y() - anchor.y();
		double dz = current.z() - anchor.z();
		if (dx * dx + dy * dy + dz * dz <= TOLERANCE_BLOCKS * TOLERANCE_BLOCKS) {
			return Optional.empty();
		}
		return Optional.of(new MapLocation(anchor.x(), anchor.y(), anchor.z(), current.yaw(), current.pitch()));
	}

	/** Forgets one player (eliminated, disconnected). */
	public void release(UUID playerId) {
		anchors.remove(playerId);
	}

	/** Forgets every anchor: called as soon as the game is no longer paused. */
	public void clear() {
		anchors.clear();
	}

	public boolean isEmpty() {
		return anchors.isEmpty();
	}
}
