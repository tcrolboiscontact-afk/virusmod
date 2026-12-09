# TECHNICAL_ARCHITECTURE.md

**Version :** 1.0  
**Statut :** CONSOLIDATED — FINAL REVIEW REQUIRED  
**Décisions intégrées :** 2026-12-09 (voir `docs/08-decisions/DECISION_REGISTER.md`)

## 1. Stack cible
- Minecraft Java 26.2 (vérifiée, voir `COMPATIBILITY_MATRIX.md`).
- Fabric.
- Java 25.
- Gradle et Fabric Loom (versions figées dans `COMPATIBILITY_MATRIX.md`).
- SQLite JDBC facultatif.
- YAML pour configuration (parseur : SnakeYAML Engine, confirmé le 2026-12-09).
- Simple Voice Chat obligatoire pour une partie complète.

Le projet est indépendant de l'ancien modpack Fabric 1.20.1.

Le mod est requis côté client et côté serveur (téléphone, révélation, mini-jeux et caméras exigent du code client). Simple Voice Chat est également requis sur les deux côtés.

## 2. Structure
Un seul projet Gradle, avec séparation modulaire interne. Ne pas créer un ensemble de sous-projets Gradle sans nécessité démontrée.

Packages indicatifs :
```text
com.virus
  bootstrap/
  config/
  core/
  game/
  player/
  roles/
  infection/
  elimination/
  abilities/
  map/
  interaction/
  laboratory/
  terminal/
  communication/
  ui/
  network/
  persistence/
  integration/
  command/
  testing/
```

## 3. Principes
- Serveur autoritaire.
- Architecture centralisée, avec événements internes et appels directs.
- GameClock unique.
- Séparation Models / Services / Repositories.
- Validation locale au plus près des systèmes et contrôles communs côté serveur.
- Interfaces hybrides, principalement personnalisées à partir des composants Minecraft.
- Extensions sous forme de modules internes activables ; architecture future possible pour plugins externes, non requise en V1.
- Lots de développement cohérents.

## 4. Hébergement
Trois modes : serveur intégré, serveur dédié local, serveur dédié distant. Le gameplay ne doit pas dépendre du mode.

## 5. Persistance
Deux fournisseurs derrière une abstraction :
- `SQLitePersistenceProvider`
- `MemoryPersistenceProvider`

Le moteur de jeu ne connaît pas le fournisseur concret. Persister uniquement les données nécessaires à la reprise, pas un journal détaillé de toutes les actions.

## 6. Couches
- Models : objets métier et états.
- Services : règles et orchestration.
- Repositories : accès aux données.
- Adapters : intégrations Fabric, Minecraft, Simple Voice Chat et SQLite.
- UI : rendu et interactions client.
- Network : contrats client/serveur.

## 7. Réseau et sécurité
Le client exprime une intention ; le serveur valide toutes les conditions et exécute. Ne jamais envoyer aux clients les secrets qui ne leur sont pas destinés. Les messages réseau doivent être typés, validés et bornés.

## 8. Événements et appels directs
Utiliser les appels directs pour les opérations synchrones et les événements pour notifier plusieurs systèmes. Les événements critiques doivent être idempotents et ordonnés.

## 9. Tests
Tests automatisés des mécaniques importantes, tests d'intégration Fabric, tests de reprise et tests multi-joueurs.

## 10. Limites connues V1
- Un joueur OP peut utiliser les commandes vanilla (`/gamemode`, `/tp`) ; le mod ne l'empêche pas.
- Le fichier SQLite n'est pas chiffré.

## 11. Implémentation de la phase 1
- `bootstrap/` : `VirusBootstrap` câble les services sans dépendre de Fabric ; `VirusMod` (entrée Fabric) l'appelle.
- `config/` : `ConfigFileStore` (fichiers), `ConfigParser` (YAML typé), `ConfigValidator` (bornes et valeurs fixes, `ConfigLimits`), `ConfigService` (chargement et rechargement).
- `core/` : `VirusLog`, `VirusContext`, `diagnostics/DiagnosticsService`.
- `persistence/` : `PersistenceProvider`, `MemoryPersistenceProvider`, `repository/Repository` (contrat commun testé par `RepositoryContractTest`).
- `persistence/sqlite/` : `SqliteDatabase` (connexion, migrations, transactions), `SqlitePersistenceProvider`, `SqliteGameStore`, `SqliteRepository` ; `persistence/game/` : `GameStore`, `SavedGame`, `GameStateCodec`, `GameSaves` (sauvegardes et reprise). L'état exporté par `GameEngine.exportState()` est fait de valeurs simples (`game/state/State`), le moteur ignore le stockage.
- `integration/fabric/` : adaptateurs Fabric ; `command/` : commandes `/virus`.
- Les commandes sont réservées aux OP (niveau 2) ; la permission dédiée d'hôte reste à ajouter.

## 12. Points à vérifier
 API Simple Voice Chat, capacités de canaux indépendants, contrôle de portée asymétrique, comportement du serveur intégré et disponibilité des API d'interface.
