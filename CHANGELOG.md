# Changelog

Toutes les évolutions notables du projet sont consignées ici.

## [Unreleased]
### Skins roleplay, pseudos, mobs et protection du monde (demandes du 2026-12-18)
- Skins roleplay : 12 skins configurables (`skins.yml`), tirage distinct dans le lobby, redistribution reproductible au lancement (identifiant de partie + numéro), affichage côté client (mixin `PlayerInfo#getSkin`), corps des victimes au skin roleplay. 12 textures provisoires.
- Pseudos masqués au-dessus des têtes (équipe `virus_hidden`) et remplacés par le nom du personnage dans la liste Tab (mixin `PlayerInfo#getTabListDisplayName`) ; vrais pseudos sur les téléphones seulement.
- Aucun spawn de mobs : règles de jeu du monde désactivées au démarrage, autres arrivées de mobs refusées.
- Protection du monde pour les joueurs ni créatifs ni opérateurs, lobby et partie : blocs, blocs interactifs, portillons, armor stands, cadres, pots de fleurs, entités et objets protégés ; terminaux, objets de rôle, portes et trappes restent utilisables (`world.yml`).
- 16 nouveaux tests (`SkinAssignmentServiceTest`, `ProtectionPolicyTest`, `ConfigParserTest`).

### Tests en vraie partie
- Guide de test pour les parties réelles à 8 et 12 joueurs : `docs/06-testing/REAL_GAME_TEST_GUIDE.md` (installation, préparation de la carte, listes de contrôle, modèle de bug).
- Gel des déplacements pendant une pause (`GAME_FLOW.md` §12) : les joueurs vivants sont ramenés à leur position s'ils s'en écartent de plus de 0,2 bloc, la vue reste libre, les spectateurs ne sont pas concernés (`PauseFreeze`, 4 tests).

### Phase 9 — Stabilisation (1.0.0-rc.1)
- Simulations de 200 parties complètes de 8 à 12 joueurs avec sauvegardes et restaurations en cours de partie.
- Tests de sécurité (actions refusées sans effet, secrets) et de performance (tick, sauvegarde, routage vocal).
- Corrections : la sauvegarde ne réencode plus l'état à chaque tick (compteur de révisions) et s'écrit en JSON (10 fois plus rapide) ; journal d'appels limité à 200 lignes par joueur.
- README à jour (installation, commandes) ; build de distribution par tag `v<version>` (release GitHub) ; version 1.0.0-rc.1.
- 16 nouveaux tests (201 au total).

### Phase 8 — Persistance et reprise
- Fournisseur SQLite (`sqlite-jdbc` 3.55.0.0 embarqué) avec migrations versionnées et transactions ; repli en mode mémoire avec avertissement si la base est inutilisable.
- Sauvegarde de l'état complet de la partie : écriture immédiate des changements critiques, horloge toutes les 30 s, sauvegarde supprimée en fin de partie.
- Reprise au redémarrage : `/virus recovery` (`resume` / `restart`), reprise automatique sans hôte après 60 s, horloge gelée pendant l'arrêt, état `RECOVERY` pour une sauvegarde invalide, lancements bloqués en attendant.
- Arrêt propre du serveur avec SQLite : la partie est conservée.
- 22 nouveaux tests (185 au total).

