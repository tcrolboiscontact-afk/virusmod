package com.virus.ui;

import com.virus.game.GameEngine;
import com.virus.game.GameSession;
import com.virus.game.Role;
import com.virus.game.SessionPlayer;
import com.virus.map.MapDefinition;
import com.virus.map.MarkerDefinition;
import com.virus.map.MarkerType;
import com.virus.map.TerminalType;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Builds the terminal screens. Eligibility is re-checked by the engine when the player acts. */
public final class TerminalViews {
	private TerminalViews() {
	}

	public static TerminalView forTerminal(GameEngine engine, MapDefinition map, UUID viewer, TerminalType type) {
		Optional<GameSession> session = engine.session();
		if (session.isEmpty()) {
			return TerminalView.message("Terminal", "Aucune partie en cours.");
		}
		Optional<SessionPlayer> player = session.get().player(viewer).filter(SessionPlayer::alive);
		if (player.isEmpty()) {
			return TerminalView.message("Terminal", "Réservé aux joueurs vivants.");
		}
		return switch (type) {
			case MEDICAL -> medical(engine, player.get());
			case JOURNALIST -> journalist(session.get(), player.get());
			case LAB -> new TerminalView(TerminalView.Kind.LAB, "Laboratoire",
					List.of("Utilisez l'échantillon d'ADN sur l'ordinateur, puis réussissez l'analyse."), List.of(), "Analyser l'échantillon");
			case CLONING_CELL -> new TerminalView(TerminalView.Kind.CLONING, "Cellule de clonage",
					List.of("Le porteur d'anticorps doit se trouver dans la cellule pendant le clonage."), List.of(), "Lancer le clonage");
			case CAMERA_MONITOR -> cameras(map);
		};
	}

	private static TerminalView medical(GameEngine engine, SessionPlayer player) {
		if (player.role() != Role.ORDINARY_CITIZEN) {
			return TerminalView.message("Borne médicale", "Cette borne est réservée aux citoyens ordinaires.");
		}
		boolean used = engine.roleActions().map(roles -> roles.medicalUsed(player.id())).orElse(true);
		if (used) {
			return TerminalView.message("Borne médicale", "Vous avez déjà utilisé votre test médical.");
		}
		return new TerminalView(TerminalView.Kind.MEDICAL, "Borne médicale",
				List.of("Un seul test par partie. Le résultat est privé."), List.of(), "Lancer le test");
	}

	private static TerminalView journalist(GameSession session, SessionPlayer player) {
		if (player.role() != Role.JOURNALIST) {
			return TerminalView.message("Terminal d'enquête", "Accès refusé.");
		}
		return new TerminalView(TerminalView.Kind.JOURNALIST, "Terminal d'enquête",
				List.of("Choisissez un joueur vivant. Restez près du terminal pendant l'enquête."), livingPlayers(session), "");
	}

	/** Night 1: each terrorist picks a target and sees the current choices (ROLES_SPECIFICATION §2). */
	public static TerminalView vote(GameSession session, Map<UUID, Integer> votes) {
		List<String> lines = new ArrayList<>();
		lines.add("Choisissez la cible de l'infection. Vous pouvez changer d'avis jusqu'à la fin de la nuit.");
		for (SessionPlayer terrorist : session.circle()) {
			if (terrorist.role() == Role.TERRORIST && terrorist.alive()) {
				Integer vote = votes.get(terrorist.id());
				lines.add(terrorist.name() + " : " + (vote == null ? "aucun choix" : "n° " + vote));
			}
		}
		return new TerminalView(TerminalView.Kind.VOTE, "Infection", lines, livingPlayers(session), "");
	}

	private static List<TerminalView.Option> livingPlayers(GameSession session) {
		return session.circle().stream().filter(SessionPlayer::alive)
				.map(p -> new TerminalView.Option(p.number(), "n° " + p.number() + " " + p.name())).toList();
	}

	private static TerminalView cameras(MapDefinition map) {
		List<MarkerDefinition> cameras = cameraMarkers(map);
		if (cameras.isEmpty()) {
			return TerminalView.message("Caméras", "Aucune caméra n'est installée.");
		}
		List<TerminalView.Option> options = new ArrayList<>();
		for (int i = 0; i < cameras.size(); i++) {
			options.add(new TerminalView.Option(i, cameras.get(i).id()));
		}
		return new TerminalView(TerminalView.Kind.CAMERAS, "Caméras",
				List.of("Vue en direct, sans le son. Accroupissez-vous pour revenir."), options, "");
	}

	/** Cameras in a stable order (by id). */
	public static List<MarkerDefinition> cameraMarkers(MapDefinition map) {
		return map.markers().stream().filter(m -> m.type() == MarkerType.CAMERA)
				.sorted(java.util.Comparator.comparing(MarkerDefinition::id)).toList();
	}
}
