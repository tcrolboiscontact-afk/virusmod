package com.virus.comms;

import com.virus.game.state.State;
import com.virus.game.GamePhase;
import com.virus.game.GameSession;
import com.virus.game.SessionPlayer;
import com.virus.game.rules.ActionResult;
import com.virus.game.roles.Notice;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BooleanSupplier;

/**
 * Phone of one game (VOICE_AND_COMMUNICATION §3, §5, §6): two-person calls that ring until answered,
 * declined or cancelled, private messages kept for the whole game and delivered at reconnection.
 * Available to living players from the first night, all the time except during a pause.
 * Never logs any content; nothing is readable by hosts.
 */
public final class PhoneService {
	/** Maximum length of a message, in characters. */
	public static final int MAX_MESSAGE_LENGTH = 200;
	/** Messages kept per game, all players together (memory bound). */
	static final int MAX_MESSAGES = 2_000;
	/** Call log lines kept per player, oldest dropped first. */
	static final int MAX_CALL_LOG = 200;

	private final GameSession session;
	private final BooleanSupplier paused;

	private final Map<UUID, Call> calls = new HashMap<>();
	private final List<Message> messages = new ArrayList<>();
	private final Map<UUID, List<String>> callLog = new HashMap<>();
	private final Map<UUID, List<Message>> undelivered = new HashMap<>();

	public PhoneService(GameSession session, BooleanSupplier paused) {
		this.session = session;
		this.paused = paused;
	}

	/** A call between {@code caller} and {@code callee}; {@code answered} once the callee picked up. */
	public record Call(UUID caller, UUID callee, boolean answered) {
		public UUID other(UUID player) {
			return player.equals(caller) ? callee : caller;
		}
	}

	public record Message(UUID from, UUID to, int day, String text) {
	}

	/** What a phone operation produced: the answer to the caller and notices for others. */
	public record Result(ActionResult result, List<Notice> notices) {
		static Result refused(String message) {
			return new Result(ActionResult.refused(message), List.of());
		}

		static Result ok(String message, Notice... notices) {
			return new Result(ActionResult.ok(message), List.of(notices));
		}
	}

	// ----------------------------------------------------------------- saved state (phase 8)

	/** Messages, call logs and pending deliveries; active calls are never saved (DATABASE_SCHEMA §4). */
	public Map<String, Object> exportState() {
		Map<String, Object> state = State.map();
		state.put("messages", messages.stream().map(PhoneService::export).toList());
		Map<String, Object> logs = new java.util.TreeMap<>();
		callLog.forEach((player, lines) -> logs.put(player.toString(), List.copyOf(lines)));
		state.put("call_log", logs);
		Map<String, Object> pending = new java.util.TreeMap<>();
		undelivered.forEach((player, list) -> pending.put(player.toString(), list.stream().map(PhoneService::export).toList()));
		state.put("undelivered", pending);
		return state;
	}

	public void restoreState(Map<String, Object> state) {
		calls.clear();
		messages.clear();
		State.sections(state, "messages").forEach(entry -> messages.add(message(entry)));
		callLog.clear();
		State.section(state, "call_log").forEach((player, lines) -> {
			if (!(lines instanceof List<?> list)) {
				throw new IllegalArgumentException("Invalid call log");
			}
			callLog.put(State.uuid(player), new ArrayList<>(list.stream().map(String::valueOf).toList()));
		});
		undelivered.clear();
		State.section(state, "undelivered").forEach((player, list) -> {
			if (!(list instanceof List<?> entries)) {
				throw new IllegalArgumentException("Invalid pending messages");
			}
			undelivered.put(State.uuid(player), new ArrayList<>(entries.stream().map(e -> message(State.asSection(e))).toList()));
		});
	}

	private static Map<String, Object> export(Message message) {
		Map<String, Object> entry = State.map();
		entry.put("from", message.from().toString());
		entry.put("to", message.to().toString());
		entry.put("day", message.day());
		entry.put("text", message.text());
		return entry;
	}

	private static Message message(Map<String, Object> entry) {
		return new Message(State.uuid(entry, "from"), State.uuid(entry, "to"), State.integer(entry, "day"), State.string(entry, "text"));
	}

	// ----------------------------------------------------------------- availability

