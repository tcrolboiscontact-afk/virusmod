package com.virus.config;

/** Hosting modes targeted by ADR-004. Gameplay must not depend on the mode. */
public enum HostingMode {
	INTEGRATED_SERVER,
	LOCAL_DEDICATED_SERVER,
	REMOTE_DEDICATED_SERVER;

	public boolean isDedicated() {
		return this != INTEGRATED_SERVER;
	}
}
