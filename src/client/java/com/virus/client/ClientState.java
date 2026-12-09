package com.virus.client;

import com.virus.integration.fabric.network.VirusPayloads;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/** What the server told this client. Client thread only; holds nothing the server did not send. */
final class ClientState {
	static final long ANNOUNCEMENT_MILLIS = 15_000;
	static final long NOTICE_MILLIS = 8_000;

	static VirusPayloads.Hud hud = VirusPayloads.Hud.none();
	static List<String> announcement = List.of();
	static long announcementUntil;
	static final Deque<TimedLine> notices = new ArrayDeque<>();
	static List<String> contacts = List.of();
	static boolean phoneRequested;

	record TimedLine(String text, long until) {
	}

	private ClientState() {
	}

	static void announce(List<String> lines) {
		announcement = List.copyOf(lines);
		announcementUntil = System.currentTimeMillis() + ANNOUNCEMENT_MILLIS;
	}

	static void notice(String text) {
		notices.addLast(new TimedLine(text, System.currentTimeMillis() + NOTICE_MILLIS));
		while (notices.size() > 5) {
			notices.removeFirst();
		}
	}

	static List<TimedLine> activeNotices() {
		long now = System.currentTimeMillis();
		notices.removeIf(line -> line.until() < now);
		return new ArrayList<>(notices);
	}

	static void reset() {
		hud = VirusPayloads.Hud.none();
		announcement = List.of();
		notices.clear();
		contacts = List.of();
		phoneRequested = false;
	}
}
