# COMPATIBILITY_MATRIX.md

**Statut :** VERIFIED (2026-12-09) — versions figées pour la phase 1, build Fabric complet à confirmer par la CI

Versions vérifiées le 2026-12-09 auprès des sources officielles (Fabric Meta, Maven Fabric, Modrinth, Maven Central, services.gradle.org, branche `26.2` du Fabric Example Mod). Elles sont figées dans `gradle.properties` et `gradle/wrapper/gradle-wrapper.properties`.

| Élément | Version figée | Source / remarque |
|---|---|---|
| Minecraft Java | **26.2** | Version stable publiée (juin 2026). Jeu non obfusqué : aucun fichier de mappings. Des versions plus récentes existent (26.3, 26.4) ; maintien de 26.2 confirmé par Tim le 2026-12-09. |
| Java | **25** | Requis par Minecraft 26.2 et par le Fabric Example Mod 26.2 (`release = 25`). |
| Fabric Loader | **0.20.1** | Dernière version stable sur Fabric Meta pour 26.2 ; minimum déclaré par l'Example Mod 26.2. |
| Fabric API | **0.161.1+26.2** | Dernière version 26.2 sur Modrinth (2026-12-04). |
| Fabric Loom | **1.19.7** | Dernière version stable de la branche 1.19 (l'Example Mod 26.2 utilise `1.19-SNAPSHOT`). Plugin `net.fabricmc.fabric-loom` (variante sans remapping, dépendances en `implementation`). |
| Gradle | **9.8.2** | Version du wrapper de l'Example Mod 26.2 (Gradle 9.9.3 existe, non retenue tant que Loom 1.19 n'est pas validé avec). |
| Simple Voice Chat | **2.6.27+26.2** (Fabric) | Disponible pour 26.2 (Modrinth, 2026-10-28). Intégration en phase 7 ; non requis au démarrage du mod (lancement de partie bloqué s'il est absent). API, canaux et portée asymétrique restent `TO_VERIFY`. |
| SQLite JDBC | **3.55.0.0** (`org.xerial:sqlite-jdbc`) | Dernière version sur Maven Central (vérifiée le 2026-12-09). Ajoutée en phase 8, embarquée dans le jar via `include` (bibliothèques natives comprises). Si le pilote ou le fichier est inutilisable, repli en mode mémoire avec avertissement. |
| Parseur YAML | **SnakeYAML Engine 3.2** (`org.snakeyaml:snakeyaml-engine`) | `CONFIRMED` (Tim, 2026-12-09) : YAML 1.2, chargement sûr par défaut (aucune instanciation de classes arbitraires), licence Apache-2.0, embarqué dans le jar via `include`. |
| JUnit | **6.1.3** | Tests unitaires (`./gradlew test`). |

## Limites de la vérification
- L'environnement de développement de Claude n'a pas accès à `maven.fabricmc.net` ni aux serveurs Mojang : le build Fabric complet (`./gradlew build`) est exécuté par GitHub Actions (`.github/workflows/build.yml`). Le cœur Java (configuration, services, repositories) a été compilé et testé hors Loom.
- Le démarrage effectif en serveur intégré et en serveur dédié reste à confirmer manuellement (`./gradlew runClient`, `./gradlew runServer`).
