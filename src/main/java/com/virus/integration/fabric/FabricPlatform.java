package com.virus.integration.fabric;

import com.virus.bootstrap.PlatformInfo;
import net.fabricmc.api.EnvType;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;

/** Fabric adapter: reads versions and environment from Fabric Loader. */
public final class FabricPlatform {
	public static final String MOD_ID = "virus";
	/** Mod id of Simple Voice Chat. */
	public static final String VOICE_CHAT_MOD_ID = "voicechat";

	private FabricPlatform() {
	}

	public static PlatformInfo detect() {
		FabricLoader loader = FabricLoader.getInstance();
		return new PlatformInfo(
				version(loader, MOD_ID),
				version(loader, "minecraft"),
				version(loader, "fabricloader"),
				version(loader, "fabric-api"),
				Runtime.version().toString(),
				loader.getEnvironmentType() == EnvType.CLIENT,
				loader.getModContainer(VOICE_CHAT_MOD_ID).map(FabricPlatform::friendlyVersion));
	}

	private static String version(FabricLoader loader, String modId) {
		return loader.getModContainer(modId).map(FabricPlatform::friendlyVersion).orElse("?");
	}

	private static String friendlyVersion(ModContainer container) {
		return container.getMetadata().getVersion().getFriendlyString();
	}
}
