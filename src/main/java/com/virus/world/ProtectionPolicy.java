package com.virus.world;

import com.virus.config.VirusConfig;

/**
 * World protection rules, in the lobby and during a game (GAMEPLAY_SYSTEMS §18). Players who are
 * neither in creative mode nor operators cannot break or place blocks, nor use interactive blocks and non-player entities
 * (armor stands, item frames, flower pots, buttons, chests…). What the game itself needs stays
 * allowed: terminals (handled before this policy), role items, players as targets and, when
 * configured, doors and trapdoors to move around (decision of 2026-12-18; a fence gate counts only
 * when it is a door registered in the map). Bedroom doors are still locked at
 * night by {@link com.virus.game.DoorLockPolicy}.
 *
 * <p>Pure Java: the Minecraft layer only classifies what the player targets.
 */
public final class ProtectionPolicy {
	private ProtectionPolicy() {
	}

	/** What the player tries to do. */
	public enum Action {
		/** Break a block (or start breaking it). */
		BREAK,
		/** Right click: use or place against a block, use an entity or an item. */
		USE,
		/** Left click on an entity. */
		ATTACK
	}

	/** What the player targets, as classified by the Minecraft layer. */
	public enum Target {
		/** Any block other than a passage. */
		BLOCK,
		/** Door, trapdoor, or fence gate registered as a map door. */
		PASSAGE,
		/** Another player (role items, shots). */
		PLAYER,
		/** Any other entity: armor stand, item frame, painting, mannequin, boat… */
		ENTITY,
		/** A VIRUS role item used in the air. */
		ROLE_ITEM,
		/** Food or drink used in the air. */
		FOOD,
		/** Any other item used in the air (bucket, boat, spawn egg, ender pearl…). */
		ITEM
	}

	/**
	 * @param exempt            true for a player in creative mode or an operator (decision of 2026-12-18)
	 * @param sneakingWithItem  true when the player sneaks with an item in hand: a click on a passage would place it
	 */
	public static boolean allows(VirusConfig.WorldConfig config, boolean exempt, Action action, Target target,
			boolean sneakingWithItem) {
		if (!config.protectWorld() || exempt) {
			return true;
		}
		return switch (action) {
			case BREAK -> false;
			case ATTACK -> target == Target.PLAYER;
			case USE -> switch (target) {
				case PASSAGE -> config.allowDoors() && !sneakingWithItem;
				case PLAYER, ROLE_ITEM, FOOD -> true;
				case BLOCK, ENTITY, ITEM -> false;
			};
		};
	}
}
