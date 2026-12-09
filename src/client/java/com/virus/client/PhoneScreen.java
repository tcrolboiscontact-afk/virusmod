package com.virus.client;

import com.virus.integration.fabric.network.VirusPayloads;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

/**
 * Full-screen phone (UI_UX_SPECIFICATION §4, VOICE_AND_COMMUNICATION §3, §6): contacts, call,
 * accept, decline, hang up, messages, conversations and call log. Shows only what the server sent;
 * every action is an intent the server validates.
 */
final class PhoneScreen extends VirusScreen {
	private final VirusPayloads.Phone phone;
	private EditBox message;
	private int selected = -1;

	PhoneScreen(VirusPayloads.Phone phone) {
		super("Téléphone", lines(phone));
		this.phone = phone;
	}

	private static List<String> lines(VirusPayloads.Phone phone) {
		List<String> lines = new ArrayList<>();
		lines.add(!phone.available() ? "Téléphone indisponible pour le moment."
				: phone.status().isEmpty() ? "Aucun appel en cours." : phone.status());
		lines.add("");
		lines.add("Messages :");
		lines.addAll(phone.conversations().isEmpty() ? List.of("(aucun)") : tail(phone.conversations(), 8));
		lines.add("Journal d'appels :");
		lines.addAll(phone.callLog().isEmpty() ? List.of("(aucun)") : tail(phone.callLog(), 4));
		return lines;
	}

	private static List<String> tail(List<String> list, int count) {
		return list.subList(Math.max(0, list.size() - count), list.size());
	}

	@Override
	public int panelWidth() {
		return Math.max(super.panelWidth(), Math.min(this.width - 20, 640));
	}

	/** Whether a phone screen is on display (refreshed by the server's answers). */
	static boolean open;

	@Override
	public void removed() {
		open = false;
	}

	@Override
	protected void init() {
		open = true;
		int left = left() + 8;
		int y = Math.min(textBottom() + 6, this.height - 130);
		// Contacts: one button each, selecting the target of a call or a message.
		int x = left;
		for (int i = 0; i < phone.contactNumbers().size(); i++) {
			int index = i;
			String label = phone.contactLabels().get(i);
			int w = Math.min(150, this.font.width(label) + 12);
			if (x + w > left() + panelWidth() - 8) {
				x = left;
				y += 22;
			}
			Button button = Button.builder(Component.literal(label), b -> selected = index).bounds(x, y, w, 20).build();
			button.active = phone.available();
			this.addRenderableWidget(button);
			x += w + 4;
		}
		y += 26;
		message = new EditBox(this.font, left, y, panelWidth() - 16 - 180, 20, Component.literal("Message"));
		message.setMaxLength(200);
		message.setEditable(phone.available());
		this.addRenderableWidget(message);
		addButton("Envoyer", left + panelWidth() - 16 - 172, y, 84, phone.available(), () -> {
			if (selected >= 0 && !message.getValue().isBlank()) {
				ClientPlayNetworking.send(new VirusPayloads.PhoneMessage(phone.contactNumbers().get(selected), message.getValue()));
				message.setValue("");
			}
		});
		addButton("Appeler", left + panelWidth() - 16 - 84, y, 84, phone.available() && !phone.inCall(), () -> {
			if (selected >= 0) {
				intent(VirusPayloads.Intent.PHONE_CALL, phone.contactNumbers().get(selected));
			}
		});
		y += 26;
		addButton("Décrocher", left, y, 90, phone.incoming(), () -> intent(VirusPayloads.Intent.PHONE_ACCEPT, -1));
		addButton("Refuser", left + 94, y, 90, phone.incoming(), () -> intent(VirusPayloads.Intent.PHONE_DECLINE, -1));
		addButton("Raccrocher", left + 188, y, 90, phone.inCall() && !phone.incoming(), () -> intent(VirusPayloads.Intent.PHONE_HANG_UP, -1));
		addButton("Fermer", left() + panelWidth() - 8 - 90, y, 90, true, VirusScreen::close);
	}

	private void addButton(String label, int x, int y, int w, boolean active, Runnable action) {
		Button button = Button.builder(Component.literal(label), b -> action.run()).bounds(x, y, w, 20).build();
		button.active = active;
		this.addRenderableWidget(button);
	}

	private static void intent(String action, int option) {
		ClientPlayNetworking.send(new VirusPayloads.Intent(action, option));
	}

	@Override
	public void extractRenderState(net.minecraft.client.gui.GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		super.extractRenderState(graphics, mouseX, mouseY, delta);
		String target = selected >= 0 ? "Destinataire : " + phone.contactLabels().get(selected) : "Choisissez un contact.";
		graphics.text(this.font, target, left() + 8, this.height - 24, 0xFFAAAAAA, false);
	}
}
