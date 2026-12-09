package com.virus.config;

/**
 * Complete, typed VIRUS configuration, one record per YAML file of {@code config/virus/}.
 * Default values mirror docs/02-game-design/GAME_CONFIGURATION.md and the bundled default files.
 */
public record VirusConfig(
		ServerConfig server,
		GameplayConfig gameplay,
		LobbyConfig lobby,
		CommunicationConfig communication,
		PersistenceConfig persistence) {

	public static VirusConfig defaults() {
		return new VirusConfig(
				new ServerConfig(HostingMode.LOCAL_DEDICATED_SERVER, 1, 8, 12, "fr_FR", "mansion",
						new DevelopmentConfig(false, false)),
				new GameplayConfig(360, 60, 15, 30, new RoleRevealConfig(10, 60)),
				new LobbyConfig(true),
				new CommunicationConfig(
						new ProximityVoiceConfig(16, true, false, false, false),
						new PhoneConfig(true, 8, false),
						new SpectatorsConfig(true, true)),
				new PersistenceConfig(
						PersistenceProviderType.SQLITE,
						new SqliteConfig("virus/virus.db", 30),
						new MemoryConfig(true)));
	}

	public record ServerConfig(
			HostingMode hostingMode,
			int maxActiveSessions,
			int minPlayers,
			int maxPlayers,
			String language,
			String map,
			DevelopmentConfig development) {
	}

	/**
	 * Test options reserved to development (GAME_CONFIGURATION §11). Never enable them for a real game.
	 *
	 * @param allowLaunchWithoutVoiceChat launch even when Simple Voice Chat is missing
	 * @param allowLaunchBelowMinPlayers  launch with fewer than 8 players (solo tests)
	 */
	public record DevelopmentConfig(boolean allowLaunchWithoutVoiceChat, boolean allowLaunchBelowMinPlayers) {
		public boolean anyEnabled() {
			return allowLaunchWithoutVoiceChat || allowLaunchBelowMinPlayers;
		}
	}

	public record GameplayConfig(
			int dayDurationSeconds,
			int nightDurationSeconds,
			int announcementDurationSeconds,
			int publicIntroductionSeconds,
			RoleRevealConfig roleReveal) {
	}

	public record RoleRevealConfig(int minimumSeconds, int confirmationTimeoutSeconds) {
	}

	public record LobbyConfig(boolean hostCanEditAllowedSettings) {
	}

	public record CommunicationConfig(
			ProximityVoiceConfig proximityVoice,
			PhoneConfig phone,
			SpectatorsConfig spectators) {
	}

	public record ProximityVoiceConfig(
			int defaultRangeBlocks,
			boolean enabledDuringDay,
			boolean enabledDuringNight,
			boolean enabledDuringAnnouncements,
			boolean wallOcclusion) {
	}

	public record PhoneConfig(
			boolean individualCallsOnly,
			int messageNotificationSeconds,
			boolean activeCallRestoredAfterCrash) {
	}

	public record SpectatorsConfig(boolean separateVoiceChannel, boolean separateTextChannel) {
	}

	public record PersistenceConfig(
			PersistenceProviderType provider,
			SqliteConfig sqlite,
			MemoryConfig memory) {
	}

	public record SqliteConfig(String file, int snapshotIntervalSeconds) {
	}

	public record MemoryConfig(boolean warnHostOnStart) {
	}
}
