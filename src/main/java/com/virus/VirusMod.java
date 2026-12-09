package com.virus;

import com.virus.bootstrap.VirusBootstrap;
import com.virus.command.VirusCommands;
import com.virus.core.VirusContext;
import com.virus.integration.fabric.FabricPlatform;
import com.virus.integration.fabric.GameWorldAdapter;
import com.virus.integration.fabric.MapDebugRenderer;
import com.virus.lobby.LobbyService;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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

		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
				VirusCommands.register(dispatcher, context, debug));
		ServerLifecycleEvents.SERVER_STARTED.register(world::attach);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			// Memory mode: a stop ends the game (GAME_FLOW §11). Recovery arrives with SQLite in phase 8.
			context.engine().stop("arrêt du serveur");
			world.detach();
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			context.engine().tick();
			world.tick();
			debug.tick(server);
		});

		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			ServerPlayer player = handler.getPlayer();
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
			debug.disable(player.getUUID());
		});

		// GAME_RULES §4: bedroom doors cannot be opened during the night.
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			if (level instanceof ServerLevel serverLevel && world.isLockedDoor(serverLevel, hit.getBlockPos())) {
				return InteractionResult.FAIL;
			}
			return InteractionResult.PASS;
		});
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
