package com.virus.config;

import java.util.Objects;

/**
 * A single configuration problem.
 *
 * @param severity blocking error or warning
 * @param file     configuration file name, e.g. {@code gameplay.yml}
 * @param path     dotted key path, e.g. {@code gameplay.day_duration_seconds}; empty for file-level issues
 * @param message  human readable message (French, shown to the host)
 */
public record ValidationIssue(Severity severity, String file, String path, String message) {
	public ValidationIssue {
		Objects.requireNonNull(severity, "severity");
		Objects.requireNonNull(file, "file");
		Objects.requireNonNull(path, "path");
		Objects.requireNonNull(message, "message");
	}

	public static ValidationIssue error(String file, String path, String message) {
		return new ValidationIssue(Severity.ERROR, file, path, message);
	}

	public static ValidationIssue warning(String file, String path, String message) {
		return new ValidationIssue(Severity.WARNING, file, path, message);
	}

	public String describe() {
		String location = path.isEmpty() ? file : file + " → " + path;
		return "[" + severity + "] " + location + " : " + message;
	}
}
