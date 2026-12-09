package com.virus.command;

import static com.virus.command.CommandSupport.*;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.virus.core.VirusContext;
import com.virus.game.GameEngine;
import com.virus.game.GameSession;
import com.virus.game.SessionPlayer;
import com.virus.integration.fabric.UiBridge;
import com.virus.ui.MiniGameKind;
import com.virus.game.rules.ActionResult;
import java.util.UUID;
import java.util.function.BiFunction;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

/**
 * Game commands. Players: {@code confirm} and the provisional role actions {@code vote}, {@code inject},
 * {@code shoot}, {@code medical}, {@code investigate}, {@code sample}, {@code analyze}, {@code clone}, {@code notes} (replaced by items and interactions in later phases; the server validates role, phase and
 * target, and answers only to the caller). Hosts: {@code game}, {@code skip}, {@code pause},
 * {@code resume}, {@code stop}. The host status never shows roles (ADR-004: no secret for hosts).
 */
final class GameCommands {
	private final VirusContext context;
	private final UiBridge ui;

	GameCommands(VirusContext context, UiBridge ui) {
		this.context = context;
		this.ui = ui;
	}

	private GameEngine engine() {
		return context.engine();
	}

	LiteralArgumentBuilder<CommandSourceStack> confirm() {
		return Commands.literal("confirm").executes(ctx -> {
			GameEngine.RevealOutcome outcome = engine().confirmReveal(ctx.getSource().getPlayerOrException().getUUID());
			switch (outcome) {
				case CONFIRMED -> colored(ctx.getSource(), "Lecture confirmée.", ChatFormatting.GREEN);
				case TOO_EARLY -> ctx.getSource().sendFailure(Component.literal("Prenez le temps de lire votre rôle avant de confirmer."));
				case NOT_IN_REVEAL -> ctx.getSource().sendFailure(Component.literal("Aucune révélation en cours."));
				case NOT_A_PLAYER -> ctx.getSource().sendFailure(Component.literal("Vous ne participez pas à la partie."));
			}
			return outcome == GameEngine.RevealOutcome.CONFIRMED ? 1 : 0;
		});
	}

	/** Terrorists' infection vote, first night only. */
	LiteralArgumentBuilder<CommandSourceStack> vote() {
		return action("vote", (player, number) -> engine().voteInfection(player, number));
	}

	/** Terrorists' antidote syringe, once per game, by day. */
	LiteralArgumentBuilder<CommandSourceStack> inject() {
		return action("inject", (player, number) -> engine().inject(player, number));
	}

	/** Terrorist pistol or Vigilante revolver, by day. */
	LiteralArgumentBuilder<CommandSourceStack> shoot() {
		return action("shoot", (player, number) -> engine().shoot(player, number));
	}

	/** Ordinary citizens: the one medical test of the game, at a medical terminal. */
	LiteralArgumentBuilder<CommandSourceStack> medical() {
		return simpleAction("medical", player -> engine().medicalTest(player));
	}

	/** Journalist: investigation at a journalist terminal. */
	LiteralArgumentBuilder<CommandSourceStack> investigate() {
		return action("investigate", (player, number) -> engine().investigate(player, number));
	}

	/** Researchers: {@code sample <n>} takes the DNA sample, {@code sample give} hands it over. */
	LiteralArgumentBuilder<CommandSourceStack> sample() {
		return action("sample", (player, number) -> engine().takeSample(player, number))
				.then(Commands.literal("give").executes(ctx -> answer(ctx.getSource(),
						engine().giveSample(ctx.getSource().getPlayerOrException().getUUID()))));
	}

	/** Researchers: opens the analysis mini-game (same checks as the lab terminal). */
	LiteralArgumentBuilder<CommandSourceStack> analyze() {
		return Commands.literal("analyze").executes(ctx -> {
			ui.startMiniGame(ctx.getSource().getPlayerOrException(), MiniGameKind.ANALYSIS);
			return 1;
		});
	}

	/** Researchers: opens the cloning mini-game (same checks as the cloning cell terminal). */
	LiteralArgumentBuilder<CommandSourceStack> cloneDna() {
		return Commands.literal("clone").executes(ctx -> {
			ui.startMiniGame(ctx.getSource().getPlayerOrException(), MiniGameKind.CLONING);
			return 1;
		});
	}

	/** Hosts: technical administration screen. */
	LiteralArgumentBuilder<CommandSourceStack> admin() {
		return Commands.literal("admin").requires(VirusCommands.HOST).executes(ctx -> {
			ui.openAdmin(ctx.getSource().getPlayerOrException());
			return 1;
		});
	}

