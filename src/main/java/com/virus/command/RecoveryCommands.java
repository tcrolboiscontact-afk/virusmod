package com.virus.command;

import static com.virus.command.CommandSupport.*;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.virus.core.VirusContext;
import com.virus.persistence.game.GameSaves;
import com.virus.persistence.game.SavedGame;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

/** {@code /virus recovery [resume|restart]}: host choice after a restart (GAME_FLOW §11). */
final class RecoveryCommands {
	private final VirusContext context;

	RecoveryCommands(VirusContext context) {
		this.context = context;
	}

	LiteralArgumentBuilder<CommandSourceStack> recovery() {
		return Commands.literal("recovery").requires(VirusCommands.HOST)
				.executes(this::status)
				.then(Commands.literal("resume").executes(this::resume))
				.then(Commands.literal("restart").executes(this::restart));
	}

	private GameSaves saves() {
		return context.saves();
	}

	private int status(CommandContext<CommandSourceStack> ctx) {
		CommandSourceStack source = ctx.getSource();
		for (String line : describe(saves())) {
			colored(source, line, saves().status() == GameSaves.Status.RECOVERY ? ChatFormatting.RED : ChatFormatting.YELLOW);
		}
		return saves().status() == GameSaves.Status.NONE ? 0 : 1;
	}

	/** Lines shown to a host about the saved game. */
	static java.util.List<String> describe(GameSaves saves) {
		return switch (saves.status()) {
			case NONE -> java.util.List.of("Aucune partie sauvegardée en attente.");
			case PENDING -> {
				SavedGame game = saves.pending().orElseThrow();
				yield java.util.List.of("[VIRUS] Partie sauvegardée trouvée (" + game.phase() + ", jour " + game.day() + ").",
						"« /virus recovery resume » pour la reprendre, « /virus recovery restart » pour l'abandonner. "
								+ "Sans hôte connecté, reprise automatique 60 s après le démarrage.");
			}
			case RECOVERY -> java.util.List.of("[VIRUS] Reprise impossible : " + saves.problem().orElse("sauvegarde invalide") + ".",
					"Lancements bloqués. « /virus recovery restart » abandonne la sauvegarde.");
		};
	}

	private int resume(CommandContext<CommandSourceStack> ctx) {
		if (saves().status() != GameSaves.Status.PENDING) {
			ctx.getSource().sendFailure(Component.literal("Aucune partie à reprendre."));
			return 0;
		}
		if (saves().resume().isEmpty()) {
			ctx.getSource().sendFailure(Component.literal("Reprise impossible : " + saves().problem().orElse("sauvegarde invalide") + "."));
			return 0;
		}
		return 1;
	}

	private int restart(CommandContext<CommandSourceStack> ctx) {
		if (!saves().restart()) {
			ctx.getSource().sendFailure(Component.literal("Aucune sauvegarde en attente."));
			return 0;
		}
		ctx.getSource().getServer().getPlayerList().broadcastSystemMessage(
				Component.literal("[VIRUS] Partie sauvegardée abandonnée. Le lobby est ouvert.").withStyle(ChatFormatting.YELLOW), false);
		return 1;
	}
}
