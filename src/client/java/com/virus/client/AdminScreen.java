package com.virus.client;

import com.virus.integration.fabric.network.VirusPayloads;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/** Technical administration (hosts): status without any role, and the host actions. */
final class AdminScreen extends VirusScreen {
	AdminScreen(List<String> lines) {
		super("Administration VIRUS", lines);
	}

	@Override
	protected void init() {
		String[][] actions = {{"pause", "Pause"}, {"resume", "Reprendre"}, {"skip", "Passer l'intro"}, {"stop", "Arrêter"}};
		int x = (this.width - actions.length * 94) / 2;
		for (String[] action : actions) {
			this.addRenderableWidget(Button.builder(Component.literal(action[1]), button ->
					ClientPlayNetworking.send(new VirusPayloads.Intent(VirusPayloads.Intent.ADMIN + action[0], -1)))
					.bounds(x, this.height - 64, 90, 20).build());
			x += 94;
		}
		this.addRenderableWidget(Button.builder(Component.literal("Fermer"), button -> close())
				.bounds((this.width - 100) / 2, this.height - 38, 100, 20).build());
	}
}
