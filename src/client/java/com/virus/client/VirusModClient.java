package com.virus.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.virus.core.VirusLog;
import com.virus.integration.fabric.network.VirusPayloads;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

/**
 * Client entrypoint (phase 6): HUD, reveal, announcements, notices, terminals, mini-games, phone,
 * cameras, final screen and administration. Every screen shows only what the server sent.
 */
public final class VirusModClient implements ClientModInitializer {
	private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("virus", "virus"));
	private static KeyMapping phoneKey;

	@Override
	public void onInitializeClient() {
		ClientPlayNetworking.registerGlobalReceiver(VirusPayloads.Hud.TYPE, (payload, context) -> {
			ClientState.hud = payload;
			if (!payload.inGame()) {
				CameraView.stop();
				ClientState.reset();
			}
		});
		ClientPlayNetworking.registerGlobalReceiver(VirusPayloads.Reveal.TYPE, (payload, context) ->
				open(new RevealScreen(payload.lines(), payload.minimumSeconds())));
		ClientPlayNetworking.registerGlobalReceiver(VirusPayloads.Lines.TYPE, (payload, context) -> {
			switch (payload.kind()) {
				case VirusPayloads.Lines.ANNOUNCEMENT -> ClientState.announce(payload.lines());
				case VirusPayloads.Lines.NOTICE -> payload.lines().forEach(ClientState::notice);
				case VirusPayloads.Lines.FINAL -> open(new LinesScreen("Révélation finale", payload.lines()));
				case VirusPayloads.Lines.ADMIN -> open(new AdminScreen(payload.lines()));
				case VirusPayloads.Lines.CONTACTS -> ClientState.contacts = payload.lines();
				default -> {
				}
			}
		});
		ClientPlayNetworking.registerGlobalReceiver(VirusPayloads.Terminal.TYPE, (payload, context) -> open(new TerminalScreen(payload)));
		ClientPlayNetworking.registerGlobalReceiver(VirusPayloads.MiniGame.TYPE, (payload, context) -> open(new MiniGameScreen(payload)));
		ClientPlayNetworking.registerGlobalReceiver(VirusPayloads.Camera.TYPE, (payload, context) -> CameraView.apply(payload));
		// The server answers phone_open and every phone change; refresh only if the phone is open or requested.
		ClientPlayNetworking.registerGlobalReceiver(VirusPayloads.Phone.TYPE, (payload, context) -> {
			if (PhoneScreen.open || ClientState.phoneRequested) {
				ClientState.phoneRequested = false;
				open(new PhoneScreen(payload));
			}
		});
		ClientPlayNetworking.registerGlobalReceiver(VirusPayloads.Skins.TYPE, (payload, context) -> RoleplaySkins.apply(payload));
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			RoleplaySkins.clear();
			CameraView.stop();
			ClientState.reset();
		});

		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, Identifier.fromNamespaceAndPath("virus", "hud"), HudOverlay::extract);

		phoneKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.virus.phone", InputConstants.Type.KEYSYM,
				InputConstants.KEY_P, CATEGORY));
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (phoneKey.consumeClick()) {
				if (ClientState.hud.inGame() && !ClientState.hud.spectator()) {
					ClientState.phoneRequested = true;
					ClientPlayNetworking.send(new VirusPayloads.Intent(VirusPayloads.Intent.PHONE_OPEN, -1));
				}
			}
			// Sneaking leaves the camera view (the server checks it too).
			if (CameraView.active() && client.options.keyShift.isDown()) {
				CameraView.stop();
				ClientPlayNetworking.send(new VirusPayloads.Intent(VirusPayloads.Intent.CAMERA_EXIT, -1));
			}
		});
		VirusLog.get("client").info("VIRUS client initialized");
	}

	private static void open(net.minecraft.client.gui.screens.Screen screen) {
		Minecraft.getInstance().gui.setScreen(screen);
	}
}
