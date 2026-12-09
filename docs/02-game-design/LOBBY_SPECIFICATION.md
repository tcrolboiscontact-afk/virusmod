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
