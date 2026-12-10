# VIRUS Minecraft

Mod Minecraft Java multijoueur inspiré de l'épreuve « Virus » de l'émission *The Devil's Plan*. Le projet vise une expérience sociale à rôles secrets, construite autour d'une carte dédiée, de phases jour/nuit, de communications privées, d'enquêtes et de conditions de victoire individuelles et collectives.

## État du projet
**Phase actuelle : phase 9 — stabilisation (version 1.0.0-rc.1 candidate).** Toutes les mécaniques de la V1 sont implémentées : lobby et lancement, session et phases jour/nuit, règles d'infection et de victoire, rôles, interfaces (HUD, téléphone, terminaux, mini-jeux, caméras), communications avec Simple Voice Chat, persistance SQLite et reprise après crash. Restent les parties réelles à 8 et 12 joueurs (voir `TODO.md`).

## Installation (serveur et clients)
- Serveur et chaque client : Minecraft Java 26.2, Fabric Loader 0.20.1, Fabric API 0.161.1+26.2, Simple Voice Chat 2.6.27+26.2 et le jar `virus-<version>.jar` (onglet *Actions* de GitHub ou page *Releases*).
- Au premier démarrage, la configuration est créée dans `config/virus/` et la base SQLite dans `virus/virus.db` (dossier du serveur).
- La carte se prépare avec `/virus area|room|marker|map` (voir `docs/04-gameplay-systems/MAP_SPECIFICATION.md`).

## Commandes
- Joueurs : `/virus ready`, `/virus confirm`, touche **P** pour le téléphone ; les objets de rôle et les terminaux s'utilisent clic droit.
- Hôtes (OP niveau 2) : `/virus lobby`, `/virus lobby check`, `/virus start`, `/virus game`, `/virus skip`, `/virus pause`, `/virus resume`, `/virus stop`, `/virus admin`, `/virus recovery [resume|restart]`, `/virus version`, `/virus diag`, `/virus config validate|reload`.
- Commandes de test (remplacées par les objets et écrans en jeu) : `/virus vote|inject|shoot|medical|investigate|sample|give|analyze|clone|notes`.

## Développement
Prérequis : JDK 25. Versions figées : voir `docs/03-technical/COMPATIBILITY_MATRIX.md`.

```bash
./gradlew build       # compile, teste et produit build/libs/virus-<version>.jar
./gradlew test        # tests unitaires et simulations de parties
./gradlew runClient   # client de développement (serveur intégré)
./gradlew runServer   # serveur dédié de développement
```

Une version publiée se crée en poussant un tag `v<version>` : la CI construit le jar et l'attache à une release GitHub.

## Cibles décidées
- Minecraft Java : 26.2 (vérifiée le 2026-12-09).
- Mod loader : Fabric.
- Java : 25.
- Architecture : un seul projet Gradle, modulaire en interne.
- Vocal : Simple Voice Chat obligatoire pour une partie complète.
- Persistance : SQLite optionnelle ; mode mémoire sans base de données également requis.
- Joueurs : 8 à 12.
- Carte : une carte fixe dédiée, construite manuellement par le propriétaire du projet.

## Démarrage documentaire
1. Lire `CLAUDE.md`.
2. Lire `docs/01-project/PROJECT_OVERVIEW.md`.
3. Lire les règles et spécifications des rôles.
4. Lire l'architecture technique avant toute création de code.
5. Traiter les points `OPEN` et `TO_VERIFY` avant d'implémenter les fonctionnalités qui en dépendent.

## Structure
Voir `docs/` pour les spécifications fonctionnelles, techniques, systèmes, interface, tests et décisions d'architecture.

## Statuts
- `CONFIRMED` : décision explicitement validée.
- `PROPOSED` : proposition non validée.
- `OPEN` : décision à prendre.
- `TO_VERIFY` : vérification technique ou factuelle nécessaire.
- `IMPLEMENTED` : fonctionnalité développée.
- `TESTED` : fonctionnalité testée et validée.

Statuts de document : `CONSOLIDATED` (contenu regroupé, relecture finale attendue), `VALIDATION REQUIRED` (proposition à valider), `ACCEPTED` / `ACCEPTED WITH VERIFICATION` (ADR acceptée, avec vérification technique restante).

## Important
Ne pas considérer un document marqué `FINAL REVIEW REQUIRED` comme une validation définitive. Les règles non résolues doivent rester visibles et ne pas être inventées par le développeur.
