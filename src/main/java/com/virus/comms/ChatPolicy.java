package com.virus.comms;

import com.virus.game.GameSession;
import com.virus.game.SessionPlayer;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * Text chat during a game (VOICE_AND_COMMUNICATION §1 and §7): living players talk through the
 * phone only; spectators have their own text channel, never read by the living.
 */
public final class ChatPolicy {
	private ChatPolicy() {
	}

	/** Recipients of a chat message from {@code sender}; empty when the message is refused. */
	public static Optional<List<UUID>> recipients(GameSession session, UUID sender) {
		if (session.player(sender).map(SessionPlayer::alive).orElse(false)) {
			return Optional.empty();
		}
		List<UUID> spectators = Stream.concat(
				session.players().stream().filter(p -> !p.alive()).map(SessionPlayer::id),
				session.spectators().stream()).distinct().toList();
		return Optional.of(spectators);
	}
}
