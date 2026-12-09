# ADR-001 — Stack technique

**Statut :** ACCEPTED WITH VERIFICATION  
**Date :** 2026-12-09

## Contexte
Le projet doit être indépendant du modpack Fabric 1.20.1 et viser une version Minecraft récente.

## Décision
- Minecraft Java 26.2 comme cible choisie.
- Fabric comme mod loader.
- Java 25.
- Gradle avec Fabric Loom.
- SQLite JDBC optionnel.
- YAML.
- Simple Voice Chat.

## Conséquences
La compatibilité réelle des versions et API doit être vérifiée avant initialisation. La cible Minecraft est une décision de projet, pas une preuve de disponibilité des dépendances.
