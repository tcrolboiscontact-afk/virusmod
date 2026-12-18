# GAMEPLAY_SYSTEMS.md

**Version :** 1.0  
**Statut :** CONSOLIDATED — FINAL REVIEW REQUIRED  
**Décisions intégrées :** 2026-12-09 (voir `docs/08-decisions/DECISION_REGISTER.md`)

## 1. Périmètre
Décrit les systèmes transversaux : horloge, phases, joueurs, infection, élimination, capacités, inventaires, interactions, terminaux, laboratoires, bornes médicales, notifications, spectateurs, victoires et persistance.

## 2. Systèmes
- `GameEngine` : coordination.
- `GameStateManager` : état global.
- `GameClock` : horloge centrale.
- `GamePhaseManager` : transitions.
- `PlayerStateManager` : état des joueurs.
- `RoleManager` : rôles.
- `InfectionManager` : infection et propagation.
- `EliminationManager` : éliminations.
- `AbilityManager` : capacités.
- `InteractionManager` : interactions.
- `InventoryManager` : ressources.
- `TerminalManager` : terminaux.
- `LaboratoryManager` : prélèvements, analyses, vaccin.
- `MedicalSystemManager` : bornes médicales.
- `SpectatorManager` : spectateurs.
- `NotificationManager` : notifications.
- `VictoryManager` : conditions de victoire.
- `CorpseManager` : corps des victimes de tir.
- `CameraManager` : caméras et moniteurs.
- `GamePersistenceService` : persistance.

## 3. Temps et phases
Une horloge centrale est la seule source temporelle. Durées par défaut : journée 360 s, nuit 60 s, annonces 15 s, introduction 30 s. Les phases et transitions sont gérées centralement. Voir `GAME_FLOW.md`.

## 4. Joueurs
Connexion et état de vie sont indépendants. Un joueur déconnecté reste vivant et ciblable. Son rôle, numéro, chambre, ressources, infection et progression sont conservés. Une reconnexion restaure son état sans réattribution.

## 5. Infection
- Jour J : infection.
- Début J+1 : propagation au premier vivant dans chaque direction de la chaîne circulaire.
- Début J+2 : mort si l'infection actuelle n'est pas traitée et si anticorps absents.
- Les morts sont sautés ; les déconnectés vivants restent inclus.
- Réinfection : nouveau compte à rebours, propagations précédentes maintenues.
- Antidote : empêche la mort de l'infection actuelle, ne bloque pas la propagation.
- Anticorps : empêche la mort, ne bloque pas la propagation, statut secret.

## 6. Élimination
Toute élimination passe par `EliminationManager`, est idempotente et actualise tous les systèmes concernés. Aucun dégât vanilla n'est actif pendant la partie. Les joueurs éliminés deviennent spectateurs. Les ressources et capacités sont supprimées. Les propagations déjà déclenchées restent actives.

## 7. Capacités
Toute activation est validée côté serveur : identité, rôle, phase, cible, distance, disponibilité et ressources. Les ressources sont consommées uniquement après exécution effective. Les règles précises restent dans `ROLES_SPECIFICATION.md`.

## 8. Inventaires
Les inventaires Minecraft ne sont pas la source de vérité des ressources de rôle. Les ressources sont suivies dans les données de partie. À l'élimination, elles sont supprimées et non transférées.

## 9. Interactions et terminaux
Les interactions sont validées côté serveur et reposent sur les marqueurs de carte. Une action interrompue est annulée sans résultat. Le journaliste peut enquêter une fois par jour sur un vivant via terminal, analyse de 3–5 secondes, proximité requise.

## 10. Laboratoire
Un prélèvement et une analyse par jour maximum. Les responsabilités alternent. Les échantillons expirent en fin de journée. Les deux chercheurs reçoivent le résultat. Analyse : échantillon utilisé sur un ordinateur, puis mini-jeu de 3 à 5 secondes, rejouable en cas d'échec tant que la journée dure. Une analyse positive déclenche l'annonce publique « porteur trouvé » le soir même ; le lendemain, le porteur doit être dans la cellule spéciale pendant qu'un chercheur réussit le mini-jeu de clonage, ce qui termine le vaccin et donne la victoire immédiate aux citoyens. Sinon, retour à zéro. Déconnexion pendant une analyse : analyse annulée, échantillon et tentative conservés jusqu'au soir.

## 11. Bornes médicales
Le citoyen dispose d'un test par partie, privé : `INFECTED` ou `NOT_INFECTED`. Le test ne révèle jamais les anticorps.

