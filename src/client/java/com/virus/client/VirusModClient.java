package com.virus.client;

import com.virus.core.VirusLog;
import net.fabricmc.api.ClientModInitializer;

/**
 * Client entrypoint. The mod is required on the client (reveal screen, phone, mini-games,
 * cameras); client features arrive in roadmap phase 6.
 */
public final class VirusModClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		VirusLog.get("client").info("VIRUS client initialized");
	}
}
