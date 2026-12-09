# ADR-004 — Session unique et modes d'hébergement

**Statut :** ACCEPTED  
**Date :** 2026-12-09

## Décision
Une seule partie active par serveur. Trois modes visés :
- `INTEGRATED_SERVER`
- `LOCAL_DEDICATED_SERVER`
- `REMOTE_DEDICATED_SERVER`

Le gameplay ne dépend pas du mode. L'hôte joue normalement et reçoit un rôle. Les droits administratifs ne révèlent aucun secret. En cas de déconnexion de l'hôte, la partie continue sans transfert automatique des droits.

Précision du 2026-12-09 : l'hôte est tout joueur OP ou disposant de la permission dédiée ; plusieurs hôtes peuvent coexister.
