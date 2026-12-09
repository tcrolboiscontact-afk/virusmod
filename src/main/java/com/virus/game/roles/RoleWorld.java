package com.virus.game.roles;

import com.virus.map.TerminalType;
import java.util.UUID;

/**
 * Proximity checks the role mechanics need (GAMEPLAY_SYSTEMS §7: distance is validated server side).
 * Implemented from the map markers and live player positions by {@link MapRoleWorld}.
 */
public interface RoleWorld {
	/** Refuses everything: the default until the server provides positions. */
	RoleWorld NOWHERE = new RoleWorld() {
		@Override
		public boolean nearTerminal(UUID playerId, TerminalType type) {
			return false;
		}

		@Override
		public boolean nearPlayer(UUID playerId, UUID otherId) {
			return false;
		}

		@Override
		public boolean inCloningCell(UUID playerId) {
			return false;
		}
	};

	/** Accepts everything: tests only. */
	RoleWorld ANYWHERE = new RoleWorld() {
		@Override
		public boolean nearTerminal(UUID playerId, TerminalType type) {
			return true;
		}

		@Override
		public boolean nearPlayer(UUID playerId, UUID otherId) {
			return true;
		}

		@Override
		public boolean inCloningCell(UUID playerId) {
			return true;
		}
	};

	/** True when the player stands within {@link RoleSettings#TERMINAL_RANGE} of a terminal of this type. */
	boolean nearTerminal(UUID playerId, TerminalType type);

	/** True when both players are within {@link RoleSettings#PLAYER_RANGE} of each other. */
	boolean nearPlayer(UUID playerId, UUID otherId);

	/** True when the player stands inside the room holding a {@link TerminalType#CLONING_CELL} terminal. */
	boolean inCloningCell(UUID playerId);
}
