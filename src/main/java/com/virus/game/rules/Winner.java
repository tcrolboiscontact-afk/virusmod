package com.virus.game.rules;

/** Victory owners of GAME_RULES §7. */
public enum Winner {
	TERRORISTS("Les terroristes"),
	CITIZENS("Les citoyens"),
	VIGILANTE("Le Justicier"),
	FANATIC("Le Fanatique");

	private final String displayName;

	Winner(String displayName) {
		this.displayName = displayName;
	}

	public String displayName() {
		return displayName;
	}
}
