package com.virus.ui;

import java.util.List;

/**
 * Content of a terminal screen, built by the server for one player (UI_UX_SPECIFICATION §10: the
 * screen holds nothing the player may not see).
 *
 * @param kind        what the screen is for; answered with {@code kind} and the chosen option
 * @param options     choices (player numbers or camera indexes) with their labels
 * @param actionLabel single action button, empty when none
 */
public record TerminalView(Kind kind, String title, List<String> lines, List<Option> options, String actionLabel) {
	public TerminalView {
		lines = List.copyOf(lines);
		options = List.copyOf(options);
	}

	public record Option(int id, String label) {
	}

	public enum Kind {
		MEDICAL,
		JOURNALIST,
		LAB,
		CLONING,
		CAMERAS,
		VOTE,
		MESSAGE
	}

	public static TerminalView message(String title, String text) {
		return new TerminalView(Kind.MESSAGE, title, List.of(text), List.of(), "");
	}
}
