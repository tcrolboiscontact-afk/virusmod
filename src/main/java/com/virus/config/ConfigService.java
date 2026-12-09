package com.virus.config;

import com.virus.core.VirusLog;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import org.slf4j.Logger;

/**
 * Owns the active configuration. A reload is applied only when the new files have no blocking
 * error, and never while a game is active (GAME_CONFIGURATION §10).
 */
public final class ConfigService {
	private static final Logger LOGGER = VirusLog.get("config");

	private final ConfigFileStore store;
	private final ConfigParser parser;
	private final BooleanSupplier gameActive;

	private VirusConfig current = VirusConfig.defaults();
	private ValidationReport lastReport = ValidationReport.empty();

	public ConfigService(ConfigFileStore store, ConfigParser parser, BooleanSupplier gameActive) {
		this.store = Objects.requireNonNull(store, "store");
		this.parser = Objects.requireNonNull(parser, "parser");
		this.gameActive = Objects.requireNonNull(gameActive, "gameActive");
	}

	/** Initial load at startup. The parsed config is kept even with errors; errors will block game launch. */
	public ValidationReport loadInitial() {
		ConfigLoadResult result = parser.parse(store.readAll());
		current = result.config();
		lastReport = result.report();
		log(result.report());
		return lastReport;
	}

	/** Reads and validates the files without applying them. */
	public ValidationReport validateFiles() {
		return parser.parse(store.readAll()).report();
	}

	public ReloadOutcome reload() {
		if (gameActive.getAsBoolean()) {
			return new ReloadOutcome(ReloadOutcome.Status.REFUSED_GAME_ACTIVE, lastReport);
		}
		ConfigLoadResult result = parser.parse(store.readAll());
		log(result.report());
		if (result.report().hasErrors()) {
			return new ReloadOutcome(ReloadOutcome.Status.REJECTED_INVALID, result.report());
		}
		current = result.config();
		lastReport = result.report();
		return new ReloadOutcome(ReloadOutcome.Status.APPLIED, lastReport);
	}

	public VirusConfig current() {
		return current;
	}

	public ValidationReport lastReport() {
		return lastReport;
	}

	/** True when the active configuration allows launching a game. */
	public boolean isLaunchable() {
		return !lastReport.hasErrors();
	}

	private static void log(ValidationReport report) {
		report.errors().forEach(issue -> LOGGER.error(issue.describe()));
		report.warnings().forEach(issue -> LOGGER.warn(issue.describe()));
		LOGGER.info("Configuration checked: {} error(s), {} warning(s)", report.errors().size(), report.warnings().size());
	}

	public record ReloadOutcome(Status status, ValidationReport report) {
		public enum Status {
			APPLIED,
			REJECTED_INVALID,
			REFUSED_GAME_ACTIVE
		}
	}
}
