package com.virus.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Base of the VIRUS screens: a title and wrapped lines in a centred panel; never pauses the game. */
abstract class VirusScreen extends Screen {
	protected final List<String> lines;

	protected VirusScreen(String title, List<String> lines) {
		super(Component.literal(title));
		this.lines = List.copyOf(lines);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	protected int panelWidth() {
		return Math.min(this.width - 20, 420);
	}

	protected int left() {
		return (this.width - panelWidth()) / 2;
	}

	/** Lines wrapped to the panel width. */
	protected List<String> wrapped() {
		List<String> result = new ArrayList<>();
		int max = panelWidth() - 16;
		for (String line : lines) {
			StringBuilder current = new StringBuilder();
			for (String word : line.split(" ")) {
				String candidate = current.isEmpty() ? word : current + " " + word;
				if (this.font.width(candidate) > max && !current.isEmpty()) {
					result.add(current.toString());
					current = new StringBuilder(word);
				} else {
					current = new StringBuilder(candidate);
				}
			}
			result.add(current.toString());
		}
		return result;
	}

	/** Height used by the title and the text, from the top of the panel. */
	protected int textBottom() {
		return 40 + wrapped().size() * 11;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		super.extractRenderState(graphics, mouseX, mouseY, delta);
		int left = left();
		graphics.fill(left, 10, left + panelWidth(), this.height - 10, 0xC0101018);
		String title = this.title.getString();
		graphics.text(this.font, title, (this.width - this.font.width(title)) / 2, 20, 0xFFFFD27F, false);
		int y = 40;
		for (String line : wrapped()) {
			graphics.text(this.font, line, left + 8, y, 0xFFFFFFFF, false);
			y += 11;
		}
	}

	protected static void close() {
		Minecraft.getInstance().gui.setScreen(null);
	}
}
