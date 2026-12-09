# LOBBY_SPECIFICATION.md

**Version :** 1.0  
**Statut :** CONSOLIDATED — FINAL REVIEW REQUIRED  
**Décisions intégrées :** 2026-12-09 (voir `docs/08-decisions/DECISION_REGISTER.md`)

## 1. Règles
- 8 à 12 joueurs.
- Une seule partie active.
- Lobby ouvert à tous les joueurs autorisés sur le serveur.
- Démarrage manuel par l'hôte.
- `READY` informatif ; l'hôte peut lancer même si des joueurs ne sont pas prêts.
- L'hôte peut modifier les paramètres autorisés avant le départ.
- Les règles centrales ne sont pas modifiables.
- Aucun joueur ne rejoint après verrouillage du lobby.

## 2. Interface
Liste des joueurs, skin, pseudonyme, état prêt/pas prêt, nombre de joueurs, état des dépendances, validation carte et fournisseur de persistance.

## 3. Validation de lancement
Vérifier nombre de joueurs, monde, point de rassemblement, chambres suffisantes, marqueurs, portes, téléportations, dépendances et configuration.

Les erreurs bloquantes empêchent le lancement ; les avertissements sont présentés à l'hôte.

Simple Voice Chat est requis pour une partie complète. S'il est absent, le mod démarre mais le lancement de partie est bloqué (erreur), sauf option de test réservée au développement.

Au-delà de 12 joueurs présents au lancement, les joueurs supplémentaires deviennent spectateurs.

## 4. Lancement
1. Validation.
2. Verrouillage du lobby.
3. Création de session.
4. Attribution rôles, numéros et chambres.
5. Initialisation des ressources.
6. Sauvegarde initiale SQLite si applicable.
7. Révélation privée.
8. Introduction.
9. Première nuit.

## 5. Déconnexions
Après attribution, une déconnexion ne redistribue pas les rôles et ne libère pas la chambre. La composition initiale reste fixe.

## 6. Points résolus le 2026-12-09
- Expulsion : traitée comme une déconnexion, le joueur peut revenir avec son rôle.
- Inactivité/AFK : aucune sanction automatique en V1.
- Délai de révélation : 60 secondes par défaut.
- Dépendance vocale absente : lancement bloqué (§3).

## 7. Point restant
- Design graphique final : traité en phase 6 (interfaces), non bloquant.

## 8. Implémentation (phase 2, 2026-12-09)
- Tout joueur connecté entre dans le lobby ; s'il se déconnecte avant le lancement, il en sort (son READY est perdu).
- `/virus ready` et `/virus ready off` (joueurs), `/virus lobby` (liste), `/virus lobby check` et `/virus start` (hôte).
- Au-delà de 12 joueurs, les derniers arrivés dans le lobby deviennent spectateurs (mode Minecraft spectateur), décision du 2026-12-09.
- Chambres attribuées au hasard parmi les chambres configurées (décision du 2026-12-09).
- Le lancement s'arrête pour l'instant après le verrouillage et l'attribution des chambres ; la session, les rôles et la révélation arrivent en phase 3. `/virus lobby unlock` (hôte) rouvre le lobby en attendant.
- Un joueur qui arrive après le verrouillage devient spectateur (décision du 2026-12-09).
- Options de test (`server.development` dans `server.yml`) : lancement sans Simple Voice Chat, lancement sous 8 joueurs (conservée, décision du 2026-12-09). Désactivées par défaut, signalées par un avertissement.
