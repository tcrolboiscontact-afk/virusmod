package com.virus.game;

/** Teams: the Vigilante and the Fanatic are neutral, each with an individual objective. */
public enum Team {
	TERRORISTS("Terroristes"),
	CITIZENS("Citoyens"),
	NEUTRAL("Neutre");

	private final String displayName;

	Team(String displayName) {
		this.displayName = displayName;
	}

	public String displayName() {
		return displayName;
	}
}
