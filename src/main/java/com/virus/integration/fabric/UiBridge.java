package com.virus.integration.fabric;

import com.virus.command.HostPermission;
import com.virus.core.VirusContext;
import com.virus.core.VirusLog;
import com.virus.game.GameEngine;
import com.virus.game.GameEvents.*;
import com.virus.game.GamePhase;
import com.virus.game.GameSession;
import com.virus.game.RevealMessages;
import com.virus.game.Role;
import com.virus.game.SessionPlayer;
import com.virus.game.rules.ActionResult;
import com.virus.integration.fabric.network.VirusPayloads;
import com.virus.map.MapDefinition;
import com.virus.map.MarkerDefinition;
import com.virus.map.MarkerType;
import com.virus.map.TerminalType;
import com.virus.ui.HudSnapshot;
import com.virus.ui.MiniGameKind;
import com.virus.ui.MiniGameService;
import com.virus.ui.TerminalView;
import com.virus.ui.TerminalViews;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;

/**
 * Server side of the interfaces (phase 6): HUD, reveal, announcements, notices, terminals,
 * mini-games, cameras, final screen and administration. Turns client intents into engine calls;
 * every intent is validated by the engine (TECHNICAL_ARCHITECTURE §7).
 */
public final class UiBridge {
	private static final Logger LOGGER = VirusLog.get("ui");
	/** A player watching a camera who moves this far from where they started stops watching. */
	private static final double CAMERA_LEASH = 1.0;

	private final VirusContext context;
	private final GameWorldAdapter world;
	private final MiniGameService miniGames = new MiniGameService();
	private final Map<UUID, Vec3> watching = new HashMap<>();

	public UiBridge(VirusContext context, GameWorldAdapter world) {
		this.context = context;
		this.world = world;
		context.events().subscribe(GameStartedEvent.class, event -> onGameStarted());
		context.events().subscribe(PublicAnnouncementEvent.class, event -> sendToMembers(
				new VirusPayloads.Lines(VirusPayloads.Lines.ANNOUNCEMENT, event.lines())));
		context.events().subscribe(PrivateNoticeEvent.class, event -> event.recipients().forEach(id -> world.online(id)
				.ifPresent(player -> {
					send(player, new VirusPayloads.Lines(VirusPayloads.Lines.NOTICE, List.of(event.text())));
					// Phone notices refresh the phone screen (incoming call, answer, new message…).
					if (event.text().startsWith("[Téléphone]") || event.text().startsWith("[Message")) {
						sendPhone(player);
					}
				})));
		context.events().subscribe(FinalRevealEvent.class, event -> {
			stopAllCameras();
			sendToMembers(new VirusPayloads.Lines(VirusPayloads.Lines.FINAL, event.lines()));
		});
		context.events().subscribe(NightStartedEvent.class, event -> {
			stopAllCameras();
			if (event.day() == 1) {
				sendVoteScreens();
			}
		});
		context.events().subscribe(DayEndedEvent.class, event -> stopAllCameras());
		context.events().subscribe(GamePausedEvent.class, event -> stopAllCameras());
		context.events().subscribe(PlayerEliminatedEvent.class, event -> {
			stopCamera(event.playerId());
			miniGames.cancel(event.playerId());
			sendContacts();
		});
		context.events().subscribe(GameFinishedEvent.class, event -> onGameFinished());
	}

	private GameEngine engine() {
		return context.engine();
	}

	/** Registers the client → server handlers. */
	public void registerReceivers() {
		ServerPlayNetworking.registerGlobalReceiver(VirusPayloads.Intent.TYPE, (payload, ctx) -> onIntent(ctx.player(), payload));
		ServerPlayNetworking.registerGlobalReceiver(VirusPayloads.MiniGameResult.TYPE, (payload, ctx) -> onMiniGameResult(ctx.player(), payload));
		ServerPlayNetworking.registerGlobalReceiver(VirusPayloads.PhoneMessage.TYPE, (payload, ctx) -> {
			ActionResult result = engine().sendMessage(ctx.player().getUUID(), payload.number(), payload.text());
			notice(ctx.player(), result.message());
			sendPhone(ctx.player());
		});
	}

	// ----------------------------------------------------------------- sending

	/** True when the client has the mod and received the payload. */
	static boolean send(ServerPlayer player, CustomPacketPayload payload) {
		if (!ServerPlayNetworking.canSend(player, payload.type())) {
			return false;
		}
		ServerPlayNetworking.send(player, payload);
		return true;
	}

	private void sendToMembers(CustomPacketPayload payload) {
		world.forEachSessionMember(player -> send(player, payload));
	}

	// ----------------------------------------------------------------- lifecycle

