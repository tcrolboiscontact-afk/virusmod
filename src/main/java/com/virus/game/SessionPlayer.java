package com.virus.game;

import java.util.UUID;

/**
 * Player of a running game. Role, number and bedroom never change during the game
 * (GAME_FLOW §1 and §10). {@code antibodyCarrier} is secret: never send it to any client.
 *
 * @param number public number on the circle, from 1 to the number of players
 */
public record SessionPlayer(
		UUID id,
		String name,
		int number,
		Role role,
		boolean antibodyCarrier,
		String bedroomId,
		LifeState life,
		ConnectionState connection,
		boolean revealConfirmed) {

	public boolean alive() {
		return life == LifeState.ALIVE;
	}

	public boolean connected() {
		return connection == ConnectionState.CONNECTED;
	}

	public SessionPlayer withConnection(ConnectionState state) {
		return new SessionPlayer(id, name, number, role, antibodyCarrier, bedroomId, life, state, revealConfirmed);
	}

	public SessionPlayer eliminated() {
		return new SessionPlayer(id, name, number, role, antibodyCarrier, bedroomId, LifeState.ELIMINATED, connection, revealConfirmed);
	}

	/** Role shown publicly at death: the carrier is announced as an ordinary citizen (GAME_RULES §6). */
	public String publicRoleName() {
		return role.displayName();
	}

	public SessionPlayer withRevealConfirmed() {
		return new SessionPlayer(id, name, number, role, antibodyCarrier, bedroomId, life, connection, true);
	}
}
