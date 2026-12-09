# ADR-002 — Persistance interchangeable

**Statut :** ACCEPTED  
**Date :** 2026-12-09

## Contexte
Le jeu doit fonctionner avec ou sans base de données. La reprise après crash est souhaitée lorsque la persistance est activée.

## Décision
Deux fournisseurs derrière une abstraction :
- `SQLitePersistenceProvider`
- `MemoryPersistenceProvider`

Le moteur ne dépend pas du fournisseur concret. Seules les données nécessaires à la reprise sont persistées. En mémoire, les données survivent aux déconnexions tant que le processus fonctionne, mais sont perdues après arrêt ou crash.

## Conséquences
Les repositories doivent avoir des contrats identiques. L'hôte doit être averti des limites du mode mémoire.
