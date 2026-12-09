package com.virus.client;

import com.virus.integration.fabric.network.VirusPayloads;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/**
 * Laboratory mini-game (ROLES_SPECIFICATION §3): click every target before the time runs out.
 * The result is only a report; the server decides.
 */
final class MiniGameScreen extends VirusScreen {
	private final VirusPayloads.MiniGame game;
	private final List<Button> targets = new ArrayList<>();
	private final Random random = new Random();
	private long deadline;
	private boolean reported;

	MiniGameScreen(VirusPayloads.MiniGame game) {
		super(game.title(), List.of("Cliquez sur toutes les cibles avant la fin du temps."));
		this.game = game;
	}

	@Override
	protected void init() {
		if (deadline == 0) {
			deadline = System.currentTimeMillis() + game.timeLimitMillis();
		}
		targets.clear();
		int top = textBottom() + 10;
		int areaWidth = panelWidth() - 40;
		int areaHeight = Math.max(40, this.height - top - 40);
		for (int i = 0; i < game.targets(); i++) {
			int x = left() + 10 + random.nextInt(Math.max(1, areaWidth));
			int y = top + random.nextInt(Math.max(1, areaHeight - 20));
			Button target = Button.builder(Component.literal("◆"), button -> {
				button.visible = false;
				button.active = false;
				if (targets.stream().noneMatch(b -> b.visible)) {
					report(true);
				}
			}).bounds(x, y, 20, 20).build();
			targets.add(target);
			this.addRenderableWidget(target);
		}
	}

	@Override
	public void tick() {
		super.tick();
		if (!reported && System.currentTimeMillis() > deadline) {
			report(false);
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		super.extractRenderState(graphics, mouseX, mouseY, delta);
		long left = Math.max(0, deadline - System.currentTimeMillis());
		String timer = String.format("%.1f s", left / 1000.0);
		graphics.text(this.font, timer, (this.width - this.font.width(timer)) / 2, this.height - 30, 0xFFFF5555, false);
	}

	@Override
	public void onClose() {
		report(false);
	}

	private void report(boolean won) {
		if (reported) {
			return;
		}
		reported = true;
		ClientPlayNetworking.send(new VirusPayloads.MiniGameResult(game.token(), won));
		close();
	}
}
