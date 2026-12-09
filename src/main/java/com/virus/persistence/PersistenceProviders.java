package com.virus.persistence;

import com.virus.config.PersistenceProviderType;
import com.virus.config.VirusConfig;
import com.virus.core.VirusLog;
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

	public static Selection create(VirusConfig.PersistenceConfig config) {
		PersistenceProviderType requested = config.provider();
		if (requested == PersistenceProviderType.SQLITE) {
			// SQLitePersistenceProvider is delivered in roadmap phase 8.
			String notice = "Fournisseur SQLITE pas encore disponible (phase 8) : mode mémoire utilisé, "
					+ "aucune reprise après arrêt ou crash.";
			LOGGER.warn("SQLite provider not implemented yet (roadmap phase 8): using in-memory provider");
			return new Selection(new MemoryPersistenceProvider(), requested, notice);
		}
		String notice = config.memory().warnHostOnStart()
				? "Mode mémoire : les données de partie seront perdues en cas d'arrêt ou de crash du serveur."
				: null;
		return new Selection(new MemoryPersistenceProvider(), requested, notice);
	}
}
