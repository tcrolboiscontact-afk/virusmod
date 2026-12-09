package com.virus.lobby;

import java.util.UUID;

/**
 * Player waiting in the lobby. {@code ready} is informative only (LOBBY_SPECIFICATION §1).
 *
 * @param joinOrder increasing counter, used to pick participants when more than 12 players are present
 */
public record LobbyMember(UUID id, String name, boolean ready, long joinOrder) {
	public LobbyMember withReady(boolean newReady) {
		return new LobbyMember(id, name, newReady, joinOrder);
	}
}
