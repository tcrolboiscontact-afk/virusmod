package com.virus.game;

/** Roles of GAME_RULES §2. The antibody carrier is an ORDINARY_CITIZEN with a secret flag. */
public enum Role {
	TERRORIST("Terroriste", Team.TERRORISTS),
	ORDINARY_CITIZEN("Citoyen ordinaire", Team.CITIZENS),
	RESEARCHER("Chercheur", Team.CITIZENS),
	JOURNALIST("Journaliste", Team.CITIZENS),
	VIGILANTE("Justicier", Team.NEUTRAL),
	FANATIC("Fanatique", Team.NEUTRAL);

	private final String displayName;
	private final Team team;

	Role(String displayName, Team team) {
		this.displayName = displayName;
		this.team = team;
	}

	public String displayName() {
		return displayName;
	}

	public Team team() {
		return team;
	}
}
