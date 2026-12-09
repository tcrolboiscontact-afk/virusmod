# Changelog

Toutes les évolutions notables du projet sont consignées ici.

## [Unreleased]
### Décisions du 2026-12-09
- Clôture des points `OPEN` : seringue, pause, AFK, expulsion, hôte, actions simultanées, analyse et déconnexion, mini-jeux, paramètres hôte, délais de révélation et de snapshot, absence de Simple Voice Chat.
- Nouvelles règles : fin de partie à la première victoire, vaccin par annonce « porteur trouvé » puis clonage en cellule spéciale, Justicier qui tue aussi la cible innocente, corps des victimes de tir, caméras, aucun dégât vanilla.
- Corrections de contradictions : Fanatique, clés YAML exposant des règles fixes, fournisseur de persistance en double, types de marqueurs.

### Documentation
- Regroupement des spécifications du projet dans une arborescence documentaire commune.
- Ajout des documents de règles, flux de partie, configuration, architecture de données, événements, tests et roadmap.
- Ajout des instructions permanentes pour Claude Code.
- Ajout des statuts `CONFIRMED`, `PROPOSED`, `OPEN`, `TO_VERIFY`, `IMPLEMENTED` et `TESTED`.

### Décisions structurantes reprises
- Fabric, Java 25 et cible Minecraft 26.2, sous réserve de vérification de compatibilité réelle.
- 8 à 12 joueurs et une seule session active.
- Serveur autoritaire.
- SQLite facultative et fournisseur mémoire obligatoire.
- Carte fixe configurée par coordonnées et marqueurs.
- Simple Voice Chat obligatoire pour une partie complète.
