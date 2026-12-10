# GAME_FLOW.md

**Version :** 1.0  
**Statut :** CONSOLIDATED — FINAL REVIEW REQUIRED  
**Décisions intégrées :** 2026-12-09 (voir `docs/08-decisions/DECISION_REGISTER.md`)

## 1. Lobby
- Lobby ouvert aux joueurs autorisés sur le serveur.
- 8 à 12 joueurs requis.
- Une partie active maximum.
- `READY` est informatif ; l'hôte peut lancer même si certains joueurs ne sont pas prêts.
- L'hôte peut modifier les paramètres autorisés avant la partie.
- Démarrage manuel uniquement.
- Le lancement verrouille le lobby et interdit les arrivées tardives.
- Validation de carte, monde, chambres, points de spawn, portes, marqueurs et dépendances avant lancement.
- Les déconnexions après attribution ne redistribuent pas les rôles.

## 2. Initialisation
1. Vérifier la composition et les prérequis.
2. Verrouiller le lobby.
3. Créer une session.
4. Attribuer les rôles.
5. Attribuer le porteur d'anticorps secrètement parmi les citoyens ordinaires.
6. Attribuer les numéros aléatoires.
7. Attribuer les chambres.
8. Initialiser les ressources et états.
9. Effectuer une sauvegarde initiale si SQLite.
10. Présenter la révélation privée.

Si les chambres sont insuffisantes ou la configuration critique invalide, le lancement est bloqué.

## 3. Révélation privée
- Chaque joueur reçoit uniquement les informations autorisées par son rôle.
- Durée minimale de lecture : 10 secondes.
- Le joueur peut confirmer après lecture.
- L'introduction publique commence lorsque tous ont confirmé ou lorsque le délai expire (60 secondes par défaut, configurable par l'hôte).
- Un joueur déconnecté conserve son rôle et sa chambre ; la partie peut démarrer sans lui après expiration.

## 4. Introduction publique
- Durée par défaut : 30 secondes.
- L'hôte peut la passer.
- Les communications de proximité restent désactivées.

