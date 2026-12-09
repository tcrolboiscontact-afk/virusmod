package com.virus.core.diagnostics;

import com.virus.bootstrap.PlatformInfo;
import com.virus.config.ConfigService;
import com.virus.config.HostingMode;
import com.virus.config.ValidationIssue;
import com.virus.config.ValidationReport;
import com.virus.config.VirusConfig;
import com.virus.persistence.PersistenceProviders;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

/** Builds the technical diagnostic report (roadmap phase 1). Pure logic, no Minecraft dependency. */
public final class DiagnosticsService {
	private final PlatformInfo platform;
	private final ConfigService config;
	private final Supplier<PersistenceProviders.Selection> persistence;

	public DiagnosticsService(PlatformInfo platform, ConfigService config, Supplier<PersistenceProviders.Selection> persistence) {
		this.platform = platform;
		this.config = config;
		this.persistence = persistence;
	}

	/**
	 * @param runtime running server facts, empty when no server is running (client main menu)
	 */
	public DiagnosticReport report(Optional<ServerRuntime> runtime) {
		List<DiagnosticReport.Entry> entries = new ArrayList<>();
		List<String> errors = new ArrayList<>();
		List<String> warnings = new ArrayList<>();
		VirusConfig current = config.current();

		entries.add(new DiagnosticReport.Entry("VIRUS", platform.modVersion()));
		entries.add(new DiagnosticReport.Entry("Minecraft", platform.minecraftVersion()));
		entries.add(new DiagnosticReport.Entry("Fabric Loader", platform.loaderVersion()));
		entries.add(new DiagnosticReport.Entry("Fabric API", platform.fabricApiVersion()));
		entries.add(new DiagnosticReport.Entry("Java", platform.javaVersion()));
		entries.add(new DiagnosticReport.Entry("Simple Voice Chat", platform.voiceChatVersion().orElse("absent")));
		entries.add(new DiagnosticReport.Entry("Hébergement configuré", current.server().hostingMode().name()));

		runtime.ifPresent(server -> {
			entries.add(new DiagnosticReport.Entry("Serveur détecté", server.dedicated() ? "dédié" : "intégré"));
			entries.add(new DiagnosticReport.Entry("Joueurs connectés", Integer.toString(server.onlinePlayers())));
			checkHostingMode(current.server().hostingMode(), server).ifPresent(warnings::add);
		});

		PersistenceProviders.Selection selection = persistence.get();
		entries.add(new DiagnosticReport.Entry("Persistance", selection.isFallback()
				? selection.provider().type() + " (configuré : " + selection.requested() + ")"
				: selection.provider().type().name()));
		if (selection.notice() != null) {
			warnings.add(selection.notice());
		}

		ValidationReport validation = config.lastReport();
		entries.add(new DiagnosticReport.Entry("Configuration", validation.hasErrors()
				? "invalide (" + validation.errors().size() + " erreur(s))"
				: "valide"));
		validation.errors().stream().map(ValidationIssue::describe).forEach(errors::add);
		validation.warnings().stream().map(ValidationIssue::describe).forEach(warnings::add);

		// GAME_CONFIGURATION §11: without Simple Voice Chat the mod starts but a game cannot be launched.
		if (!platform.voiceChatPresent()) {
			warnings.add("Simple Voice Chat absent : le lancement d'une partie sera bloqué.");
		}

		return new DiagnosticReport(entries, errors, warnings);
	}

	static Optional<String> checkHostingMode(HostingMode configured, ServerRuntime server) {
		if (configured.isDedicated() != server.dedicated()) {
			return Optional.of("Mode d'hébergement configuré (" + configured + ") différent du serveur détecté ("
					+ (server.dedicated() ? "dédié" : "intégré") + ").");
		}
		return Optional.empty();
	}
}
