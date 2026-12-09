package com.virus.client;

import java.util.List;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/** Read-only screen: final reveal. */
final class LinesScreen extends VirusScreen {
	LinesScreen(String title, List<String> lines) {
		super(title, lines);
	}

	@Override
	protected void init() {
		this.addRenderableWidget(Button.builder(Component.literal("Fermer"), button -> close())
				.bounds((this.width - 100) / 2, this.height - 38, 100, 20).build());
	}
}
