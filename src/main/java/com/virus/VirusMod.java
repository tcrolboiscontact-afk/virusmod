package com.virus;

import com.virus.bootstrap.VirusBootstrap;
import com.virus.command.VirusCommands;
import com.virus.core.VirusContext;
import com.virus.integration.fabric.FabricPlatform;
import com.virus.integration.fabric.GameWorldAdapter;
import com.virus.integration.fabric.MapDebugRenderer;
import com.virus.integration.fabric.RoleItems;
import com.virus.integration.fabric.UiBridge;
import com.virus.command.HostPermission;
import com.virus.command.RecoveryCommandsHint;
import com.virus.persistence.game.GameSaves;
import com.virus.integration.fabric.SkinBridge;
import com.virus.integration.fabric.VoiceBridge;
import com.virus.integration.fabric.WorldProtection;
import com.virus.integration.fabric.WorldRules;
import com.virus.integration.fabric.network.VirusPayloads;
import com.virus.lobby.LobbyService;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.GameType;

/** Common (client + dedicated server) entrypoint: wires the core to Fabric events. */
public final class VirusMod implements ModInitializer {
	private static VirusContext context;

	@Override
	public void onInitialize() {
		context = VirusBootstrap.start(FabricPlatform.detect(),
				FabricLoader.getInstance().getConfigDir().resolve(FabricPlatform.MOD_ID));
		MapDebugRenderer debug = new MapDebugRenderer(context.map());
		GameWorldAdapter world = new GameWorldAdapter(context);
		UiBridge ui = new UiBridge(context, world);
		RoleItems items = new RoleItems(context, world);
		SkinBridge skins = new SkinBridge(context);
		WorldRules worldRules = new WorldRules(context);
		WorldProtection protection = new WorldProtection(context);
		world.bind(ui, items, new VoiceBridge(context, world), skins);
		VirusPayloads.register();
		ui.registerReceivers();

		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
				VirusCommands.register(dispatcher, context, debug, ui));
		ServerLifecycleEvents.SERVER_STARTED.register(server -> {
			world.attach(server);
			skins.attach(server);
			worldRules.onServerStarted(server);
			// GAME_FLOW §11: a saved game waits for a host, or resumes alone after 60 s.
			if (context.saves().onServerStarted() != GameSaves.Status.NONE) {
				RecoveryCommandsHint.log(context.saves());
			}
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			if (context.persistence().provider().isDurable() && context.engine().isRunning()) {
				// SQLite: the game is kept and resumed at the next start (clock frozen meanwhile).
				context.saves().flush();
			} else {
				// Memory mode: a stop ends the game (GAME_FLOW §11).
				context.engine().stop("arrêt du serveur");
			}
			world.detach();
			skins.detach();
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			context.engine().tick();
			context.saves().tick(() -> server.getPlayerList().getPlayers().stream().anyMatch(HostPermission::isHost));
			world.tick();
			debug.tick(server);
		});

		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			ServerPlayer player = handler.getPlayer();
			worldRules.onJoin(server, player);
			skins.onJoin(player);
			if (context.saves().blocksLaunch() && HostPermission.isHost(player)) {
				RecoveryCommandsHint.lines(context.saves()).forEach(line ->
						player.sendSystemMessage(Component.literal(line).withStyle(ChatFormatting.YELLOW)));
			}
			LobbyService.JoinOutcome lobbyOutcome = context.lobby().onPlayerConnected(player.getUUID(), player.getName().getString());
			if (context.engine().isRunning()) {
				world.onJoin(player, context.engine().onPlayerConnected(player.getUUID()));
			} else if (lobbyOutcome == LobbyService.JoinOutcome.LATE_ARRIVAL) {
				player.setGameMode(GameType.SPECTATOR);
			} else if (lobbyOutcome == LobbyService.JoinOutcome.JOINED) {
				player.sendSystemMessage(Component.literal("[VIRUS] Bienvenue dans le lobby. « /virus ready » quand vous êtes prêt."));
			}
		});
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			ServerPlayer player = handler.getPlayer();
			context.lobby().onPlayerDisconnected(player.getUUID());
			context.engine().onPlayerDisconnected(player.getUUID());
			skins.onLeave(player.getUUID());
			debug.disable(player.getUUID());
		});

		// GAME_RULES §4: bedroom doors cannot be opened during the night.
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			if (level instanceof ServerLevel serverLevel && world.isLockedDoor(serverLevel, hit.getBlockPos())) {
				return InteractionResult.FAIL;
			}
			// Terminals (phase 6): right click on the block of a terminal marker.
			if (level instanceof ServerLevel serverLevel && player instanceof ServerPlayer serverPlayer
					&& hand == InteractionHand.MAIN_HAND) {
				InteractionResult terminal = ui.onUseBlock(serverPlayer, serverLevel, hit.getBlockPos());
				if (terminal != InteractionResult.PASS) {
					return terminal;
				}
			}
			// GAMEPLAY_SYSTEMS §18: no other block use nor placement outside creative mode.
			return protection.onUseBlock(player, level, hit.getBlockPos(), player.getItemInHand(hand));
		});
		PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, blockEntity) -> protection.allowsBreak(player, level));
		AttackBlockCallback.EVENT.register((player, level, hand, pos, direction) ->
				protection.allowsBreak(player, level) ? InteractionResult.PASS : InteractionResult.FAIL);
		// Role items (pistol, revolver, syringe, vial, sample); other items are protected (buckets, boats…).
		UseItemCallback.EVENT.register((player, level, hand) -> {
			InteractionResult role = items.onUseItem(player, player.getItemInHand(hand));
			return role != InteractionResult.PASS ? role : protection.onUseItem(player, level, player.getItemInHand(hand));
		});
		UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
			InteractionResult role = hand == InteractionHand.MAIN_HAND
					? items.onUseEntity(player, player.getItemInHand(hand), entity) : InteractionResult.PASS;
			return role != InteractionResult.PASS ? role : protection.onUseEntity(player, level, entity);
		});
		AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> protection.onAttackEntity(player, level, entity));
		// GAMEPLAY_SYSTEMS §18: no mob spawns.
		ServerEntityEvents.ALLOW_LOAD.register((entity, level, reason, flag) -> worldRules.allowsLoad(entity, reason));
		// VOICE_AND_COMMUNICATION §7: no public chat during a game, spectators have their own channel.
		ServerMessageEvents.ALLOW_CHAT_MESSAGE.register((message, sender, params) -> ui.allowChat(sender, message.decoratedContent()));
		// GAME_RULES §6: no vanilla damage during a game.
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
				!(entity instanceof ServerPlayer player && world.isProtected(player.getUUID())));
	}

	/** Services wired at startup. Only valid after {@link #onInitialize()}. */
	public static VirusContext context() {
		if (context == null) {
			throw new IllegalStateException("VIRUS is not initialized yet");
		}
		return context;
	}
}
