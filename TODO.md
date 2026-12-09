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

## Architecture et réalisation
- [x] Phase 4 : décisions de Tim sur la réinfection, la victoire du Justicier et le tir sur soi-même (1A 2A 3A).
- [ ] Remplacer les commandes `/virus vote|inject|shoot` par les objets et interactions (phases 5 et 6), avec contrôle de distance.
- [ ] Corps des victimes de tir (phase 6).
- [ ] Phase 5 : décisions de Tim (test médical après antidote, distances, durée, pause pendant une action, cibles du prélèvement).
- [ ] Mini-jeux d'analyse et de clonage (phase 6) à la place de l'attente de 4 s.
- [ ] Caméras et moniteurs (phase 6).
- [ ] Valider le schéma SQLite et les migrations.
- [ ] Définir les contrats réseau et les stratégies de synchronisation.
- [ ] Prototyper les canaux vocaux indépendants et la portée asymétrique.
- [ ] Prototyper le rendu des interfaces personnalisées.
- [ ] Définir les ressources graphiques et sonores.
- [x] Créer la validation de configuration YAML (fichiers serveur, gameplay, lobby, communication, persistance).
- [x] Créer la validation de carte (phase 2).
- [ ] Adaptateurs de portes de mods, redstone et blocs décoratifs.
- [x] Statut des joueurs arrivés après le verrouillage du lobby : spectateurs (2026-12-09).
- [x] Mettre en place les tests unitaires (phase 1).
- [ ] Mettre en place les tests d'intégration Fabric.

## Validation finale
- [ ] Exécuter les tests sur serveur intégré.
- [ ] Exécuter les tests sur serveur dédié local.
- [ ] Exécuter les tests sur serveur dédié distant.
- [ ] Tester reconnexion et reprise après crash avec SQLite.
- [ ] Tester le mode mémoire et son avertissement de perte de session.
- [ ] Réaliser une partie complète à 8 joueurs.
- [ ] Réaliser une partie complète à 12 joueurs.
