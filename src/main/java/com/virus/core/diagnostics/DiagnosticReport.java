package com.virus.core.diagnostics;

import java.util.List;

/**
 * Snapshot of the mod's technical state, shown by {@code /virus diag}. Contains no secret game
 * data and no private communication content.
 */
public record DiagnosticReport(List<Entry> entries, List<String> errors, List<String> warnings) {
	public DiagnosticReport {
		entries = List.copyOf(entries);
		errors = List.copyOf(errors);
		warnings = List.copyOf(warnings);
	}

	public record Entry(String label, String value) {
	}

	public boolean healthy() {
		return errors.isEmpty();
	}
}
