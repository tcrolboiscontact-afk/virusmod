# DEVELOPMENT_ROADMAP.md

**Version :** 1.0  
**Statut :** PROPOSED — VALIDATION REQUIRED

La roadmap est organisée par lots cohérents. L'ordre peut évoluer si une dépendance technique impose un ajustement, mais aucun changement de règles ne doit être implicite.

## Phase 0 — Clôture documentaire
- Valider les documents.
- Résoudre les points `OPEN` bloquants.
- Vérifier les versions Minecraft/Fabric/Java.
- Vérifier Simple Voice Chat.
- Établir la matrice de compatibilité.

**Sortie :** spécifications approuvées et dépendances vérifiées.

## Phase 1 — Socle technique
- Projet Gradle Fabric.
- Bootstrap et configuration YAML.
- Logging.
- Commandes de diagnostic.
- Architecture Models/Services/Repositories.
- Serveur intégré et dédié.
- Tests automatisés initiaux.

**Sortie :** mod minimal qui démarre dans les environnements cibles.

## Phase 2 — Carte et lobby
- Chargement configuration carte.
- Marqueurs et validation.
- Chambres et téléportations.
- Lobby 8–12 joueurs.
- READY informatif et lancement manuel.
- Validation pré-lancement.

**Sortie :** lobby fonctionnel et carte validée.

## Phase 3 — Session, joueurs et phases
- Session unique.
- Attribution rôles et numéros.
- États joueurs.
- GameClock.
- Phases et transitions.
- Déconnexion/reconnexion.
- Chambres et cycle jour/nuit.

**Sortie :** squelette de partie jouable.

## Phase 4 — Règles centrales
- Infection et propagation.
- Antidote et anticorps.
- Éliminations.
- Capacités et ressources.
- Conditions de victoire.

**Sortie :** moteur de règles testable sans interface finale.

## Phase 5 — Rôles et objectifs
- Terroristes.
- Citoyens et tests médicaux.
- Chercheurs et laboratoire.
- Journaliste et terminaux.
- Justicier.
- Fanatique.

**Sortie :** mécaniques de rôle complètes.

## Phase 6 — Interfaces
- HUD minimaliste.
- Révélation privée.
- Téléphone plein écran.
- Terminaux et laboratoires.
- Annonces et écran final.
- Spectateur et administration.

**Sortie :** expérience utilisateur intégrée.

## Phase 7 — Communications
- Intégration Simple Voice Chat.
- Vocal proximité.
- Canaux spectateurs.
- Appels individuels.
- Portée asymétrique.
- Messagerie et notifications.

**Sortie :** communications testées techniquement et fonctionnellement.

## Phase 8 — Persistance et reprise
- SQLite provider.
- Memory provider.
- Migrations.
- Snapshots et transactions.
- Reprise après crash.
- Nettoyage fin de session.

**Sortie :** reprise cohérente et mode mémoire fonctionnel.

## Phase 9 — Stabilisation
- Tests complets 8 et 12 joueurs.
- Tests sécurité.
- Tests de performance.
- Correction bugs.
- Documentation finale.
- Build de distribution.

**Sortie :** version V1 candidate.

## Règle de développement
Claude Code doit travailler par lots cohérents et livrer chaque phase avec code, tests, rapport et documentation mise à jour. Aucun lot ne doit introduire des fonctionnalités hors périmètre sans accord.
