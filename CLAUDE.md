# VIRUS Minecraft — Instructions pour Claude Code

## Source de vérité
Avant toute modification, lire les documents pertinents dans `docs/`. La documentation fonctionnelle prime sur les suppositions du code généré. Ne jamais inventer une règle de gameplay ni modifier une décision `CONFIRMED` sans accord explicite.

## Langue et conventions
- Documentation fonctionnelle et technique en français.
- Identifiants techniques, packages, classes, interfaces, méthodes, variables, événements et commentaires de code en anglais.
- Minecraft Java, Fabric et Java 25 sont les cibles décidées, mais la disponibilité et la compatibilité exactes des versions doivent être vérifiées avant l'initialisation du projet.
- Respecter les conventions Java et Gradle retenues dans `TECHNICAL_ARCHITECTURE.md`.

## Règles de développement
1. Lire les documents concernés avant de planifier une fonctionnalité.
2. Présenter un plan bref, les modules concernés, les risques et les tests.
3. Ne pas élargir le périmètre sans accord.
4. Ne pas dupliquer une responsabilité ou une règle déjà implémentée.
5. Le serveur est l'autorité absolue : valider toutes les actions et protéger toutes les données secrètes côté serveur.
6. Séparer logique métier, modèles, services, repositories, interfaces Minecraft et intégrations externes.
7. Le moteur de jeu ne doit pas dépendre directement de SQLite, de l'interface ou de Simple Voice Chat.
8. Implémenter les fonctionnalités par lots cohérents et terminés.
9. Ajouter des tests automatisés pour les mécaniques critiques.
10. Mettre à jour la documentation, `CHANGELOG.md` et `TODO.md` lorsque nécessaire.
11. Ne pas supprimer un point `OPEN` ou `TO_VERIFY` en choisissant silencieusement une solution.
12. En cas de conflit entre documents, arrêter la partie concernée, signaler le conflit et demander une décision.

## Définition de terminé
Une tâche est terminée lorsque le code compile, les tests pertinents passent, les cas d'erreur sont traités, la sécurité serveur est vérifiée et la documentation est à jour. Rapporter les fichiers modifiés, les tests exécutés et les limites restantes.

## Documents à consulter
- Vision et périmètre : `docs/01-project/PROJECT_OVERVIEW.md`
- Règles : `docs/02-game-design/GAME_RULES.md`, `ROLES_SPECIFICATION.md`, `GAME_FLOW.md`
- Configuration : `docs/02-game-design/GAME_CONFIGURATION.md`
- Architecture et données : `docs/03-technical/`
- Systèmes : `docs/04-gameplay-systems/`
- Interfaces et communications : `docs/05-interface/`
- Tests : `docs/06-testing/`
- Roadmap : `docs/07-development/`
- Décisions : `docs/08-decisions/`
