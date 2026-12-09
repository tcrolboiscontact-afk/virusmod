package com.virus.game.rules;

/** Why a player was eliminated. Shots are announced at the end of the day, virus deaths at its start. */
public enum EliminationCause {
	TERRORIST_SHOT("tué par balle"),
	VIGILANTE_SHOT("tué par balle"),
	VIGILANTE_SUICIDE("s'est donné la mort"),
	VIRUS("mort du virus");

	private final String publicText;

	EliminationCause(String publicText) {
		this.publicText = publicText;
	}

	public String publicText() {
		return publicText;
	}

	public boolean isShot() {
		return this == TERRORIST_SHOT || this == VIGILANTE_SHOT;
	}
}
