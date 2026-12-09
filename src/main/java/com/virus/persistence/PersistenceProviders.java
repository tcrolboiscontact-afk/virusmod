package com.virus.persistence;

import com.virus.config.PersistenceProviderType;
import com.virus.config.VirusConfig;
import com.virus.core.VirusLog;
import com.virus.persistence.sqlite.SqlitePersistenceProvider;
import java.nio.file.Path;
import org.slf4j.Logger;

/** Creates the persistence provider matching the configuration. */
public final class PersistenceProviders {
	private static final Logger LOGGER = VirusLog.get("persistence");

	private PersistenceProviders() {
	}

	/** Result of the selection: the provider actually in use and, if any, why it differs from the configuration. */
	public record Selection(PersistenceProvider provider, PersistenceProviderType requested, String notice) {
		public boolean isFallback() {
			return provider.type() != requested;
		}
	}

	/**
	 * @param baseDirectory directory against which a relative SQLite file is resolved (the server directory)
	 */
	public static Selection create(VirusConfig.PersistenceConfig config, Path baseDirectory) {
		PersistenceProviderType requested = config.provider();
		if (requested == PersistenceProviderType.SQLITE) {
			Path file = baseDirectory.resolve(config.sqlite().file()).normalize();
			try {
				SqlitePersistenceProvider provider = SqlitePersistenceProvider.open(file);
				LOGGER.info("SQLite persistence: {}", file);
				return new Selection(provider, requested, null);
			} catch (RuntimeException | LinkageError exception) {
				// Missing driver, unreadable file or newer schema: the server still starts, without recovery.
				LOGGER.error("SQLite persistence unavailable ({}): using in-memory provider", file, exception);
				String notice = "SQLite indisponible (" + exception.getMessage() + ") : mode mémoire utilisé, "
						+ "aucune reprise après arrêt ou crash.";
				return new Selection(new MemoryPersistenceProvider(), requested, notice);
			}
		}
		String notice = config.memory().warnHostOnStart()
				? "Mode mémoire : les données de partie seront perdues en cas d'arrêt ou de crash du serveur."
				: null;
		return new Selection(new MemoryPersistenceProvider(), requested, notice);
	}
}
