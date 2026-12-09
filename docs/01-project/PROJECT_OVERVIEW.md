# PROJECT_OVERVIEW.md

**Projet :** VIRUS Minecraft  
**Version :** 1.0  
**Statut :** CONSOLIDATED — FINAL REVIEW REQUIRED

## 1. Vision
Créer un mod Minecraft multijoueur reproduisant l'expérience sociale et stratégique de l'épreuve « Virus » de *The Devil's Plan*. Le jeu repose sur des rôles secrets, des objectifs parfois contradictoires, une infection circulaire, des enquêtes, un vaccin, des communications et une carte dédiée.

La priorité est la fidélité aux règles centrales de l'épreuve. Les adaptations Minecraft servent l'immersion et l'ergonomie sans modifier silencieusement ces règles.

## 2. Périmètre V1
- Partie de 8 à 12 joueurs.
- Une seule session active par serveur.
- Carte fixe dédiée, construite manuellement.
- Lobby, attribution des rôles et numéros, phases jour/nuit.
- Rôles : Terroristes, Citoyens ordinaires, Chercheurs, Journaliste, Justicier et Fanatique selon la configuration.
- Infection, propagation, antidote et anticorps.
- Pistolets, seringues, tests, analyses et progression du vaccin.
- Terminaux, laboratoires, chambres et portes configurés.
- Téléphone, messagerie et appels individuels.
- Vocal de proximité et canal spectateur.
- Reconnexion et reprise après crash en mode SQLite.
- Mode mémoire sans base de données.

## 3. Hors périmètre V1
- Génération automatique de carte.
- Construction ou modification automatique de la carte par le mod.
- Plusieurs parties simultanées.
- Plugin externe tiers pour étendre le gameplay.
- Archivage des résultats et conversations après clôture.
- Système de récompenses, pièces ou économie.
- Multilingue dès la V1.
- Compatibilité universelle garantie avec tous les blocs de mods tiers.

## 4. Public et capacité
- Minimum : 8 joueurs.
- Maximum : 12 joueurs.
- Composition des rôles déterminée par le nombre de joueurs.
- Une partie active à la fois.

## 5. Plateforme et technologies
- Minecraft Java 26.2 : cible décidée, disponibilité et compatibilité à vérifier.
- Fabric.
- Java 25.
- Projet Gradle unique avec architecture modulaire interne.
- SQLite JDBC en mode persistant.
- Fournisseur mémoire sans base.
- YAML pour les configurations.
- Simple Voice Chat comme dépendance obligatoire pour une partie complète.

## 6. Modes d'hébergement
1. `INTEGRATED_SERVER` : serveur intégré, surtout pour tests et développement.
2. `LOCAL_DEDICATED_SERVER` : serveur dédié local.
3. `REMOTE_DEDICATED_SERVER` : serveur dédié distant.

Le gameplay doit rester indépendant du mode d'hébergement. Le serveur Minecraft reste l'autorité absolue dans les trois modes.

## 7. Principes non négociables
- Les données secrètes restent côté serveur.
- L'hôte joue normalement et reçoit un rôle.
- Les permissions administratives ne donnent pas accès aux secrets.
- Les communications privées ne sont jamais exposées dans les logs.
- Les règles de rôle ne sont pas modifiées sans validation.
- Une partie ne doit pas dépendre de la présence continue de l'hôte.
- La reconnexion restaure le joueur sans réattribution de rôle.
- La fin de partie entraîne la suppression des données temporaires.

## 8. Critères de réussite
- Partie complète stable à 8–12 joueurs.
- Règles appliquées sans divergence entre clients.
- Protection des informations secrètes.
- Reprise cohérente après déconnexion et crash en mode SQLite.
- Fonctionnement local sans BDD en mode mémoire.
- Communications isolées selon les statuts et phases.
- Performances adaptées à un serveur de petite capacité.
