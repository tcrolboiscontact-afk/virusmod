# DATABASE_SCHEMA.md

**Version :** 1.0  
**Statut :** PROPOSED — VALIDATION REQUIRED  
**Décisions intégrées :** 2026-12-09 (voir `docs/08-decisions/DECISION_REGISTER.md`)

## 1. Objectif
Définir les données minimales nécessaires à la restauration d'une partie. La base n'est pas une archive historique. Les données de session sont supprimées à la clôture.

## 2. Principes
- SQLite facultative.
- Mode mémoire sans base obligatoire.
- Repositories isolent le stockage.
- Migrations versionnées.
- Transactions pour les opérations critiques.
- Aucune conversation vocale enregistrée.
- Aucun contenu de message dans les logs techniques.
- Pas de stockage permanent des parties terminées.

## 3. Tables proposées

### schema_version
- `version` INTEGER PRIMARY KEY
- `applied_at` INTEGER NOT NULL

### game_session
- `session_id` TEXT PRIMARY KEY
- `status` TEXT NOT NULL
- `phase` TEXT NOT NULL
- `day_number` INTEGER NOT NULL
- `phase_started_at` INTEGER
- `phase_deadline` INTEGER
- `world_id` TEXT NOT NULL
- `config_snapshot` TEXT NOT NULL
- `created_at` INTEGER NOT NULL
- `updated_at` INTEGER NOT NULL

### player_session
- `session_id` TEXT NOT NULL
- `player_uuid` TEXT NOT NULL
- `player_number` INTEGER NOT NULL
- `role_id` TEXT NOT NULL
- `team_id` TEXT NOT NULL
- `life_state` TEXT NOT NULL
- `connection_state` TEXT NOT NULL
- `room_id` TEXT
- `role_state_json` TEXT NOT NULL
- PRIMARY KEY (`session_id`, `player_uuid`)

### infection
- `infection_id` TEXT PRIMARY KEY
- `session_id` TEXT NOT NULL
- `target_uuid` TEXT NOT NULL
- `source_uuid` TEXT
- `created_day` INTEGER NOT NULL
- `death_due_day` INTEGER NOT NULL
- `status` TEXT NOT NULL

### propagation
- `propagation_id` TEXT PRIMARY KEY
- `infection_id` TEXT NOT NULL
- `direction` TEXT NOT NULL
- `due_day` INTEGER NOT NULL
- `resolved` INTEGER NOT NULL DEFAULT 0
- `result_target_uuid` TEXT

### ability_state
- `session_id` TEXT NOT NULL
- `player_uuid` TEXT NOT NULL
- `ability_id` TEXT NOT NULL
- `uses_remaining` INTEGER NOT NULL
- `last_reset_day` INTEGER
- `state_json` TEXT NOT NULL
- PRIMARY KEY (`session_id`, `player_uuid`, `ability_id`)

### laboratory_state
- `session_id` TEXT PRIMARY KEY
- `current_sample_id` TEXT
- `sample_state_json` TEXT NOT NULL
- `vaccine_progress` INTEGER NOT NULL DEFAULT 0 -- 0 : aucun porteur trouvé ; 1 : porteur annoncé, clonage attendu le lendemain
- `last_success_day` INTEGER
- `carrier_found_day` INTEGER

### private_message
- `message_id` TEXT PRIMARY KEY
- `session_id` TEXT NOT NULL
- `sender_uuid` TEXT NOT NULL
- `recipient_uuid` TEXT NOT NULL
- `content` TEXT NOT NULL
- `created_at` INTEGER NOT NULL
- `delivered_at` INTEGER

### communication_notification
- `notification_id` TEXT PRIMARY KEY
- `session_id` TEXT NOT NULL
- `recipient_uuid` TEXT NOT NULL
- `notification_type` TEXT NOT NULL
- `payload_json` TEXT NOT NULL
- `created_at` INTEGER NOT NULL
- `read_at` INTEGER

### missed_call
- `call_id` TEXT PRIMARY KEY
- `session_id` TEXT NOT NULL
- `caller_uuid` TEXT NOT NULL
- `recipient_uuid` TEXT NOT NULL
- `status` TEXT NOT NULL
- `created_at` INTEGER NOT NULL

## 4. Données non persistées
- Appels vocaux actifs.
- Flux audio.
- Contenu des communications vocales.
- Historique détaillé des actions sans utilité de reprise.
- Données d'une session après clôture.

## 5. Reprise et cohérence
- Les changements d'état critiques doivent être transactionnels.
- Les événements persistés doivent avoir des identifiants idempotents.
- Une reprise ne doit pas réexécuter une élimination ou propagation déjà résolue.
- Les deadlines doivent être restaurées à partir d'une référence temporelle fiable.
- Une sauvegarde incompatible ou corrompue bloque la reprise et place le serveur en récupération.

## 6. Mode mémoire
Les repositories mémoire implémentent les mêmes contrats fonctionnels. Les données survivent à une déconnexion tant que le processus tourne, mais pas à un arrêt ou crash.

## 7. Points à valider
- Types exacts des colonnes et contraintes.
- Encodage et versionnement de `config_snapshot`.
- Protection du fichier SQLite : aucune en V1 ; limite documentée (un administrateur du serveur peut lire le fichier).
- Snapshots : décidé le 2026-12-09, écriture transactionnelle immédiate des changements critiques et snapshot de l'horloge toutes les 30 secondes ; horloge gelée pendant un arrêt.
- Politique de nettoyage des données après fin de session.
