package com.virus;

import com.virus.bootstrap.VirusBootstrap;
import com.virus.command.VirusCommands;
import com.virus.core.VirusContext;
import com.virus.integration.fabric.FabricPlatform;
import com.virus.integration.fabric.MapDebugRenderer;
import com.virus.lobby.LobbyService;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;

/** Common (client + dedicated server) entrypoint. */
public final class VirusMod implements ModInitializer {
	private static VirusContext context;

	@Override
	public void onInitialize() {
		context = VirusBootstrap.start(FabricPlatform.detect(),
				FabricLoader.getInstance().getConfigDir().resolve(FabricPlatform.MOD_ID));
		MapDebugRenderer debug = new MapDebugRenderer(context.map());

		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
				VirusCommands.register(dispatcher, context, debug));
		ServerTickEvents.END_SERVER_TICK.register(debug::tick);

		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			ServerPlayer player = handler.getPlayer();
			LobbyService.JoinOutcome outcome = context.lobby().onPlayerConnected(player.getUUID(), player.getName().getString());
			if (outcome == LobbyService.JoinOutcome.LATE_ARRIVAL) {
				// Decision 2026-12-09: a player arriving after the lock becomes a spectator.
				player.setGameMode(GameType.SPECTATOR);
				player.sendSystemMessage(Component.literal("[VIRUS] Une partie est en cours : vous la suivez en spectateur."));
			} else if (outcome == LobbyService.JoinOutcome.JOINED) {
				player.sendSystemMessage(Component.literal("[VIRUS] Bienvenue dans le lobby. « /virus ready » quand vous êtes prêt."));
			}
		});
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			ServerPlayer player = handler.getPlayer();
			context.lobby().onPlayerDisconnected(player.getUUID());
			debug.disable(player.getUUID());
		});
	}

	/** Services wired at startup. Only valid after {@link #onInitialize()}. */
	public static VirusContext context() {
		if (context == null) {
			throw new IllegalStateException("VIRUS is not initialized yet");
		}
		return context;
	}
}
