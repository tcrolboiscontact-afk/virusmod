package com.virus.client;

import com.virus.integration.fabric.network.VirusPayloads;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/** Terminal, laboratory, medical, camera and vote screens: options and/or one action, sent as intents. */
final class TerminalScreen extends VirusScreen {
	private final VirusPayloads.Terminal terminal;

	TerminalScreen(VirusPayloads.Terminal terminal) {
		super(terminal.title(), terminal.lines());
		this.terminal = terminal;
	}

	@Override
	protected void init() {
		int top = textBottom() + 8;
		int columns = Math.max(1, (panelWidth() - 16) / 130);
		int count = Math.min(terminal.optionIds().size(), terminal.optionLabels().size());
		for (int i = 0; i < count; i++) {
			int id = terminal.optionIds().get(i);
			int x = left() + 8 + (i % columns) * 130;
			int y = top + (i / columns) * 24;
			this.addRenderableWidget(Button.builder(Component.literal(terminal.optionLabels().get(i)), button -> {
				ClientPlayNetworking.send(new VirusPayloads.Intent(terminal.kind(), id));
				close();
			}).bounds(x, y, 124, 20).build());
		}
		if (!terminal.actionLabel().isEmpty()) {
			this.addRenderableWidget(Button.builder(Component.literal(terminal.actionLabel()), button -> {
				ClientPlayNetworking.send(new VirusPayloads.Intent(terminal.kind(), -1));
				close();
			}).bounds((this.width - 180) / 2, this.height - 64, 180, 20).build());
		}
		this.addRenderableWidget(Button.builder(Component.literal("Fermer"), button -> close())
				.bounds((this.width - 100) / 2, this.height - 38, 100, 20).build());
	}
}
