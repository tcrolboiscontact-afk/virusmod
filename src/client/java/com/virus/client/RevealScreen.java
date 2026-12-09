package com.virus.client;

import com.virus.integration.fabric.network.VirusPayloads;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/** Private reveal (GAME_FLOW §3): the confirm button unlocks after the minimum reading time. */
final class RevealScreen extends VirusScreen {
	private final long unlockAt;
	private Button confirm;

	RevealScreen(List<String> lines, int minimumSeconds) {
		super("Révélation privée", lines);
		this.unlockAt = System.currentTimeMillis() + minimumSeconds * 1000L;
	}

	@Override
	protected void init() {
		confirm = Button.builder(Component.literal("J'ai lu mon rôle"), button -> {
			ClientPlayNetworking.send(new VirusPayloads.Intent(VirusPayloads.Intent.CONFIRM_REVEAL, -1));
			close();
		}).bounds((this.width - 160) / 2, this.height - 40, 160, 20).build();
		confirm.active = false;
		this.addRenderableWidget(confirm);
	}

	@Override
	public void tick() {
		super.tick();
		if (confirm != null) {
			confirm.active = System.currentTimeMillis() >= unlockAt;
		}
	}
}
