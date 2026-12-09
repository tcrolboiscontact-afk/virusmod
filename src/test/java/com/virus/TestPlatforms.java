package com.virus;

import com.virus.bootstrap.PlatformInfo;
import java.util.Optional;

public final class TestPlatforms {
	private TestPlatforms() {
	}

	public static PlatformInfo withVoiceChat() {
		return new PlatformInfo("0.1.0", "26.2", "0.20.1", "0.161.1+26.2", "25", false, Optional.of("2.6.27"));
	}

	public static PlatformInfo withoutVoiceChat() {
		return new PlatformInfo("0.1.0", "26.2", "0.20.1", "0.161.1+26.2", "25", false, Optional.empty());
	}
}
