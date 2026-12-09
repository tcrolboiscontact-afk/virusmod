package com.virus.game.roles;

import java.util.List;
import java.util.UUID;

/** A private message for some players, never logged. */
public record Notice(List<UUID> recipients, String text) {
	public Notice {
		recipients = List.copyOf(recipients);
	}

	public static Notice to(UUID recipient, String text) {
		return new Notice(List.of(recipient), text);
	}
}
