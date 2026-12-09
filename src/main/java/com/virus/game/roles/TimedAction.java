package com.virus.game.roles;

import java.util.UUID;

/** An action that completes after {@link RoleSettings#TIMED_ACTION_MILLIS} if its conditions hold all along. */
public record TimedAction(Kind kind, UUID actorId, UUID targetId, long startedAtMillis) {
	public enum Kind {
		INVESTIGATION("enquête"),
		ANALYSIS("analyse"),
		CLONING("clonage");

		private final String displayName;

		Kind(String displayName) {
			this.displayName = displayName;
		}

		public String displayName() {
			return displayName;
		}
	}
}
