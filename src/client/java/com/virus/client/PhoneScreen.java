package com.virus.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/**
 * Full-screen phone (UI_UX_SPECIFICATION §4): contacts (public numbers and names). Calls and messages
 * are wired with the communications in phase 7.
 */
final class PhoneScreen extends VirusScreen {
	PhoneScreen() {
		super("Téléphone", lines());
	}

	private static List<String> lines() {
		List<String> lines = new ArrayList<>();
		lines.add(ClientState.hud.phone() ? "Contacts :" : "Téléphone indisponible pour le moment.");
		lines.addAll(ClientState.contacts);
		lines.add("");
		lines.add("Appels et messages : disponibles avec les communications (phase 7).");
		return lines;
	}

	@Override
	public int panelWidth() {
		return Math.max(super.panelWidth(), Math.min(this.width - 20, 640));
	}

	@Override
	protected void init() {
		this.addRenderableWidget(Button.builder(Component.literal("Fermer"), button -> close())
				.bounds((this.width - 100) / 2, this.height - 38, 100, 20).build());
	}
}