## 5. Première nuit
- Téléportation aux chambres.
- Verrouillage des portes.
- Vocal de proximité désactivé.
- Téléphones actifs (disponibles à partir de la première nuit ; pas pendant la révélation ni l'introduction).
- Vote d'infection des terroristes.
- Résolution du vote à la fin de la nuit.
- Fin de nuit : déverrouillage des portes et début de journée.

## 6. Journée
- Durée par défaut : 6 minutes.
- Sortie manuelle des chambres.
- Vocal de proximité activé.
- Téléphones disponibles (décision du 2026-12-09 : tout le temps sauf pause).
- Capacités quotidiennes renouvelées selon chaque rôle.
- Les capacités autorisées peuvent être utilisées à tout moment en journée.
- Les joueurs déconnectés restent dans la simulation.

## 7. Fin de journée et annonces
- Suspendre les interactions de gameplay.
- Désactiver le vocal de proximité.
- Exécuter les annonces de fin de journée, dont les éliminations par balle et, le cas échéant, l'annonce « le porteur d'anticorps a été trouvé ».
- Retirer les corps des victimes de tir.
- Afficher les rôles selon les règles.
- Durée par défaut : 15 secondes.
- Téléphones toujours disponibles.
- Transition vers la nuit.

## 8. Nuits suivantes
Même séquence que la première nuit, sans nouveau vote d'infection terroriste.

## 9. Fin de partie
- La partie s'arrête dès la première victoire acquise, à tout moment, y compris en pleine journée.
- Toutes les conditions sont évaluées au même instant ; plusieurs victoires ne coexistent que si le même événement les déclenche.
- Match nul uniquement si toutes les victoires restantes sont impossibles.
- Écran final 15 secondes.
- Nettoyage et retour lobby automatique.

## 10. Déconnexion et hôte
- L'hôte est tout joueur OP ou disposant de la permission dédiée ; plusieurs hôtes peuvent coexister.
- La partie continue si l'hôte se déconnecte.
- Aucun transfert automatique des droits.
- L'hôte retrouve ses permissions à la reconnexion.
- Un joueur déconnecté conserve rôle, numéro, chambre, infection, ressources et progression.
- Un joueur éliminé hors ligne revient spectateur.

## 11. Crash et reprise
- SQLite : si hôte présent au redémarrage, choix `RESUME_GAME` ou `RESTART_GAME`.
- Si aucun hôte n'est connecté 60 secondes après le redémarrage, reprise automatique.
- L'horloge est gelée pendant l'arrêt : la phase reprend avec le temps restant au dernier snapshot.
- Sauvegarde corrompue ou incompatible : blocage de reprise et état `RECOVERY`.
- Mode mémoire : arrêt/crash = perte de partie.
- Implémentation (phase 8) : voir `DATABASE_SCHEMA.md` §8 (commandes `/virus recovery`, `resume`, `restart`).

## 12. Pause
- Seul un hôte peut mettre la partie en pause et la reprendre.
- La pause gèle l'horloge, les capacités, les déplacements et les interactions.
- Le vocal de proximité, les appels et la messagerie sont coupés pendant la pause ; un appel en cours est interrompu.
- Une pause demandée pendant les annonces prend effet à la fin des annonces.

## 13. Joueurs en surnombre, inactivité et expulsion
- Au-delà de 12 joueurs présents au lancement, les joueurs supplémentaires deviennent spectateurs.
- Aucune sanction automatique d'inactivité (AFK) en V1.
- Une expulsion est traitée comme une déconnexion : le joueur peut revenir et retrouve son rôle.

## 14. Implémentation (phase 3, 2026-12-09)
- `/virus start` valide, verrouille le lobby puis crée la session : rôles selon le tableau fixe, porteur d'anticorps secret parmi les citoyens ordinaires, numéros aléatoires, chambres.
- Enchaînement : révélation → introduction → nuit 1 → jour 1 → annonces → nuit 2 → … Les durées sont figées au lancement. Une horloge unique compte le temps réel ; elle est gelée en pause.
- Révélation provisoire dans le chat (écran en phase 6). Confirmation par `/virus confirm` après la durée minimale ; on passe à l'introduction quand tous ont confirmé ou à l'expiration.
- Introduction : `/virus skip` (hôte) la passe ; durée 0 = passée.
- Nuit : joueurs vivants connectés téléportés au spawn de leur chambre, portes de chambres fermées et verrouillées (clic refusé). Fin de nuit : déverrouillage, sortie manuelle.
- Pause : `/virus pause` et `/virus resume` (hôte) gèlent l'horloge ; pendant les annonces, la pause attend leur fin. Capacités et communications sont gelées par leurs systèmes (phases 5 à 7). Déplacements (2026-12-10) : chaque joueur vivant est ancré à sa position au début de la pause (ou à sa connexion pendant la pause) et y est ramené s'il s'en écarte de plus de 0,2 bloc ; la vue reste libre ; les spectateurs ne sont pas gelés.
- Connexions : un participant déconnecté reste dans la partie ; à son retour il retrouve tout (révélation renvoyée si besoin, retour en chambre la nuit). Toute autre personne devient spectateur.
- Pendant la partie : mode aventure, aucun dégât vanilla, pas de faim ; chronomètre en barre d'action ; titres à chaque phase.
- `/virus stop` (hôte) termine la partie sans vainqueur : nettoyage (inventaire, santé, faim, effets, XP), retour au point de rassemblement, tout le monde en mode aventure, lobby rouvert. Un arrêt du serveur termine aussi la partie (mode mémoire).
- `/virus game` (hôte) : phase, temps restant, joueurs et connexions, sans aucun rôle.
- Infection, éliminations et victoires : phase 4.
