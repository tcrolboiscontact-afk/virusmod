package com.virus.comms;

import static com.virus.game.TestSessions.id;
import static org.junit.jupiter.api.Assertions.*;

import com.virus.game.GameSession;
import com.virus.game.TestSessions;
import org.junit.jupiter.api.Test;

class ChatPolicyTest {
	@Test
	void livingPlayersCannotChatAndSpectatorsOnlyReachSpectators() {
		GameSession session = TestSessions.standard();
		assertTrue(ChatPolicy.recipients(session, id(session, 1)).isEmpty());
		session.eliminate(id(session, 2));
		session.eliminate(id(session, 3));
		var recipients = ChatPolicy.recipients(session, id(session, 2)).orElseThrow();
		assertTrue(recipients.contains(id(session, 3)));
		assertFalse(recipients.contains(id(session, 1)));
	}
}