## 12. Spectateurs
Mode Minecraft `SPECTATOR`, déplacement libre, invisibles aux vivants, canaux séparés, aucune interaction de gameplay ou accès aux secrets.

## 13. Victoires
La partie s'arrête à la première victoire acquise, à tout moment. Plusieurs victoires ne coexistent que si le même événement les déclenche. Match nul uniquement lorsque toutes les conditions restantes sont impossibles.

## 14. Persistance
SQLite ou mémoire derrière une abstraction. Persister uniquement les données nécessaires à la reprise. En mémoire, crash ou arrêt = perte de session. Les opérations critiques doivent être idempotentes.

## 15. Corps
Une victime de tir laisse au sol une entité affichant son skin (son skin roleplay quand les skins roleplay sont activés, voir §18). Le corps n'a aucune interaction de gameplay et est retiré lors des annonces de fin de journée.

## 16. Caméras
Une salle de la carte contient des moniteurs reliés à plusieurs caméras réparties sur la carte (marqueurs `CAMERA`, posés par le propriétaire de la carte). Tout joueur vivant peut les utiliser librement en journée : vue en direct depuis la caméra choisie, sans le son ; le joueur reste immobile devant le moniteur et peut quitter à tout moment.

## 17. Points résolus le 2026-12-09
Seringue sur cible non infectée, vocal pendant pause, arbitrage des actions simultanées, analyse pendant déconnexion et mini-jeux : voir `GAME_RULES.md`, `ROLES_SPECIFICATION.md` et `GAME_FLOW.md`.

## 18. Skins roleplay, pseudos, mobs et protection du monde
Demandes de Tim du 2026-12-18, précisions de Tim du même jour intégrées (voir `DECISION_REGISTER.md`).

- **Skins roleplay** : chaque joueur reçoit un skin tiré au hasard dans une liste de 12 (`skins.yml`). Dans le lobby, le tirage prend un skin parmi les moins utilisés : 12 joueurs ont 12 skins différents. Au lancement d'une partie, les skins sont redistribués à partir de l'identifiant de la partie et du numéro public : chaque participant a un skin distinct, conservé toute la partie (reconnexion et reprise après crash comprises). Le serveur choisit, le client affiche (mod client obligatoire) : modèle du joueur, bras en vue à la première personne et liste des joueurs ; ni cape ni élytre. Le corps d'une victime de tir porte son skin roleplay. Nouveau tirage à chaque partie (décision de Tim). Les spectateurs gardent leur skin du lobby.
- **Textures** : fichiers PNG 64×64 au format skin Minecraft, rangés dans `assets/virus/textures/entity/skins/` du mod (ou d'un pack de ressources qui les remplace). Les 12 skins fournis sont des emplacements provisoires (silhouettes de couleur).
- **Pseudos** : les vrais pseudos ne sont visibles que sur les téléphones (décision de Tim). Aucun pseudo au-dessus des têtes, ni dans le lobby ni pendant la partie (équipe de tableau de score `virus_hidden`, affichage des noms « jamais ») ; la liste des joueurs (Tab) affiche le nom du personnage (`name` du skin) à la place du pseudo.
- **Mobs** : aucun spawn de mobs passifs ou hostiles. Les règles de jeu du monde sont désactivées au démarrage (`spawn_mobs`, `spawn_monsters`, patrouilles, phantoms, marchands ambulants, wardens, spawners, raids) et les autres arrivées de mobs (reproduction, golems, conversions…) sont refusées. Les mobs déjà présents dans le monde (décor) sont conservés (décision de Tim) ; les commandes et les œufs utilisés en créatif restent possibles.
- **Protection du monde**, dans le lobby et pendant la partie, pour tout joueur qui n'est ni en mode créatif ni opérateur (décision de Tim) : impossible de casser ou poser des blocs, d'utiliser les blocs interactifs (boutons, leviers, coffres, pots de fleurs, lits, établis…), d'utiliser ou de frapper les entités autres que les joueurs (armor stands, cadres, tableaux, corps, bateaux…) et d'utiliser les objets autres que les objets de rôle et la nourriture (seaux, œufs, perles…). Restent possibles : terminaux de la carte, objets de rôle (cibles joueurs), portes et trappes pour circuler (`allow_doors`, les portes des chambres restent verrouillées la nuit). Les portillons sont bloqués comme le reste, sauf ceux déclarés comme portes de la carte (décision de Tim).
- Réglages : `world.yml` (`hide_name_tags`, `disable_mob_spawning`, `protect_world`, `allow_doors`) et `skins.yml`.
