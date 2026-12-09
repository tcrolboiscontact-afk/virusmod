package com.virus.bootstrap;

import java.util.Optional;

/**
 * Versions and environment detected at startup. Built by the Fabric adapter, plain data so the
 * core stays testable without Minecraft.
 *
 * @param voiceChatVersion Simple Voice Chat version when the mod is loaded
 */
public record PlatformInfo(
		String modVersion,
		String minecraftVersion,
		String loaderVersion,
		String fabricApiVersion,
		String javaVersion,
		boolean physicalClient,
		Optional<String> voiceChatVersion) {

	public boolean voiceChatPresent() {
		return voiceChatVersion.isPresent();
	}
}
