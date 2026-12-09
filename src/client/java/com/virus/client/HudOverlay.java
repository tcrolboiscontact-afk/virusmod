package com.virus.client;

import java.util.List;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Minimal HUD (UI_UX_SPECIFICATION §3): day, virtual hour, phase and a discreet progress bar at the
 * top; public announcements under it; private notices bottom right for 8 s.
 */
final class HudOverlay {
	private HudOverlay() {
	}

	static void extract(GuiGraphicsExtractor graphics, DeltaTracker delta) {
		Minecraft minecraft = Minecraft.getInstance();
		if (!ClientState.hud.inGame()) {
			return;
		}
		Font font = minecraft.font;
		int width = minecraft.getWindow().getGuiScaledWidth();
		int height = minecraft.getWindow().getGuiScaledHeight();

		var hud = ClientState.hud;
		String status = hud.phase() + (hud.time().isEmpty() ? "" : "  ·  " + hud.time())
				+ (hud.paused() ? "  ·  PAUSE" : "") + (hud.spectator() ? "  ·  Spectateur" : "")
				+ (hud.call().isEmpty() ? "" : "  ·  " + hud.call());
		int textWidth = font.width(status);
		int x = (width - textWidth) / 2;
		graphics.fill(x - 6, 2, x + textWidth + 6, 16, 0x80000000);
		graphics.text(font, status, x, 5, 0xFFFFFFFF, false);
		int barWidth = textWidth + 12;
		graphics.fill(x - 6, 16, x - 6 + (int) (barWidth * hud.progress()), 17, 0xC0FFAA00);

		if (System.currentTimeMillis() < ClientState.announcementUntil) {
			List<String> lines = ClientState.announcement;
			int y = 24;
			int boxWidth = lines.stream().mapToInt(font::width).max().orElse(0);
			int left = (width - boxWidth) / 2;
			graphics.fill(left - 6, y - 4, left + boxWidth + 6, y + lines.size() * 11 + 2, 0xA0000000);
			for (String line : lines) {
				graphics.text(font, line, (width - font.width(line)) / 2, y, 0xFFFFD27F, false);
				y += 11;
			}
		}

		List<ClientState.TimedLine> notices = ClientState.activeNotices();
		int y = height - 60 - notices.size() * 12;
		for (ClientState.TimedLine notice : notices) {
			String text = notice.text();
			int w = font.width(text);
			graphics.fill(width - w - 12, y - 2, width - 4, y + 10, 0xA0000000);
			graphics.text(font, text, width - w - 8, y, 0xFFFFFFFF, false);
			y += 12;
		}
	}
}
