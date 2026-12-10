package com.virus.comms;

import static com.virus.game.TestSessions.id;
import static org.junit.jupiter.api.Assertions.*;

import com.virus.game.GamePhase;
import com.virus.game.GameSession;
import com.virus.game.TestSessions;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PhoneServiceTest {
	private GameSession session;
	private final AtomicBoolean paused = new AtomicBoolean();
	private PhoneService phone;

	@BeforeEach
	void setUp() {
		session = TestSessions.standard();
		phone = new PhoneService(session, paused::get);
		TestSessions.at(session, GamePhase.DAY, 1);
	}

	@Test
	void availableFromTheFirstNightAllTheTimeExceptPause() {
		TestSessions.at(session, GamePhase.INTRODUCTION, 0);
		assertFalse(phone.available(id(session, 1)));
		for (GamePhase phase : new GamePhase[] {GamePhase.NIGHT, GamePhase.DAY, GamePhase.ANNOUNCEMENTS}) {
			TestSessions.at(session, phase, 1);
			assertTrue(phone.available(id(session, 1)), phase.name());
		}
		paused.set(true);
		assertFalse(phone.available(id(session, 1)));
		paused.set(false);
		session.eliminate(id(session, 1));
		assertFalse(phone.available(id(session, 1)));
	}

	@Test
	void callRingsThenIsAnsweredAndHungUpByEither() {
		PhoneService.Result ring = phone.call(id(session, 1), 4);
		assertTrue(ring.result().success());
		assertTrue(ring.notices().get(0).recipients().contains(id(session, 4)));
		assertTrue(phone.activePartner(id(session, 1)).isEmpty(), "not answered yet");
		assertFalse(phone.accept(id(session, 1)).result().success(), "only the callee answers");
		assertTrue(phone.accept(id(session, 4)).result().success());
		assertEquals(id(session, 4), phone.activePartner(id(session, 1)).orElseThrow());
		assertEquals(id(session, 1), phone.activePartner(id(session, 4)).orElseThrow());
		assertTrue(phone.hangUp(id(session, 4)).result().success());
		assertTrue(phone.callOf(id(session, 1)).isEmpty());
		assertFalse(phone.callLog(id(session, 1)).isEmpty());
	}

	@Test
	void busyCalleeRefusesAutomaticallyAndIsNotified() {
		phone.call(id(session, 1), 4);
		PhoneService.Result busy = phone.call(id(session, 2), 4);
		assertFalse(busy.result().success());
		assertEquals("Personne occupée.", busy.result().message());
		assertTrue(busy.notices().get(0).text().contains("n° 2"));
		assertFalse(phone.call(id(session, 1), 5).result().success(), "already calling");
	}

	@Test
	void cancelledCallLeavesAMissedCallAndDeclineInformsTheCaller() {
		phone.call(id(session, 1), 4);
		PhoneService.Result cancel = phone.hangUp(id(session, 1));
		assertTrue(cancel.notices().get(0).text().contains("manqué"));
		assertTrue(phone.callLog(id(session, 4)).get(0).contains("manqué"));
		phone.call(id(session, 1), 4);
		PhoneService.Result declined = phone.decline(id(session, 4));
		assertTrue(declined.notices().get(0).recipients().contains(id(session, 1)));
	}

	@Test
	void invalidCalls() {
		assertFalse(phone.call(id(session, 1), 1).result().success());
		assertFalse(phone.call(id(session, 1), 42).result().success());
		session.eliminate(id(session, 5));
		assertFalse(phone.call(id(session, 1), 5).result().success());
	}

	@Test
	void pauseAndDisconnectionInterruptCalls() {
		phone.call(id(session, 1), 4);
		phone.accept(id(session, 4));
		assertEquals(1, phone.dropAll("pause").size());
		assertTrue(phone.callOf(id(session, 1)).isEmpty());
		phone.call(id(session, 1), 4);
		phone.accept(id(session, 4));
		assertTrue(phone.drop(id(session, 4), "déconnexion").get(0).recipients().contains(id(session, 1)));
		assertTrue(phone.callOf(id(session, 1)).isEmpty(), "no automatic resumption");
	}

	@Test
	void messagesAreKeptBoundedAndDeliveredAtReconnection() {
		assertTrue(phone.send(id(session, 1), 4, "  salut  ").result().success());
		assertFalse(phone.send(id(session, 1), 4, "   ").result().success());
		assertFalse(phone.send(id(session, 1), 4, "x".repeat(PhoneService.MAX_MESSAGE_LENGTH + 1)).result().success());
		assertFalse(phone.send(id(session, 1), 1, "moi").result().success());
		assertTrue(phone.conversations(id(session, 4)).get(0).endsWith("salut"));
		assertTrue(phone.conversations(id(session, 1)).get(0).contains("→"));
		assertTrue(phone.conversations(id(session, 2)).isEmpty(), "private");

		TestSessions.disconnect(session, 6);
		PhoneService.Result offline = phone.send(id(session, 1), 6, "plus tard");
		assertTrue(offline.notices().isEmpty());
		assertEquals(1, phone.deliverPending(id(session, 6)).size());
		assertTrue(phone.deliverPending(id(session, 6)).isEmpty(), "delivered once");
	}

	@Test
	void pausedPhoneRefusesEverything() {
		paused.set(true);
		assertFalse(phone.call(id(session, 1), 4).result().success());
		assertFalse(phone.send(id(session, 1), 4, "x").result().success());
	}

	@Test
	void callLogIsBounded() {
		for (int i = 0; i < PhoneService.MAX_CALL_LOG + 50; i++) {
			phone.call(id(session, 1), 4);
			phone.hangUp(id(session, 1));
		}
		assertEquals(PhoneService.MAX_CALL_LOG, phone.callLog(id(session, 4)).size());
	}
}