### Phase 7 — Communications
- Plugin Simple Voice Chat : vocal de proximité des vivants selon la phase, appels individuels sans limite de distance, portée asymétrique (2 blocs autour d'un participant), canal vocal des spectateurs, groupes refusés pendant la partie.
- Téléphone complet : contacts, appels (occupé, refus, appels manqués, raccrocher), messagerie avec livraison différée, journal d'appels, état de l'appel dans le HUD.
- Appels interrompus à la pause, à l'élimination et à la déconnexion.
- Canal texte des spectateurs ; chat vanilla bloqué pour les vivants pendant la partie.
- 13 nouveaux tests (163 au total).

### Phase 6 — Interfaces
- Contrat réseau client/serveur typé et borné ; intentions client revalidées par le serveur.
- HUD minimal (phase, heure virtuelle, progression), annonces, notifications privées.
- Écrans : révélation privée, terminaux (borne médicale, enquête, laboratoire, cellule de clonage, moniteurs), vote d'infection, mini-jeux, téléphone (contacts), révélation finale, administration.
- Mini-jeux d'analyse et de clonage avec jeton serveur ; l'attente de 4 s disparaît pour ces deux actions.
- Objets de rôle (pistolet, revolver, seringue, fiole, échantillon) et tir en ligne de mire.
- Corps des victimes de tir ; caméras en direct.
- 5 nouveaux tests (150 au total).

### Phase 5 — Rôles et objectifs
- Borne médicale des citoyens ordinaires (un test privé par partie).
- Enquête du journaliste (4 s au terminal, une par jour, historique privé, porteur vu comme citoyen ordinaire).
- Laboratoire : alternance prélèvement/analyse (tirage au jour 1), prélèvement, transmission, analyse, résultat aux deux chercheurs, expiration en fin de journée.
- Vaccin : annonce « porteur trouvé » le soir, clonage le lendemain avec le porteur dans la cellule, victoire immédiate des citoyens ; sinon progression perdue.
- Vérifications de distance côté serveur à partir des marqueurs de la carte (`MapRoleWorld`).
- Commandes provisoires `/virus medical|investigate|notes|sample|analyze|clone`.
- 20 nouveaux tests (145 au total).

### Phase 4 — Règles centrales
- Moteur de règles `RulesEngine` indépendant de Minecraft : vote d'infection de la nuit 1, propagation circulaire, morts à J+2, antidote, porteur d'anticorps, réinfection.
- Pistolet des terroristes (une balle), seringue (une utilisation), revolver du Justicier (une balle par jour, suicide sur un innocent), Fanatique.
- Conditions de victoire (terroristes, citoyens, Justicier, Fanatique, match nul) ; fin immédiate, révélation finale et écran final de 15 s.
- Annonces publiques (morts du virus au début du jour, tirs à la fin de la journée), messages privés des terroristes, éliminés en spectateur.
- Commandes provisoires `/virus vote|inject|shoot <numéro>`.
- 23 nouveaux tests (125 au total).

### Phase 3 — Session, joueurs et phases
- Session unique : rôles (tableau fixe), porteur d'anticorps secret, numéros aléatoires, chambres.
- GameClock en temps réel avec pause ; phases révélation, introduction, nuit, jour, annonces.
- Nuit : retour en chambre, portes fermées et verrouillées ; jour : déverrouillage.
- Déconnexion/reconnexion sans réattribution ; arrivées extérieures en spectateur.
- Bus d'événements interne synchrone et événements de session, phase et joueurs.
- Commandes `/virus confirm`, `game`, `skip`, `pause`, `resume`, `stop` ; `/virus lobby unlock` remplacé par `stop`.
- Mode aventure, aucun dégât vanilla, pas de faim, nettoyage en fin de partie.
- 19 nouveaux tests (102 au total).

### Phase 2 — Carte et lobby
- Configuration de carte `config/virus/maps/<id>/` (map, areas, rooms, markers, doors, teleports) : lecture, écriture avec backup, rechargement protégé.
- Validation de carte (monde, rassemblement, identifiants, références, chambres, spawns, portes contrôlables, terminaux LAB et CLONING_CELL, hauteur, chevauchements).
- Commandes `/virus area|room|marker|map` dont debug par particules et téléportation de test.
- Lobby : entrée automatique, READY informatif, liste, validation pré-lancement, lancement manuel avec verrouillage, spectateurs au-delà de 12, attribution aléatoire des chambres.
- Options de test `server.development` et clé `server.map`.
- 41 nouveaux tests (83 au total).

### Phase 1 — Socle technique
- Projet Gradle Fabric unique (Minecraft 26.2, Fabric Loader 0.20.1, Fabric API 0.161.1+26.2, Loom 1.19.7, Gradle 9.8.2, Java 25).
- Bootstrap du mod (entrées commune et client), indépendant de Fabric pour être testable.
- Configuration YAML `config/virus/` : création des fichiers par défaut, lecture typée, validation (syntaxe, types, bornes hôte, valeurs fixes, cohérence, chemins), rechargement refusé si invalide ou en partie.
- Logging centralisé (`virus/<composant>`).
- Commandes OP `/virus version`, `/virus diag`, `/virus config validate`, `/virus config reload`.
- Abstraction de persistance (`PersistenceProvider`, `Repository`) et fournisseur mémoire ; SQLite prévu en phase 8 (repli mémoire signalé en attendant).
- Tests unitaires initiaux (42) et CI GitHub Actions.
- Matrice de compatibilité vérifiée.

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
