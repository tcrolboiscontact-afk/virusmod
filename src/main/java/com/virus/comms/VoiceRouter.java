package com.virus.comms;

import com.virus.config.VirusConfig;
import com.virus.game.GamePhase;
import com.virus.game.roles.PlayerLocator;
import com.virus.game.roles.Point;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Who hears a speaking player during a game (VOICE_AND_COMMUNICATION §2, §4, §7). Pure decision,
 * independent from Simple Voice Chat, which only carries the audio.
 * <ul>
 * <li>Proximity voice among living players, within the configured range, only in the phases where it is enabled
 * and never during a pause.</li>
 * <li>A call: both participants hear each other without distance limit; the others hear a participant
 * only within {@link #CALL_LEAK_RANGE} blocks (asymmetric range), and only while proximity voice is on.</li>
 * <li>Spectators speak only to spectators; living players never hear them, and spectators never hear the living.</li>
 * </ul>
 */
public final class VoiceRouter {
	/** §4: the others hear a call participant up to 2 blocks. */
	public static final float CALL_LEAK_RANGE = 2.0f;

	public enum Mode {
		/** Non-directional, no distance (call partner). */
		DIRECT,
		/** Positional, attenuated up to {@link Delivery#range()}. */
		NEARBY
	}

	public record Delivery(UUID listenerId, Mode mode, float range) {
	}

	private final VirusConfig.ProximityVoiceConfig config;

	public VoiceRouter(VirusConfig.ProximityVoiceConfig config) {
		this.config = config;
	}

	/** True when proximity voice is on for the living in this phase. */
	public boolean proximityEnabled(GamePhase phase, boolean paused) {
		if (paused) {
			return false;
		}
		return switch (phase) {
			case DAY -> config.enabledDuringDay();
			case NIGHT -> config.enabledDuringNight();
			case ANNOUNCEMENTS -> config.enabledDuringAnnouncements();
			default -> false;
		};
	}

	/**
	 * @param alive     living participants (everyone else is a spectator)
	 * @param proximity proximity voice on now (see {@link #proximityEnabled})
	 * @param online    ids of the players connected to the voice chat (participants and spectators)
	 * @param partner   answered-call partner of the speaker, if any
	 */
	public List<Delivery> route(Predicate<UUID> alive, boolean proximity, UUID speaker, Collection<UUID> online,
			Optional<UUID> partner, PlayerLocator locator) {
		List<Delivery> deliveries = new ArrayList<>();
		boolean speakerAlive = alive.test(speaker);
		Optional<Point> from = locator.locate(speaker);
		if (!speakerAlive) {
			// §7: spectators among themselves, proximity range, at any time.
			for (UUID listener : online) {
				if (!listener.equals(speaker) && !alive.test(listener) && within(from, locator.locate(listener), config.defaultRangeBlocks())) {
					deliveries.add(new Delivery(listener, Mode.NEARBY, config.defaultRangeBlocks()));
				}
			}
			return deliveries;
		}
		float range = partner.isPresent() ? CALL_LEAK_RANGE : config.defaultRangeBlocks();
		for (UUID listener : online) {
			if (listener.equals(speaker) || !alive.test(listener)) {
				continue;
			}
			if (partner.isPresent() && partner.get().equals(listener)) {
				deliveries.add(new Delivery(listener, Mode.DIRECT, 0));
			} else if (proximity && within(from, locator.locate(listener), range)) {
				deliveries.add(new Delivery(listener, Mode.NEARBY, range));
			}
		}
		return deliveries;
	}

	private static boolean within(Optional<Point> a, Optional<Point> b, double range) {
		return a.isPresent() && b.isPresent() && a.get().distanceTo(b.get()) <= range;
	}
}
