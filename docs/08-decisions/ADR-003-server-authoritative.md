# ADR-003 — Serveur autoritaire

**Statut :** ACCEPTED  
**Date :** 2026-12-09

## Décision
Le serveur Minecraft est l'autorité absolue pour les règles, états, rôles, ressources, interactions, communications et conditions de victoire.

Le client transmet des intentions et affiche les données autorisées. Il ne décide jamais d'un résultat de gameplay.

## Conséquences
Toute action doit être validée côté serveur. Les secrets ne sont jamais transmis aux clients non autorisés.
