package com.virus.ui;

/** Mini-games of the laboratory (ROLES_SPECIFICATION §3). */
public enum MiniGameKind {
	ANALYSIS("Analyse de l'ADN"),
	CLONING("Clonage de l'ADN");

	private final String title;

	MiniGameKind(String title) {
		this.title = title;
	}

	public String title() {
		return title;
	}
}
