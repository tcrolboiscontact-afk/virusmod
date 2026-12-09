package com.virus.integration.voice;

import com.virus.comms.VoiceRouter;
import com.virus.core.VirusLog;
import com.virus.integration.fabric.VoiceBridge;
import de.maxhenkel.voicechat.api.VoicechatConnection;
import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.VoicechatServerApi;
import de.maxhenkel.voicechat.api.events.CreateGroupEvent;
import de.maxhenkel.voicechat.api.events.EventRegistration;
import de.maxhenkel.voicechat.api.events.JoinGroupEvent;
import de.maxhenkel.voicechat.api.events.MicrophonePacketEvent;
import de.maxhenkel.voicechat.api.events.VoicechatServerStartedEvent;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;

/**
 * Simple Voice Chat plugin (ADR-006): during a game, VIRUS takes over the routing of every microphone
 * packet (proximity, calls, asymmetric range, spectators) and forbids voice groups. Outside a game,
 * Simple Voice Chat behaves normally. Never records or logs any audio.
 */
public final class VirusVoicePlugin implements VoicechatPlugin {
	private static final Logger LOGGER = VirusLog.get("voice");
	private volatile VoicechatServerApi api;

	@Override
	public String getPluginId() {
		return "virus";
	}

	@Override
	public void registerEvents(EventRegistration registration) {
		registration.registerEvent(VoicechatServerStartedEvent.class, event -> {
			api = event.getVoicechat();
			LOGGER.info("Simple Voice Chat plugin ready");
		});
		registration.registerEvent(MicrophonePacketEvent.class, this::onMicrophone);
		registration.registerEvent(JoinGroupEvent.class, event -> {
			if (VoiceBridge.current().running()) {
				event.cancel();
			}
		});
		registration.registerEvent(CreateGroupEvent.class, event -> {
			if (VoiceBridge.current().running()) {
				event.cancel();
			}
		});
	}

	private void onMicrophone(MicrophonePacketEvent event) {
		VoiceBridge.Snapshot snapshot = VoiceBridge.current();
		VoicechatServerApi server = api;
		VoicechatConnection sender = event.getSenderConnection();
		if (!snapshot.running() || server == null || sender == null) {
			return;
		}
		UUID speaker = sender.getPlayer().getUuid();
		if (!snapshot.members().contains(speaker)) {
			return;
		}
		event.cancel();
		Set<UUID> connected = new HashSet<>();
		for (UUID member : snapshot.members()) {
			VoicechatConnection connection = server.getConnectionOf(member);
			if (connection != null && connection.isConnected() && !connection.isDisabled()) {
				connected.add(member);
			}
		}
		for (VoiceRouter.Delivery delivery : snapshot.route(speaker, connected)) {
			VoicechatConnection listener = server.getConnectionOf(delivery.listenerId());
			if (listener == null) {
				continue;
			}
			if (delivery.mode() == VoiceRouter.Mode.DIRECT) {
				server.sendStaticSoundPacketTo(listener, event.getPacket().staticSoundPacketBuilder().build());
			} else {
				server.sendEntitySoundPacketTo(listener, event.getPacket().entitySoundPacketBuilder()
						.entityUuid(speaker).distance(delivery.range()).build());
			}
		}
	}
}
