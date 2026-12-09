# ADR-005 — Carte fixe et configuration hybride

**Statut :** ACCEPTED  
**Date :** 2026-12-09

## Décision
La carte est construite manuellement. Le mod ne génère ni ne modifie sa structure physique. La configuration combine coordonnées YAML et marqueurs posés en jeu. Hiérarchie `MAP > AREA > ROOM`.

## Conséquences
La validation de carte est un prérequis de lancement. Les modifications de configuration sont explicites, validées et sauvegardées avec backup.
