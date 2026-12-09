package com.virus;

import com.virus.bootstrap.VirusBootstrap;
import com.virus.command.VirusCommands;
import com.virus.core.VirusContext;
import com.virus.integration.fabric.FabricPlatform;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.loader.api.FabricLoader;

/** Common (client + dedicated server) entrypoint. */
public final class VirusMod implements ModInitializer {
	private static VirusContext context;

	@Override
	public void onInitialize() {
		context = VirusBootstrap.start(FabricPlatform.detect(),
				FabricLoader.getInstance().getConfigDir().resolve(FabricPlatform.MOD_ID));
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
				VirusCommands.register(dispatcher, context));
	}

	/** Services wired at startup. Only valid after {@link #onInitialize()}. */
	public static VirusContext context() {
		if (context == null) {
			throw new IllegalStateException("VIRUS is not initialized yet");
		}
		return context;
	}
}
