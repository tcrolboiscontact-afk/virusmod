package com.virus.core.event;

import com.virus.core.VirusLog;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import org.slf4j.Logger;

/**
 * Synchronous, in-process event bus (EVENT_SYSTEM §2 and §12): listeners run in registration
 * order on the calling thread, so the order of state changes is deterministic. A failing listener
 * is logged and does not stop the others. Events posted from a listener are queued and dispatched
 * after the current event, never re-entrantly.
 */
public final class EventBus {
	private static final Logger LOGGER = VirusLog.get("events");

	private final Map<Class<?>, List<Consumer<Object>>> listeners = new LinkedHashMap<>();
	private final List<GameEvent> queue = new ArrayList<>();
	private boolean dispatching;

	@SuppressWarnings("unchecked")
	public <E extends GameEvent> void subscribe(Class<E> type, Consumer<? super E> listener) {
		listeners.computeIfAbsent(type, key -> new ArrayList<>()).add(event -> listener.accept((E) event));
	}

	public void post(GameEvent event) {
		queue.add(event);
		if (dispatching) {
			return;
		}
		dispatching = true;
		try {
			while (!queue.isEmpty()) {
				GameEvent next = queue.remove(0);
				for (Map.Entry<Class<?>, List<Consumer<Object>>> entry : listeners.entrySet()) {
					if (entry.getKey().isInstance(next)) {
						for (Consumer<Object> listener : List.copyOf(entry.getValue())) {
							try {
								listener.accept(next);
							} catch (RuntimeException exception) {
								LOGGER.error("Listener failed for {}", next.getClass().getSimpleName(), exception);
							}
						}
					}
				}
			}
		} finally {
			dispatching = false;
		}
	}
}