	private void onGameStarted() {
		GameSession session = engine().session().orElseThrow();
		int minimum = (int) (session.settings().revealMinimumMillis() / 1000);
		for (SessionPlayer player : session.players()) {
			world.online(player.id()).ifPresent(serverPlayer ->
					send(serverPlayer, new VirusPayloads.Reveal(RevealMessages.forPlayer(session, player), minimum)));
		}
		sendContacts();
	}

	/** Phone contacts: public numbers and names (VOICE_AND_COMMUNICATION §3). */
	private void sendContacts() {
		engine().session().ifPresent(session -> {
			List<String> contacts = session.circle().stream()
					.map(p -> "n° " + p.number() + " " + p.name() + (p.alive() ? "" : " (éliminé)")).toList();
			sendToMembers(new VirusPayloads.Lines(VirusPayloads.Lines.CONTACTS, contacts));
		});
	}

	private void onGameFinished() {
		watching.clear();
		miniGames.clear();
		if (world.server() != null) {
			for (ServerPlayer player : world.server().getPlayerList().getPlayers()) {
				send(player, VirusPayloads.Camera.off());
				send(player, VirusPayloads.Hud.none());
			}
		}
	}

	/** Spectators' text channel (VOICE_AND_COMMUNICATION §7); living players use the phone. */
	public boolean allowChat(ServerPlayer sender, Component message) {
		Optional<GameSession> session = engine().session();
		if (session.isEmpty()) {
			return true;
		}
		Optional<List<UUID>> recipients = com.virus.comms.ChatPolicy.recipients(session.get(), sender.getUUID());
		if (recipients.isEmpty()) {
			notice(sender, "Pas de chat pendant la partie : utilisez le téléphone (touche P).");
			return false;
		}
		Component line = Component.literal("[Spectateurs] " + sender.getName().getString() + " : ").withStyle(ChatFormatting.GRAY)
				.append(message);
		recipients.get().forEach(id -> world.online(id).ifPresent(player -> player.sendSystemMessage(line)));
		return false;
	}

	/** Every tick: camera leash. */
	void tick() {
		if (watching.isEmpty()) {
			return;
		}
		for (UUID id : List.copyOf(watching.keySet())) {
			Optional<ServerPlayer> player = world.online(id);
			if (player.isEmpty()) {
				watching.remove(id);
				continue;
			}
			Vec3 start = watching.get(id);
			if (player.get().isShiftKeyDown() || player.get().position().distanceTo(start) > CAMERA_LEASH) {
				stopCamera(id);
			}
		}
	}

	/** Every second: HUD (action bar for clients without the mod). */
	void tickSecond() {
		Optional<GameSession> session = engine().session();
		if (session.isEmpty()) {
			return;
		}
		long duration = engine().clock().durationMillis();
		long remaining = engine().clock().remainingMillis();
		boolean paused = engine().paused();
		world.forEachSessionMember(player -> {
			HudSnapshot hud = HudSnapshot.of(session.get(), player.getUUID(), duration, remaining, paused);
			String call = engine().phone().map(phone -> phone.status(player.getUUID())).orElse("");
			boolean sent = send(player, new VirusPayloads.Hud(true, hud.day(), hud.phaseLabel(), hud.virtualTime(),
					(float) hud.progress(), (int) hud.remainingSeconds(), hud.paused(), hud.spectator(), hud.phoneAvailable(), call));
			if (!sent) {
				String text = hud.phaseLabel() + (hud.virtualTime().isEmpty() ? "" : " — " + hud.virtualTime())
						+ (paused ? " (pause)" : engine().pauseRequested() ? " (pause à la fin des annonces)" : "");
				player.connection.send(new ClientboundSetActionBarTextPacket(Component.literal(text)));
			}
		});
	}

	// ----------------------------------------------------------------- terminals

	/** Right click on a block: opens the terminal whose marker stands on or next to it. */
	public InteractionResult onUseBlock(ServerPlayer player, ServerLevel level, BlockPos pos) {
		if (!engine().isRunning() || world.mapLevel().filter(mapLevel -> mapLevel == level).isEmpty()) {
			return InteractionResult.PASS;
		}
		MapDefinition map = context.map().current();
		Vec3 center = Vec3.atCenterOf(pos);
		Optional<MarkerDefinition> terminal = map.markers().stream()
				.filter(m -> m.type() == MarkerType.TERMINAL && m.terminalType() != null)
				.filter(m -> new Vec3(m.location().x(), m.location().y(), m.location().z()).distanceTo(center) <= 1.5)
				.findFirst();
		if (terminal.isEmpty()) {
			return InteractionResult.PASS;
		}
		openTerminal(player, terminal.get().terminalType());
		return InteractionResult.SUCCESS;
	}

	void openTerminal(ServerPlayer player, TerminalType type) {
		show(player, TerminalViews.forTerminal(engine(), context.map().current(), player.getUUID(), type));
	}

