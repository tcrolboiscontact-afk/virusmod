package com.virus.core.event;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class EventBusTest {
	record Ping(int value) implements GameEvent {
	}

	record Pong(int value) implements GameEvent {
	}

	@Test
	void listenersRunInOrderAndNestedEventsAreQueued() {
		EventBus bus = new EventBus();
		List<String> log = new ArrayList<>();
		bus.subscribe(Ping.class, ping -> {
			log.add("a" + ping.value());
			bus.post(new Pong(ping.value()));
		});
		bus.subscribe(Ping.class, ping -> log.add("b" + ping.value()));
		bus.subscribe(Pong.class, pong -> log.add("pong" + pong.value()));
		bus.post(new Ping(1));
		assertEquals(List.of("a1", "b1", "pong1"), log);
	}

	@Test
	void aFailingListenerDoesNotStopTheOthers() {
		EventBus bus = new EventBus();
		List<String> log = new ArrayList<>();
		bus.subscribe(Ping.class, ping -> {
			throw new IllegalStateException("boom");
		});
		bus.subscribe(Ping.class, ping -> log.add("ok"));
		bus.post(new Ping(1));
		assertEquals(List.of("ok"), log);
	}

	@Test
	void listenersCanSubscribeToSupertypes() {
		EventBus bus = new EventBus();
		List<GameEvent> all = new ArrayList<>();
		bus.subscribe(GameEvent.class, all::add);
		bus.post(new Ping(1));
		bus.post(new Pong(2));
		assertEquals(2, all.size());
	}
}
