package com.virus.game.roles;

/** Private result of the medical terminal (ROLES_SPECIFICATION §7); never reveals antibodies. */
public enum MedicalResult {
	INFECTED("INFECTÉ"),
	NOT_INFECTED("NON INFECTÉ");

	private final String displayName;

	MedicalResult(String displayName) {
		this.displayName = displayName;
	}

	public String displayName() {
		return displayName;
	}
}