	private void show(ServerPlayer player, TerminalView view) {
		boolean sent = send(player, new VirusPayloads.Terminal(view.kind().name(), view.title(), view.lines(),
				view.options().stream().map(TerminalView.Option::id).toList(),
				view.options().stream().map(TerminalView.Option::label).toList(), view.actionLabel()));
		if (!sent) {
			player.sendSystemMessage(Component.literal("[VIRUS] Le mod VIRUS est requis côté client pour ce terminal.")
					.withStyle(ChatFormatting.RED));
		}
	}

	private void sendVoteScreens() {
		engine().session().ifPresent(session -> engine().rules().ifPresent(rules -> {
			TerminalView view = TerminalViews.vote(session, rules.infectionVotes());
			for (SessionPlayer terrorist : session.circle()) {
				if (terrorist.role() == Role.TERRORIST && terrorist.alive()) {
					world.online(terrorist.id()).ifPresent(player -> show(player, view));
				}
			}
		}));
	}

	// ----------------------------------------------------------------- intents

	private void onIntent(ServerPlayer player, VirusPayloads.Intent intent) {
		String action = intent.action();
		if (action.equals(VirusPayloads.Intent.CONFIRM_REVEAL)) {
			GameEngine.RevealOutcome outcome = engine().confirmReveal(player.getUUID());
			if (outcome == GameEngine.RevealOutcome.TOO_EARLY) {
				notice(player, "Prenez le temps de lire votre rôle avant de confirmer.");
			}
			return;
		}
		if (action.equals(VirusPayloads.Intent.CAMERA_EXIT)) {
			stopCamera(player.getUUID());
			return;
		}
		if (action.startsWith("phone_")) {
			onPhoneIntent(player, intent);
			return;
		}
		if (action.startsWith(VirusPayloads.Intent.ADMIN)) {
			onAdmin(player, action.substring(VirusPayloads.Intent.ADMIN.length()));
			return;
		}
		TerminalView.Kind kind;
		try {
			kind = TerminalView.Kind.valueOf(action);
		} catch (IllegalArgumentException e) {
			LOGGER.debug("Unknown intent ignored");
			return;
		}
		switch (kind) {
			case MEDICAL -> {
				ActionResult result = engine().medicalTest(player.getUUID());
				show(player, TerminalView.message("Borne médicale", result.message()));
			}
			case JOURNALIST -> notice(player, engine().investigate(player.getUUID(), intent.option()).message());
			case LAB -> startMiniGame(player, MiniGameKind.ANALYSIS);
			case CLONING -> startMiniGame(player, MiniGameKind.CLONING);
			case CAMERAS -> startCamera(player, intent.option());
			case VOTE -> {
				ActionResult result = engine().voteInfection(player.getUUID(), intent.option());
				if (result.success()) {
					sendVoteScreens();
				} else {
					notice(player, result.message());
				}
			}
			case MESSAGE -> {
			}
		}
	}

	private void notice(ServerPlayer player, String text) {
		if (!send(player, new VirusPayloads.Lines(VirusPayloads.Lines.NOTICE, List.of(text)))) {
			player.sendSystemMessage(Component.literal("[VIRUS] " + text));
		}
	}

	// ----------------------------------------------------------------- phone (phase 7)

	private void onPhoneIntent(ServerPlayer player, VirusPayloads.Intent intent) {
		UUID id = player.getUUID();
		ActionResult result = switch (intent.action()) {
			case VirusPayloads.Intent.PHONE_CALL -> engine().call(id, intent.option());
			case VirusPayloads.Intent.PHONE_ACCEPT -> engine().acceptCall(id);
			case VirusPayloads.Intent.PHONE_DECLINE -> engine().declineCall(id);
			case VirusPayloads.Intent.PHONE_HANG_UP -> engine().hangUp(id);
			default -> null;
		};
		if (result != null && !result.message().isEmpty()) {
			notice(player, result.message());
		}
		sendPhone(player);
	}

	/** The player's own phone; contacts are public (numbers and names), the rest is theirs only. */
	void sendPhone(ServerPlayer player) {
		Optional<GameSession> session = engine().session();
		if (session.isEmpty() || engine().phone().isEmpty()) {
			return;
		}
		var phone = engine().phone().get();
		UUID id = player.getUUID();
		List<SessionPlayer> others = session.get().circle().stream().filter(p -> p.alive() && !p.id().equals(id)).toList();
		var call = phone.callOf(id);
		send(player, new VirusPayloads.Phone(phone.available(id), phone.status(id),
				call.map(c -> !c.answered() && c.callee().equals(id)).orElse(false), call.isPresent(),
				others.stream().map(SessionPlayer::number).toList(),
				others.stream().map(p -> "n° " + p.number() + " " + p.name()).toList(),
				phone.conversations(id), phone.callLog(id)));
	}

	// ----------------------------------------------------------------- mini-games

