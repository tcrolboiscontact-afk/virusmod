package com.virus.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.virus.config.ConfigService;
import com.virus.config.Severity;
import com.virus.config.ValidationIssue;
import com.virus.config.ValidationReport;
import com.virus.core.VirusContext;
import com.virus.core.diagnostics.DiagnosticReport;
import com.virus.core.diagnostics.ServerRuntime;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;

/**
 * Diagnostic commands (roadmap phase 1), reserved to hosts (OP). Output never contains secret
 * game data.
 *
 * <ul>
 *   <li>{@code /virus version}</li>
 *   <li>{@code /virus diag}</li>
 *   <li>{@code /virus config validate}</li>
 *   <li>{@code /virus config reload}</li>
 * </ul>
 */
public final class VirusCommands {
	private VirusCommands() {
	}

	public static void register(CommandDispatcher<CommandSourceStack> dispatcher, VirusContext context) {
		dispatcher.register(Commands.literal("virus")
				.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
				.then(Commands.literal("version").executes(ctx -> version(ctx, context)))
				.then(Commands.literal("diag").executes(ctx -> diag(ctx, context)))
				.then(Commands.literal("config")
						.then(Commands.literal("validate").executes(ctx -> validate(ctx, context.config())))
						.then(Commands.literal("reload").executes(ctx -> reload(ctx, context.config())))));
	}

	private static int version(CommandContext<CommandSourceStack> ctx, VirusContext context) {
		String text = "VIRUS " + context.platform().modVersion() + " — Minecraft " + context.platform().minecraftVersion();
		ctx.getSource().sendSuccess(() -> Component.literal(text), false);
		return 1;
	}

	private static int diag(CommandContext<CommandSourceStack> ctx, VirusContext context) {
		MinecraftServer server = ctx.getSource().getServer();
		DiagnosticReport report = context.diagnostics().report(
				Optional.of(new ServerRuntime(server.isDedicatedServer(), server.getPlayerCount())));
		CommandSourceStack source = ctx.getSource();
		source.sendSuccess(() -> Component.literal("=== Diagnostic VIRUS ===").withStyle(ChatFormatting.GOLD), false);
		for (DiagnosticReport.Entry entry : report.entries()) {
			source.sendSuccess(() -> Component.literal(entry.label() + " : ").withStyle(ChatFormatting.GRAY)
					.append(Component.literal(entry.value()).withStyle(ChatFormatting.WHITE)), false);
		}
		report.errors().forEach(line -> source.sendSuccess(
				() -> Component.literal(line).withStyle(ChatFormatting.RED), false));
		report.warnings().forEach(line -> source.sendSuccess(
				() -> Component.literal(line).withStyle(ChatFormatting.YELLOW), false));
		return report.healthy() ? 1 : 0;
	}

	private static int validate(CommandContext<CommandSourceStack> ctx, ConfigService config) {
		ValidationReport report = config.validateFiles();
		sendReport(ctx.getSource(), report, report.hasErrors()
				? "Configuration invalide : le lancement d'une partie serait bloqué."
				: "Configuration valide.");
		return report.hasErrors() ? 0 : 1;
	}

	private static int reload(CommandContext<CommandSourceStack> ctx, ConfigService config) {
		ConfigService.ReloadOutcome outcome = config.reload();
		String summary = switch (outcome.status()) {
			case APPLIED -> "Configuration rechargée.";
			case REJECTED_INVALID -> "Rechargement refusé : configuration invalide, l'ancienne reste active.";
			case REFUSED_GAME_ACTIVE -> "Rechargement interdit pendant une partie.";
		};
		sendReport(ctx.getSource(), outcome.report(), summary);
		return outcome.status() == ConfigService.ReloadOutcome.Status.APPLIED ? 1 : 0;
	}

	private static void sendReport(CommandSourceStack source, ValidationReport report, String summary) {
		for (ValidationIssue issue : report.issues()) {
			ChatFormatting color = issue.severity() == Severity.ERROR ? ChatFormatting.RED : ChatFormatting.YELLOW;
			source.sendSuccess(() -> Component.literal(issue.describe()).withStyle(color), false);
		}
		ChatFormatting color = report.hasErrors() ? ChatFormatting.RED : ChatFormatting.GREEN;
		source.sendSuccess(() -> Component.literal(summary).withStyle(color), false);
	}
}