	/** Phone usable now by this player: alive participant, from the first night, not paused. */
	public boolean available(UUID playerId) {
		if (paused.getAsBoolean()) {
			return false;
		}
		GamePhase phase = session.phase();
		boolean inCycle = phase == GamePhase.NIGHT || phase == GamePhase.DAY || phase == GamePhase.ANNOUNCEMENTS;
		return inCycle && session.player(playerId).map(SessionPlayer::alive).orElse(false);
	}

	private Optional<String> unavailable(UUID playerId) {
		if (!session.player(playerId).map(SessionPlayer::alive).orElse(false)) {
			return Optional.of("Le téléphone est réservé aux joueurs vivants.");
		}
		return available(playerId) ? Optional.empty() : Optional.of("Le téléphone est indisponible pour le moment.");
	}

	private String label(UUID playerId) {
		return session.player(playerId).map(p -> "n° " + p.number() + " " + p.name()).orElse("?");
	}

	private void log(UUID owner, String line) {
		List<String> log = callLog.computeIfAbsent(owner, id -> new ArrayList<>());
		log.add("Jour " + session.day() + " — " + line);
		// Bounded: a player spamming calls cannot grow the state (and the save) without limit.
		if (log.size() > MAX_CALL_LOG) {
			log.remove(0);
		}
	}

	// ----------------------------------------------------------------- calls

	public Optional<Call> callOf(UUID playerId) {
		return Optional.ofNullable(calls.get(playerId));
	}

	/** Partner of an answered call, if any (voice routing). */
	public Optional<UUID> activePartner(UUID playerId) {
		return callOf(playerId).filter(Call::answered).map(call -> call.other(playerId));
	}

	public Result call(UUID callerId, int number) {
		Optional<String> refusal = unavailable(callerId);
		if (refusal.isPresent()) {
			return Result.refused(refusal.get());
		}
		if (calls.containsKey(callerId)) {
			return Result.refused("Raccrochez d'abord votre appel en cours.");
		}
		Optional<SessionPlayer> callee = session.playerByNumber(number);
		if (callee.isEmpty()) {
			return Result.refused("Numéro inconnu : " + number + ".");
		}
		if (callee.get().id().equals(callerId)) {
			return Result.refused("Vous ne pouvez pas vous appeler.");
		}
		if (!callee.get().alive()) {
			return Result.refused("Ce numéro n'est plus attribué.");
		}
		UUID calleeId = callee.get().id();
		// §5: busy (in a call or already ringing): automatic refusal, the callee sees the attempt.
		if (calls.containsKey(calleeId) || !available(calleeId)) {
			log(callerId, "appel vers " + label(calleeId) + " : personne occupée");
			log(calleeId, "appel manqué de " + label(callerId) + " (occupé)");
			return new Result(ActionResult.refused("Personne occupée."),
					List.of(Notice.to(calleeId, "[Téléphone] Appel manqué de " + label(callerId) + ".")));
		}
		Call call = new Call(callerId, calleeId, false);
		calls.put(callerId, call);
		calls.put(calleeId, call);
		return Result.ok("Appel vers " + label(calleeId) + "…",
				Notice.to(calleeId, "[Téléphone] Appel entrant de " + label(callerId) + ". Ouvrez le téléphone pour répondre."));
	}

	public Result accept(UUID calleeId) {
		Call call = calls.get(calleeId);
		if (call == null || call.answered() || !call.callee().equals(calleeId)) {
			return Result.refused("Aucun appel entrant.");
		}
		Call answered = new Call(call.caller(), call.callee(), true);
		calls.put(call.caller(), answered);
		calls.put(call.callee(), answered);
		log(call.caller(), "appel avec " + label(calleeId));
		log(calleeId, "appel avec " + label(call.caller()));
		return Result.ok("Appel en cours avec " + label(call.caller()) + ".",
				Notice.to(call.caller(), "[Téléphone] " + label(calleeId) + " a décroché."));
	}

	public Result decline(UUID calleeId) {
		Call call = calls.get(calleeId);
		if (call == null || call.answered() || !call.callee().equals(calleeId)) {
			return Result.refused("Aucun appel entrant.");
		}
		remove(call);
		log(call.caller(), "appel refusé par " + label(calleeId));
		log(calleeId, "appel refusé de " + label(call.caller()));
		return Result.ok("Appel refusé.", Notice.to(call.caller(), "[Téléphone] " + label(calleeId) + " a refusé l'appel."));
	}

