package com.virus.command;

import static com.virus.command.CommandSupport.*;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.virus.config.ConfigService;
import com.virus.config.ValidationReport;
import com.virus.core.VirusContext;
import com.virus.core.diagnostics.DiagnosticReport;
import com.virus.core.diagnostics.ServerRuntime;
import com.virus.integration.fabric.MapDebugRenderer;
import com.virus.integration.fabric.UiBridge;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;

/**
 * Root {@code /virus} command. Players: {@code ready}, {@code lobby}, {@code confirm}. Hosts (OP level 2; the
 * dedicated host permission is still to come): everything else. Output never contains secret game data.
 */
public final class VirusCommands {
	/** Host check: OP. ADR-004 also foresees a dedicated permission (TODO). */
	static final Predicate<CommandSourceStack> HOST = Commands.hasPermission(Commands.LEVEL_GAMEMASTERS);

	private VirusCommands() {
	}

	public static void register(CommandDispatcher<CommandSourceStack> dispatcher, VirusContext context, MapDebugRenderer debug,
			UiBridge ui) {
		MapCommands map = new MapCommands(context, debug);
		LobbyCommands lobby = new LobbyCommands(context);
		GameCommands game = new GameCommands(context, ui);
		RecoveryCommands recovery = new RecoveryCommands(context);
		dispatcher.register(Commands.literal("virus")
				.then(lobby.ready())
				.then(game.confirm())
				.then(game.vote())
				.then(game.inject())
				.then(game.shoot())
				.then(game.medical())
				.then(game.investigate())
				.then(game.sample())
				.then(game.analyze())
				.then(game.cloneDna())
				.then(game.notes())
				.then(game.admin())
				.then(game.status())
				.then(game.skip())
				.then(game.pause())
				.then(game.resume())
				.then(game.stop())
				.then(lobby.lobbyNode())
				.then(lobby.start())
				.then(recovery.recovery())
				.then(Commands.literal("version").requires(HOST).executes(ctx -> version(ctx, context)))
				.then(Commands.literal("diag").requires(HOST).executes(ctx -> diag(ctx, context)))
				.then(Commands.literal("config").requires(HOST)
						.then(Commands.literal("validate").executes(ctx -> validate(ctx, context.config())))
						.then(Commands.literal("reload").executes(ctx -> reload(ctx, context.config()))))
				.then(map.area().requires(HOST))
				.then(map.room().requires(HOST))
				.then(map.marker().requires(HOST))
				.then(map.map().requires(HOST)));
	}

	private static int version(CommandContext<CommandSourceStack> ctx, VirusContext context) {
		info(ctx.getSource(), "VIRUS " + context.platform().modVersion() + " — Minecraft " + context.platform().minecraftVersion());
		return 1;
	}

	private static int diag(CommandContext<CommandSourceStack> ctx, VirusContext context) {
		MinecraftServer server = ctx.getSource().getServer();
		DiagnosticReport report = context.diagnostics().report(
				Optional.of(new ServerRuntime(server.isDedicatedServer(), server.getPlayerCount())));
		CommandSourceStack source = ctx.getSource();
		colored(source, "=== Diagnostic VIRUS ===", ChatFormatting.GOLD);
		for (DiagnosticReport.Entry entry : report.entries()) {
			source.sendSuccess(() -> Component.literal(entry.label() + " : ").withStyle(ChatFormatting.GRAY)
					.append(Component.literal(entry.value()).withStyle(ChatFormatting.WHITE)), false);
		}
		info(source, "Carte : " + context.map().mapId() + (context.map().isDirty() ? " (modifiée, non sauvegardée)" : "")
				+ " — lobby " + (context.lobby().isLocked() ? "verrouillé" : "ouvert") + ", " + context.lobby().members().size() + " joueur(s)");
		report.errors().forEach(line -> colored(source, line, ChatFormatting.RED));
		report.warnings().forEach(line -> colored(source, line, ChatFormatting.YELLOW));
		return report.healthy() ? 1 : 0;
	}

	private static int validate(CommandContext<CommandSourceStack> ctx, ConfigService config) {
		ValidationReport report = config.validateFiles();
		report(ctx.getSource(), report, "Configuration valide.", "Configuration invalide : le lancement d'une partie serait bloqué.");
		return report.hasErrors() ? 0 : 1;
	}

	private static int reload(CommandContext<CommandSourceStack> ctx, ConfigService config) {
		ConfigService.ReloadOutcome outcome = config.reload();
		String summary = switch (outcome.status()) {
			case APPLIED -> "Configuration rechargée.";
			case REJECTED_INVALID -> "Rechargement refusé : configuration invalide, l'ancienne reste active.";
			case REFUSED_GAME_ACTIVE -> "Rechargement interdit pendant une partie.";
		};
		report(ctx.getSource(), outcome.report(), summary, summary);
		return outcome.status() == ConfigService.ReloadOutcome.Status.APPLIED ? 1 : 0;
	}
}
