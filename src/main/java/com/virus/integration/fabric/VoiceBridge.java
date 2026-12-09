package com.virus.integration.fabric;

import com.virus.comms.PhoneService;
import com.virus.comms.VoiceRouter;
import com.virus.core.VirusContext;
import com.virus.game.GameSession;
import com.virus.game.SessionPlayer;
import com.virus.game.roles.Point;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Voice state for the Simple Voice Chat plugin. Built on the server thread every tick as an
 * immutable snapshot, read from the voice thread: the plugin never touches the game directly.
 */
public final class VoiceBridge {
	private static volatile Snapshot current = Snapshot.NONE;

	/** Everything the voice routing needs at one instant. */
	public record Snapshot(boolean running, boolean proximity, Set<UUID> alive, Set<UUID> members,
			Map<UUID, Point> positions, Map<UUID, UUID> partners, VoiceRouter router) {
		static final Snapshot NONE = new Snapshot(false, false, Set.of(), Set.of(), Map.of(), Map.of(), null);

		public List<VoiceRouter.Delivery> route(UUID speaker, Set<UUID> voiceConnected) {
			if (!running || router == null) {
				return List.of();
			}
			Set<UUID> online = new HashSet<>(members);
			online.retainAll(voiceConnected);
			return router.route(alive::contains, proximity, speaker, online, Optional.ofNullable(partners.get(speaker)),
					id -> Optional.ofNullable(positions.get(id)));
		}
	}

	private final VirusContext context;
	private final GameWorldAdapter world;

	public VoiceBridge(VirusContext context, GameWorldAdapter world) {
		this.context = context;
		this.world = world;
	}

	public static Snapshot current() {
		return current;
	}

	/** Server thread, every tick. */
	void tick() {
		Optional<GameSession> session = context.engine().session();
		if (session.isEmpty()) {
			current = Snapshot.NONE;
			return;
		}
		GameSession game = session.get();
		VoiceRouter router = new VoiceRouter(context.config().current().communication().proximityVoice());
		Set<UUID> alive = new HashSet<>();
		Set<UUID> members = new HashSet<>(game.spectators());
		Map<UUID, Point> positions = new HashMap<>();
		Map<UUID, UUID> partners = new HashMap<>();
		Optional<PhoneService> phone = context.engine().phone();
		for (SessionPlayer player : game.players()) {
			members.add(player.id());
			if (player.alive()) {
				alive.add(player.id());
			}
			phone.flatMap(p -> p.activePartner(player.id())).ifPresent(partner -> partners.put(player.id(), partner));
		}
		for (UUID id : members) {
			world.online(id).ifPresent(p -> positions.put(id, new Point(p.getX(), p.getEyeY(), p.getZ())));
		}
		boolean proximity = router.proximityEnabled(game.phase(), context.engine().paused());
		current = new Snapshot(true, proximity, Set.copyOf(alive), Set.copyOf(members), Map.copyOf(positions),
				Map.copyOf(partners), router);
	}
}