	/** Hang up, available to both participants (§5); a caller hanging up before an answer leaves a missed call. */
	public Result hangUp(UUID playerId) {
		Call call = calls.get(playerId);
		if (call == null) {
			return Result.refused("Aucun appel en cours.");
		}
		remove(call);
		UUID other = call.other(playerId);
		if (!call.answered()) {
			log(call.callee(), "appel manqué de " + label(call.caller()));
			return Result.ok("Appel annulé.", Notice.to(call.callee(), "[Téléphone] Appel manqué de " + label(call.caller()) + "."));
		}
		return Result.ok("Appel terminé.", Notice.to(other, "[Téléphone] " + label(playerId) + " a raccroché."));
	}

	/** Ends the calls of this player (disconnection, crash, elimination): no automatic resumption. */
	public List<Notice> drop(UUID playerId, String reason) {
		Call call = calls.get(playerId);
		if (call == null) {
			return List.of();
		}
		remove(call);
		return List.of(Notice.to(call.other(playerId), "[Téléphone] Appel interrompu (" + reason + ")."));
	}

	/** Ends every call (pause: §12, an ongoing call is interrupted). */
	public List<Notice> dropAll(String reason) {
		List<Notice> notices = new ArrayList<>();
		for (Call call : List.copyOf(new java.util.LinkedHashSet<>(calls.values()))) {
			remove(call);
			notices.add(new Notice(List.of(call.caller(), call.callee()), "[Téléphone] Appel interrompu (" + reason + ")."));
		}
		return notices;
	}

	private void remove(Call call) {
		calls.remove(call.caller());
		calls.remove(call.callee());
	}

	// ----------------------------------------------------------------- messages

	public Result send(UUID fromId, int number, String text) {
		Optional<String> refusal = unavailable(fromId);
		if (refusal.isPresent()) {
			return Result.refused(refusal.get());
		}
		String clean = text == null ? "" : text.strip();
		if (clean.isEmpty()) {
			return Result.refused("Message vide.");
		}
		if (clean.length() > MAX_MESSAGE_LENGTH) {
			return Result.refused("Message trop long (" + MAX_MESSAGE_LENGTH + " caractères au plus).");
		}
		Optional<SessionPlayer> to = session.playerByNumber(number);
		if (to.isEmpty() || to.get().id().equals(fromId)) {
			return Result.refused("Numéro invalide : " + number + ".");
		}
		if (!to.get().alive()) {
			return Result.refused("Ce numéro n'est plus attribué.");
		}
		if (messages.size() >= MAX_MESSAGES) {
			return Result.refused("Messagerie pleine.");
		}
		Message message = new Message(fromId, to.get().id(), session.day(), clean);
		messages.add(message);
		if (!to.get().connected()) {
			undelivered.computeIfAbsent(to.get().id(), id -> new ArrayList<>()).add(message);
			return Result.ok("Message envoyé (livré à la reconnexion).");
		}
		return Result.ok("Message envoyé.", Notice.to(to.get().id(), preview(message)));
	}

	/** §6: messages received while offline, delivered (as notices) at reconnection. */
	public List<Notice> deliverPending(UUID playerId) {
		List<Message> pending = undelivered.remove(playerId);
		if (pending == null) {
			return List.of();
		}
		return pending.stream().map(m -> Notice.to(playerId, preview(m))).toList();
	}

	private String preview(Message message) {
		String text = message.text().length() > 60 ? message.text().substring(0, 57) + "…" : message.text();
		return "[Message de " + label(message.from()) + "] " + text;
	}

	/** Conversation lines of this player, oldest first. */
	public List<String> conversations(UUID playerId) {
		List<String> lines = new ArrayList<>();
		for (Message message : messages) {
			if (message.from().equals(playerId)) {
				lines.add("Jour " + message.day() + " → " + label(message.to()) + " : " + message.text());
			} else if (message.to().equals(playerId)) {
				lines.add("Jour " + message.day() + " ← " + label(message.from()) + " : " + message.text());
			}
		}
		return lines;
	}

	public List<String> callLog(UUID playerId) {
		return List.copyOf(callLog.getOrDefault(playerId, List.of()));
	}

	/** Short status of the phone line for the screen and HUD. */
	public String status(UUID playerId) {
		Call call = calls.get(playerId);
		if (call == null) {
			return "";
		}
		if (call.answered()) {
			return "En appel avec " + label(call.other(playerId));
		}
		return call.caller().equals(playerId) ? "Appel vers " + label(call.callee()) + "…" : "Appel entrant de " + label(call.caller());
	}
}