	/** Journalist: private history of investigations. */
	LiteralArgumentBuilder<CommandSourceStack> notes() {
		return Commands.literal("notes").executes(ctx -> {
			UUID player = ctx.getSource().getPlayerOrException().getUUID();
			java.util.List<String> lines = engine().roleActions().map(roles -> roles.history(player)).orElse(java.util.List.of());
			if (lines.isEmpty()) {
				info(ctx.getSource(), "Aucune note.");
				return 0;
			}
			lines.forEach(line -> info(ctx.getSource(), line));
			return 1;
		});
	}

	private LiteralArgumentBuilder<CommandSourceStack> simpleAction(String name, java.util.function.Function<UUID, ActionResult> handler) {
		return Commands.literal(name).executes(ctx -> answer(ctx.getSource(),
				handler.apply(ctx.getSource().getPlayerOrException().getUUID())));
	}

	private static int answer(CommandSourceStack source, ActionResult result) {
		if (result.success()) {
			colored(source, result.message(), ChatFormatting.GREEN);
			return 1;
		}
		source.sendFailure(Component.literal(result.message()));
		return 0;
	}

	private LiteralArgumentBuilder<CommandSourceStack> action(String name, BiFunction<UUID, Integer, ActionResult> handler) {
		return Commands.literal(name).then(Commands.argument("number", IntegerArgumentType.integer(1)).executes(ctx -> {
			return answer(ctx.getSource(), handler.apply(ctx.getSource().getPlayerOrException().getUUID(),
					IntegerArgumentType.getInteger(ctx, "number")));
		}));
	}

	LiteralArgumentBuilder<CommandSourceStack> status() {
		return Commands.literal("game").requires(VirusCommands.HOST).executes(this::status);
	}

	LiteralArgumentBuilder<CommandSourceStack> skip() {
		return Commands.literal("skip").requires(VirusCommands.HOST).executes(ctx -> {
			if (!engine().skipIntroduction()) {
				ctx.getSource().sendFailure(Component.literal("Seule l'introduction peut être passée, hors pause."));
				return 0;
			}
			info(ctx.getSource(), "Introduction passée.");
			return 1;
		});
	}

	LiteralArgumentBuilder<CommandSourceStack> pause() {
		return Commands.literal("pause").requires(VirusCommands.HOST).executes(ctx -> {
			GameEngine.PauseOutcome outcome = engine().pause();
			switch (outcome) {
				case PAUSED -> info(ctx.getSource(), "Partie en pause.");
				case DEFERRED -> info(ctx.getSource(), "La pause prendra effet à la fin des annonces.");
				case ALREADY_PAUSED -> ctx.getSource().sendFailure(Component.literal("La partie est déjà en pause."));
				case NO_GAME -> ctx.getSource().sendFailure(Component.literal("Aucune partie en cours."));
			}
			return outcome == GameEngine.PauseOutcome.PAUSED || outcome == GameEngine.PauseOutcome.DEFERRED ? 1 : 0;
		});
	}

	LiteralArgumentBuilder<CommandSourceStack> resume() {
		return Commands.literal("resume").requires(VirusCommands.HOST).executes(ctx -> {
			if (!engine().resume()) {
				ctx.getSource().sendFailure(Component.literal("La partie n'est pas en pause."));
				return 0;
			}
			return 1;
		});
	}

	LiteralArgumentBuilder<CommandSourceStack> stop() {
		return Commands.literal("stop").requires(VirusCommands.HOST).executes(ctx -> {
			if (!engine().stop("arrêtée par un hôte")) {
				ctx.getSource().sendFailure(Component.literal("Aucune partie en cours."));
				return 0;
			}
			return 1;
		});
	}

	private int status(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
		Optional<GameSession> session = engine().session();
		if (session.isEmpty()) {
			info(ctx.getSource(), "Aucune partie en cours.");
			return 0;
		}
		GameSession game = session.get();
		long seconds = engine().clock().remainingMillis() / 1000;
		colored(ctx.getSource(), "=== Partie " + game.id().toString().substring(0, 8) + " ===", ChatFormatting.GOLD);
		info(ctx.getSource(), "Phase : " + game.phase() + ", jour " + game.day() + ", reste " + seconds / 60 + ":"
				+ String.format("%02d", seconds % 60) + (engine().paused() ? " (pause)" : ""));
		long connected = game.players().stream().filter(SessionPlayer::connected).count();
		long confirmed = game.players().stream().filter(SessionPlayer::revealConfirmed).count();
		info(ctx.getSource(), "Joueurs : " + game.players().size() + " (" + connected + " connectés, "
				+ confirmed + " révélations confirmées), spectateurs : " + game.spectators().size());
		for (SessionPlayer player : game.players()) {
			info(ctx.getSource(), player.number() + ". " + player.name() + (player.connected() ? "" : " (déconnecté)")
					+ (player.alive() ? "" : " (éliminé)"));
		}
		return 1;
	}
}
