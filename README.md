# VIRUS Minecraft

Mod Minecraft Java multijoueur inspiré de l'épreuve « Virus » de l'émission *The Devil's Plan*. Le projet vise une expérience sociale à rôles secrets, construite autour d'une carte dédiée, de phases jour/nuit, de communications privées, d'enquêtes et de conditions de victoire individuelles et collectives.

## État du projet
**Phase actuelle : documentation et préparation technique.** Ce dépôt documentaire ne constitue pas encore une implémentation du mod.

## Cibles décidées
- Minecraft Java : 26.2 (à confirmer au moment de l'initialisation selon disponibilité réelle).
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
