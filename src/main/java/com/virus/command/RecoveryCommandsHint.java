package com.virus.command;

import com.virus.core.VirusLog;
import com.virus.persistence.game.GameSaves;
import java.util.List;

/** Tells hosts (and the server log) that a saved game waits for a decision. */
public final class RecoveryCommandsHint {
	private RecoveryCommandsHint() {
	}

	public static List<String> lines(GameSaves saves) {
		return RecoveryCommands.describe(saves);
	}

	public static void log(GameSaves saves) {
		lines(saves).forEach(line -> VirusLog.get("persistence").warn(line));
	}
}
