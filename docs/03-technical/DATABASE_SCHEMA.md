# DATABASE_SCHEMA.md

**Version :** 1.0  
**Statut :** PROPOSED — VALIDATION REQUIRED (forme de la sauvegarde décidée le 2026-12-10, voir §8)  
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

## 8. Implémentation (phase 8)
- Fournisseur `SQLitePersistenceProvider` (pilote `sqlite-jdbc` 3.55.0.0 embarqué), fichier `persistence.sqlite.file` résolu depuis le dossier du serveur (`virus/virus.db` par défaut). Journal WAL, `synchronous=FULL`.
- Migrations versionnées dans `schema_version` (version 1) ; une base créée par une version plus récente du mod est refusée (repli en mode mémoire avec avertissement).
- Tables de la version 1 :
  - `game_session` : `session_id`, `status`, `phase`, `day_number`, `world_id`, `state_version`, `state_snapshot`, `created_at`, `updated_at`. Une seule ligne (une partie par serveur), remplacée dans une transaction.
  - `key_value` : stockage texte des repositories génériques (`repository`, `item_key`, `item_value`).
- `state_snapshot` contient l'état complet nécessaire à la reprise, en JSON (relu par le chargeur YAML 1.2 sûr) : joueurs (rôle, numéro, chambre, vie, porteur), infections et propagations déjà résolues, votes, balles et seringues utilisées, éliminations, état du laboratoire et du vaccin, historique du journaliste, messages, journaux d'appels et messages en attente de livraison, horloge (durée et temps écoulé de la phase, pause). Décision de Tim du 2026-12-10, à la place des tables détaillées du §3 : une seule écriture atomique, aucune incohérence possible entre tables.
- Données non sauvegardées : appels en cours, actions chronométrées en cours (annulées à la reprise, tentative conservée, comme pour une pause), flux vocaux. Le contenu des messages n'apparaît jamais dans les logs (`SavedGame.toString()` masque l'état).
- Écriture : tout changement d'état critique (action, transition de phase, élimination, message…) est écrit dès le tick serveur suivant (détecté par un compteur de révisions du moteur, sans réencoder l'état à chaque tick) ; l'horloge seule est écrite toutes les `snapshot_interval_seconds` (30 s). Une erreur d'écriture est journalisée une fois et n'arrête pas la partie.
- Fin de partie (victoire, `/virus stop`) : la sauvegarde est supprimée.
- Arrêt propre du serveur avec SQLite : la partie est écrite puis conservée pour la reprise ; en mode mémoire, l'arrêt termine la partie.
- Reprise (`GameSaves`) : au démarrage, une sauvegarde valide met le serveur en attente (`PENDING`, lancements bloqués) ; un hôte choisit `/virus recovery resume` (RESUME_GAME) ou `/virus recovery restart` (RESTART_GAME : sauvegarde abandonnée, lobby ouvert). Sans hôte connecté 60 s après le démarrage, reprise automatique. Une sauvegarde illisible, incohérente ou d'une autre version met le serveur en `RECOVERY` : lancements bloqués jusqu'à `/virus recovery restart`.
- À la reprise, tous les joueurs sont déconnectés puis retrouvent leur place en se reconnectant (règles habituelles de reconnexion) ; le lobby est reverrouillé avec les joueurs sauvegardés.
