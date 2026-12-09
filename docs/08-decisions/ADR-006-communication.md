# ADR-006 — Architecture de communication

**Statut :** ACCEPTED WITH VERIFICATION  
**Date :** 2026-12-09

## Décision
Simple Voice Chat est l'infrastructure vocale obligatoire pour une partie complète. Vocal proximité, téléphone et spectateurs utilisent des canaux séparés. Les appels sont individuels. Les communications privées ne sont pas accessibles à l'hôte ni enregistrées dans les logs.

## Point technique
La portée asymétrique 16 blocs en réception et 2 blocs en émission autour du participant au téléphone doit être validée par prototype avec l'API retenue.