	/** Opens the lab mini-game once the engine agrees the action is possible now. */
	public void startMiniGame(ServerPlayer player, MiniGameKind kind) {
		ActionResult ready = kind == MiniGameKind.ANALYSIS ? engine().prepareAnalysis(player.getUUID())
				: engine().prepareCloning(player.getUUID());
		if (!ready.success()) {
			notice(player, ready.message());
			return;
		}
		MiniGameService.Challenge challenge = miniGames.issue(player.getUUID(), kind, System.currentTimeMillis());
		if (!send(player, new VirusPayloads.MiniGame(challenge.token(), kind.title(), challenge.targets(),
				(int) challenge.timeLimitMillis()))) {
			miniGames.cancel(player.getUUID());
			notice(player, "Le mod VIRUS est requis côté client pour les mini-jeux.");
		}
	}

	private void onMiniGameResult(ServerPlayer player, VirusPayloads.MiniGameResult result) {
		Optional<MiniGameKind> kind = miniGames.pending(player.getUUID()).map(MiniGameService.Challenge::kind);
		MiniGameService.Verdict verdict = miniGames.report(player.getUUID(), result.token(), result.won(), System.currentTimeMillis());
		if (verdict == MiniGameService.Verdict.INVALID || kind.isEmpty()) {
			return;
		}
		if (verdict == MiniGameService.Verdict.LOST) {
			notice(player, "Mini-jeu raté. Vous pouvez réessayer tant que la journée dure.");
			return;
		}
		ActionResult done = kind.get() == MiniGameKind.ANALYSIS ? engine().analyze(player.getUUID()) : engine().cloneDna(player.getUUID());
		notice(player, done.message());
	}

	// ----------------------------------------------------------------- cameras

	/** GAMEPLAY_SYSTEMS §16: any living player, by day, at the monitors; live view without sound. */
	private void startCamera(ServerPlayer player, int index) {
		Optional<GameSession> session = engine().session();
		if (session.isEmpty() || session.get().phase() != GamePhase.DAY || engine().paused()
				|| session.get().player(player.getUUID()).filter(SessionPlayer::alive).isEmpty()) {
			notice(player, "Les caméras ne s'utilisent qu'en journée, par un joueur vivant.");
			return;
		}
		if (!context.roleWorld().nearTerminal(player.getUUID(), TerminalType.CAMERA_MONITOR)) {
			notice(player, "Approchez-vous des moniteurs.");
			return;
		}
		List<MarkerDefinition> cameras = TerminalViews.cameraMarkers(context.map().current());
		if (index < 0 || index >= cameras.size()) {
			return;
		}
		MarkerDefinition camera = cameras.get(index);
		watching.put(player.getUUID(), player.position());
		send(player, new VirusPayloads.Camera(true, camera.location().x(), camera.location().y(), camera.location().z(),
				camera.location().yaw(), camera.location().pitch()));
	}

	private void stopCamera(UUID playerId) {
		if (watching.remove(playerId) != null) {
			world.online(playerId).ifPresent(player -> send(player, VirusPayloads.Camera.off()));
		}
	}

	private void stopAllCameras() {
		for (UUID id : new ArrayList<>(watching.keySet())) {
			stopCamera(id);
		}
	}

	// ----------------------------------------------------------------- administration

	/** Technical administration screen (UI_UX_SPECIFICATION §9): never shows roles (ADR-004). */
	public void openAdmin(ServerPlayer player) {
		List<String> lines = new ArrayList<>();
		Optional<GameSession> session = engine().session();
		if (session.isEmpty()) {
			lines.add("Aucune partie en cours.");
		} else {
			GameSession game = session.get();
			long seconds = engine().clock().remainingMillis() / 1000;
			lines.add("Phase : " + HudSnapshot.label(game.phase(), game.day()) + ", reste " + seconds / 60 + ":"
					+ String.format("%02d", seconds % 60) + (engine().paused() ? " (pause)" : ""));
			for (SessionPlayer p : game.circle()) {
				lines.add("n° " + p.number() + " " + p.name() + (p.connected() ? "" : " (déconnecté)") + (p.alive() ? "" : " (éliminé)"));
			}
			lines.add("Spectateurs : " + game.spectators().size());
		}
		send(player, new VirusPayloads.Lines(VirusPayloads.Lines.ADMIN, lines));
	}

	private void onAdmin(ServerPlayer player, String command) {
		if (!HostPermission.isHost(player)) {
			LOGGER.warn("Administration intent refused for a non-host player");
			return;
		}
		switch (command) {
			case "pause" -> engine().pause();
			case "resume" -> engine().resume();
			case "skip" -> engine().skipIntroduction();
			case "stop" -> engine().stop("arrêtée par un hôte");
			default -> {
				return;
			}
		}
		openAdmin(player);
	}
}
