package com.virus.core;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Central logger factory. Every VIRUS logger is named {@code virus/<component>} so the mod's
 * output is easy to filter in server logs.
 *
 * <p>Privacy rule (ADR-006, VOICE_AND_COMMUNICATION §6): never log private message or voice
 * content, nor secret role information.
 */
public final class VirusLog {
	public static final String ROOT = "virus";

	private VirusLog() {
	}

	public static Logger get(String component) {
		return LoggerFactory.getLogger(ROOT + "/" + component);
	}

	public static Logger get(Class<?> type) {
		return get(type.getSimpleName());
	}
}
