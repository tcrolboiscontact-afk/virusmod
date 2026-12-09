package com.virus.game;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Private reveal text (GAME_FLOW §3), temporary chat version until the reveal screen of phase 6.
 * Only what the role is allowed to know: terrorists and researchers know their partner
 * (ROLES_SPECIFICATION §2 and §3); the antibody carrier is never told (§7).
 */
public final class RevealMessages {
	private RevealMessages() {
	}

	public static List<String> forPlayer(GameSession session, SessionPlayer player) {
		List<String> lines = new ArrayList<>();
		lines.add("Votre rôle : " + player.role().displayName() + " (" + player.role().team().displayName() + ")");
		lines.add("Votre numéro : " + player.number() + " — votre chambre : " + player.bedroomId());
		if (player.role() == Role.TERRORIST || player.role() == Role.RESEARCHER) {
			session.players().stream()
					.filter(other -> other.role() == player.role() && !other.id().equals(player.id()))
					.sorted(Comparator.comparingInt(SessionPlayer::number))
					.forEach(partner -> lines.add("Votre partenaire : " + partner.name() + " (n° " + partner.number() + ")"));
		}
		lines.add(objective(player.role()));
		return lines;
	}

	/** Public circle of numbers (numbers are public, GAME_RULES §1). */
	public static String numbers(GameSession session) {
		StringBuilder text = new StringBuilder("Numéros : ");
		session.players().stream().sorted(Comparator.comparingInt(SessionPlayer::number)).forEach(player ->
				text.append(player.number()).append(". ").append(player.name()).append("  "));
		return text.toString().trim();
	}

	private static String objective(Role role) {
		return switch (role) {
			case TERRORIST -> "Objectif : qu'au moins un terroriste survive et que tous les autres meurent, sauf le porteur d'anticorps.";
			case ORDINARY_CITIZEN, RESEARCHER, JOURNALIST -> "Objectif : terminer le vaccin ou éliminer les deux terroristes.";
			case VIGILANTE -> "Objectif : éliminer les deux terroristes et rester en vie.";
			case FANATIC -> "Objectif : être tué par le tir d'un autre joueur.";
		};
	}
}
