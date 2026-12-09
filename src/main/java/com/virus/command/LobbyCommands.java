package com.virus.command;

import static com.virus.command.CommandSupport.*;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.virus.config.ValidationReport;
import com.virus.core.VirusContext;
import com.virus.integration.fabric.FabricWorldInspector;
import com.virus.lobby.LaunchService;
import com.virus.lobby.LobbyMember;
import com.virus.lobby.LobbyService;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;

/** Lobby commands: READY for every player, check / start / unlock for hosts. */
final class LobbyCommands {
	private final VirusContext context;

	LobbyCommands(VirusContext context) {
		this.context = context;
	}

	private LobbyService lobby() {
		return context.lobby();
	}

	LiteralArgumentBuilder<CommandSourceStack> ready() {
		return Commands.literal("ready")
				.executes(ctx -> setReady(ctx, true))
				.then(Commands.literal("off").executes(ctx -> setReady(ctx, false)));
	}

	/** {@code /virus lobby}: list for everyone, {@code check} and {@code unlock} for hosts. */
	LiteralArgumentBuilder<CommandSourceStack> lobbyNode() {
		return Commands.literal("lobby")
				.executes(this::list)
				.then(Commands.literal("check").requires(VirusCommands.HOST).executes(this::check))
				.then(Commands.literal("unlock").requires(VirusCommands.HOST).executes(this::unlock));
	}

	LiteralArgumentBuilder<CommandSourceStack> start() {
		return Commands.literal("start").requires(VirusCommands.HOST).executes(this::start);
	}

	private int setReady(CommandContext<CommandSourceStack> ctx, boolean ready) throws CommandSyntaxException {
		ServerPlayer player = ctx.getSource().getPlayerOrException();
		if (!lobby().setReady(player.getUUID(), ready)) {
			ctx.getSource().sendFailure(Component.literal(lobby().isLocked()
					? "La partie est lancée : le lobby est verrouillé."
					: "Vous n'êtes pas dans le lobby."));
			return 0;
		}
		context.lobby().member(player.getUUID()).ifPresent(member -> broadcast(ctx,
				member.name() + (ready ? " est prêt." : " n'est plus prêt.") + " (" + lobby().readyCount() + "/" + lobby().members().size() + ")"));
		return 1;
	}

	private int list(CommandContext<CommandSourceStack> ctx) {
		CommandSourceStack source = ctx.getSource();
		List<LobbyMember> members = lobby().members();
		colored(source, "=== Lobby VIRUS (" + (lobby().isLocked() ? "verrouillé" : "ouvert") + ") : " + members.size()
				+ " joueur(s), " + lobby().readyCount() + " prêt(s), 8 à 12 requis ===", ChatFormatting.GOLD);
		for (LobbyMember member : members) {
			colored(source, (member.ready() ? "✔ " : "✘ ") + member.name(), member.ready() ? ChatFormatting.GREEN : ChatFormatting.GRAY);
		}
		return members.size();
	}

	private int check(CommandContext<CommandSourceStack> ctx) {
		ValidationReport report = context.launch().check(new FabricWorldInspector(ctx.getSource().getServer()));
		report(ctx.getSource(), report, "Prêt au lancement.", "Lancement impossible : corriger les erreurs ci-dessus.");
		return report.hasErrors() ? 0 : 1;
	}

	private int start(CommandContext<CommandSourceStack> ctx) {
		LaunchService.LaunchOutcome outcome = context.launch().launch(new FabricWorldInspector(ctx.getSource().getServer()));
		if (!outcome.launched()) {
			report(ctx.getSource(), outcome.report(), "", "Lancement refusé : corriger les erreurs ci-dessus.");
			return 0;
		}
		outcome.report().warnings().forEach(issue -> colored(ctx.getSource(), issue.describe(), ChatFormatting.YELLOW));
		for (LobbyMember spectator : outcome.plan().spectators()) {
			ServerPlayer player = ctx.getSource().getServer().getPlayerList().getPlayer(spectator.id());
			if (player != null) {
				player.setGameMode(GameType.SPECTATOR);
				player.sendSystemMessage(Component.literal("[VIRUS] La partie est complète (12 joueurs) : vous la suivez en spectateur."));
			}
		}
		broadcast(ctx, "Partie lancée : " + outcome.plan().participants().size() + " joueurs, "
				+ outcome.plan().spectators().size() + " spectateur(s). Le lobby est verrouillé.");
		colored(ctx.getSource(), "Chambres attribuées. La suite (session, rôles, révélation) arrive avec la phase 3 ; "
				+ "« /virus lobby unlock » rouvre le lobby.", ChatFormatting.GRAY);
		return 1;
	}

	private int unlock(CommandContext<CommandSourceStack> ctx) {
		if (!lobby().isLocked()) {
			ctx.getSource().sendFailure(Component.literal("Le lobby est déjà ouvert."));
			return 0;
		}
		List<LobbyMember> connected = ctx.getSource().getServer().getPlayerList().getPlayers().stream()
				.map(player -> new LobbyMember(player.getUUID(), player.getName().getString(), false, 0)).toList();
		lobby().reopen(connected);
		broadcast(ctx, "Le lobby est rouvert.");
		return 1;
	}

	private static void broadcast(CommandContext<CommandSourceStack> ctx, String text) {
		ctx.getSource().getServer().getPlayerList().broadcastSystemMessage(Component.literal("[VIRUS] " + text), false);
	}
}
