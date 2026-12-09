package com.virus.game.rules;

/** Server answer to a player action. {@code message} is shown to the acting player only. */
public record ActionResult(boolean success, String message) {
	public static ActionResult ok(String message) {
		return new ActionResult(true, message);
	}

	public static ActionResult refused(String message) {
		return new ActionResult(false, message);
	}
}
