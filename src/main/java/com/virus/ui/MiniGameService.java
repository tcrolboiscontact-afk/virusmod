package com.virus.ui;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Server side of the mini-games: the client plays (click every target before the time runs out) and
 * reports; the server only accepts a result for the challenge it issued, within plausible times.
 * The game action itself is validated again by the engine afterwards.
 */
public final class MiniGameService {
	/** Targets to click. */
	public static final int TARGETS = 5;
	/** Time allowed on the client (ROLES_SPECIFICATION §3: 3 to 5 seconds). */
	public static final long TIME_LIMIT_MILLIS = 5_000;
	/** Below this, a reported success is not humanly plausible. */
	static final long MINIMUM_MILLIS = 1_000;
	/** Network and frame latency tolerated after the limit. */
	static final long GRACE_MILLIS = 2_000;

	private final Map<UUID, Challenge> pending = new HashMap<>();

	public record Challenge(UUID token, MiniGameKind kind, int targets, long timeLimitMillis, long issuedAtMillis) {
	}

	public enum Verdict {
		WON,
		LOST,
		INVALID
	}

	/** Opens a challenge, replacing any previous one of this player. */
	public Challenge issue(UUID playerId, MiniGameKind kind, long now) {
		Challenge challenge = new Challenge(UUID.randomUUID(), kind, TARGETS, TIME_LIMIT_MILLIS, now);
		pending.put(playerId, challenge);
		return challenge;
	}

	public Optional<Challenge> pending(UUID playerId) {
		return Optional.ofNullable(pending.get(playerId));
	}

	/** Consumes the challenge. WON only for the issued token, reported as won, in a plausible time. */
	public Verdict report(UUID playerId, UUID token, boolean won, long now) {
		Challenge challenge = pending.get(playerId);
		if (challenge == null || !challenge.token().equals(token)) {
			return Verdict.INVALID;
		}
		pending.remove(playerId);
		long elapsed = now - challenge.issuedAtMillis();
		if (!won) {
			return Verdict.LOST;
		}
		if (elapsed < MINIMUM_MILLIS || elapsed > challenge.timeLimitMillis() + GRACE_MILLIS) {
			return Verdict.LOST;
		}
		return Verdict.WON;
	}

	public void cancel(UUID playerId) {
		pending.remove(playerId);
	}

	public void clear() {
		pending.clear();
	}
}
