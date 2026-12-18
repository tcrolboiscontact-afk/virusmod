# TODO — VIRUS Minecraft

## Avant le développement
- [ ] Valider définitivement les documents marqués `FINAL REVIEW REQUIRED`.
- [x] Vérifier la disponibilité réelle de Minecraft 26.2, Fabric API, Loom et Java 25 (2026-12-09).
- [x] Vérifier la disponibilité de Simple Voice Chat pour la cible retenue (2.6.27+26.2) ; API à prototyper en phase 7.
- [x] Résoudre les points `OPEN` bloquants (2026-12-09).
- [x] Définir les dépendances et versions exactes dans un document de compatibilité.
- [x] Créer un prototype technique minimal Fabric (phase 1).
- [ ] Vérifier le démarrage en serveur intégré et en serveur dédié (`runClient`, `runServer`).
- [x] Valider le choix du parseur YAML (SnakeYAML Engine, confirmé le 2026-12-09).
- [x] Borne haute de `public_introduction_seconds` : aucune pour l'instant (Tim, 2026-12-09).
- [x] Geler les déplacements pendant une pause (`GAME_FLOW.md` §12, 2026-12-10) ; ressenti à vérifier en vraie partie.
- [ ] Ajouter la permission dédiée d'hôte (en plus de l'OP) pour les commandes `/virus`.

## Décisions fonctionnelles ouvertes
- [x] Définir l'effet d'une seringue sur une cible non infectée.
- [x] Définir le comportement vocal pendant une pause.
- [x] Définir le comportement d'une analyse en cas de déconnexion du chercheur.
- [x] Définir les règles d'arbitrage des actions simultanées.
- [x] Définir le détail des mini-jeux scientifiques (principe : 3 à 5 s, cliquer sur des éléments ; contenu visuel exact en phase 6).
- [x] Définir le comportement exact de la pause pendant les annonces.
- [x] Définir la politique de réintégration après expulsion.
- [x] Définir les règles d'inactivité et d'AFK.
- [x] Définir les règles de transfert ou d'absence de l'hôte.
- [ ] Choisir les emplacements des caméras sur la carte (propriétaire de la carte).

- [ ] Confirmer les interprétations du 2026-12-18 (skins, pseudos, mobs, protection) listées dans `DECISION_REGISTER.md`.
- [ ] Fournir les 12 skins roleplay (PNG 64×64, modèle large ou fin) pour remplacer les emplacements provisoires.

## Architecture et réalisation
- [x] Phase 4 : décisions de Tim sur la réinfection, la victoire du Justicier et le tir sur soi-même (1A 2A 3A).
- [x] Objets et interactions pour le vote, la seringue et les tirs (phase 6) ; les commandes restent pour les tests.
- [x] Corps des victimes de tir (phase 6).
- [x] Phase 5 : décisions de Tim (1A 2A 3A 4A 5A).
- [x] Mini-jeux d'analyse et de clonage (phase 6).
- [x] Caméras et moniteurs (phase 6).
- [x] Phase 6 : décisions de Tim (1A, téléphone tout le temps sauf pause, 3A 4A 5A 6A).
- [ ] Ressources graphiques des objets de rôle (objets vanilla renommés pour l'instant).
- [x] Schéma SQLite et migrations (phase 8, version 1).
- [x] Phase 8 : décisions de Tim (1A 2A 3A 4A 5A).
- [ ] Définir les contrats réseau et les stratégies de synchronisation.
- [x] Canaux vocaux indépendants et portée asymétrique (phase 7) ; à vérifier en partie réelle avec Simple Voice Chat.
- [x] Phase 7 : décisions de Tim (1A 2A 3A 4A).
- [x] Persister messages et appels manqués dans SQLite (phase 8).
- [ ] Prototyper le rendu des interfaces personnalisées.
- [ ] Définir les ressources graphiques et sonores.
- [x] Créer la validation de configuration YAML (fichiers serveur, gameplay, lobby, communication, persistance).
- [x] Créer la validation de carte (phase 2).
- [ ] Adaptateurs de portes de mods, redstone et blocs décoratifs.
- [x] Statut des joueurs arrivés après le verrouillage du lobby : spectateurs (2026-12-09).
- [x] Mettre en place les tests unitaires (phase 1).
- [ ] Mettre en place les tests d'intégration Fabric.

## Validation finale
- [x] Tests automatisés de parties complètes à 8 et 12 joueurs, de sécurité et de performance (phase 9).
- [x] Phase 9 : décisions de Tim (1A 2A 3A).
- [ ] V1 finale 1.0.0 : après une vraie partie à 8 et une à 12 joueurs sans bug bloquant, puis tag `v1.0.0`.
- [ ] Exécuter les tests sur serveur intégré.
- [ ] Exécuter les tests sur serveur dédié local.
- [ ] Exécuter les tests sur serveur dédié distant.
- [ ] Tester reconnexion et reprise après crash avec SQLite.
- [ ] Tester le mode mémoire et son avertissement de perte de session.
- [ ] Réaliser une partie complète à 8 joueurs (suivre `docs/06-testing/REAL_GAME_TEST_GUIDE.md`).
- [ ] Réaliser une partie complète à 12 joueurs.
