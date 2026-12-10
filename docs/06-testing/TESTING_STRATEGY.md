# TESTING_STRATEGY.md

**Version :** 1.0  
**Statut :** PROPOSED — VALIDATION REQUIRED

## 1. Objectifs
Vérifier les règles, la sécurité, la stabilité, la reprise et les performances avant chaque livraison.

## 2. Pyramide
1. Tests unitaires des modèles et services métier.
2. Tests d'intégration des repositories, événements et systèmes.
3. Tests d'intégration Fabric et réseau.
4. Tests manuels en environnement Minecraft.
5. Tests de partie complète à 8 et 12 joueurs.

## 3. Tests critiques
### Rôles
- Composition correcte pour chaque nombre de joueurs.
- Confidentialité des rôles.
- Pouvoirs et limites d'utilisation.
- Conditions de victoire indépendantes.

### Infection
- Cycle J/J+1/J+2.
- Chaîne circulaire et saut des morts.
- Déconnectés vivants ciblables.
- Réinfection.
- Antidote et anticorps.
- Propagations persistantes après élimination.

### Joueurs et phases
- Déconnexion/reconnexion.
- Changement de phase.
- Verrouillage/déverrouillage des chambres.
- Pause et reprise.
- Spectateurs isolés.

### Communications
- Appels, refus, appels manqués.
- Messages hors ligne.
- Portée asymétrique.
- Canaux spectateurs séparés.
- Aucun accès de l'hôte aux contenus privés.

### Persistance
- SQLite : arrêt, crash, reprise.
- Sauvegarde corrompue.
- Mode mémoire.
- Absence de doubles événements après restauration.

## 4. Tests de sécurité
- Falsification de paquets client.
- Demande d'une capacité non autorisée.
- Cible invalide ou morte.
- Accès à des données secrètes.
- Usurpation d'identité de destinataire.
- Injection de message inter-session.
- Manipulation des ressources côté client.

## 5. Tests de performance
- Charge à 12 joueurs.
- Plusieurs interactions simultanées.
- Échéances multiples à la transition de phase.
- Propagations et notifications simultanées.
- Mesure de l'impact des interfaces et particules.
- Vérification absence de polling coûteux à chaque tick.

## 6. Matrice d'environnement
- Serveur intégré.
- Serveur dédié local.
- Serveur dédié distant.
- SQLite.
- Mémoire.
- Client avec différentes résolutions.

## 7. Critères de livraison
Aucun bug bloquant de règle, sécurité ou perte de données. Tous les tests critiques passent. Les limites connues sont documentées. Les versions des dépendances sont figées et testées.

## 8. Mise en œuvre (phase 9)
Tests automatisés (`./gradlew test`, 201 tests au 2026-12-10), exécutés à chaque push par la CI avec un démarrage de serveur dédié :
- **Parties complètes** (`GameSimulationTest`) : 200 parties aléatoires de 8 à 12 joueurs (40 par taille), avec des actions valides et invalides de tous les joueurs, déconnexions, pauses, et une sauvegarde suivie d'une restauration dans un nouveau moteur toutes les 25 étapes. Vérifié : aucune exception, une élimination n'arrive qu'une fois et est définitive, une seule fin de partie, numéros et composition intacts, état identique après restauration. Ces simulations ont révélé deux défauts corrigés : la sauvegarde encodait tout l'état à chaque tick, et le journal d'appels pouvait grossir sans limite.
- **Sécurité** (`SecurityTest`, §4) : inconnu, mort, mauvais rôle, mauvaise phase, cible invalide (0, négatif, hors limites), message à soi-même, vide ou trop long, partie en pause ; chaque action refusée laisse l'état inchangé. Votes des terroristes envoyés aux seuls terroristes, conversations propres à chaque joueur. Côté Fabric : les paquets client sont bornés (`VirusPayloads`), les mini-jeux sont validés par jeton et par durée, l'administration vérifie la permission d'hôte.
- **Performance** (`PerformanceTest`, §5), mesures sur la machine de développement pour une partie de 12 joueurs avec 1 000 messages : moteur + sauvegardes 0,003 ms par tick, sauvegarde complète 1,3 ms, routage vocal 1,4 µs par paquet micro. Les seuils des tests sont dix fois plus larges.
- **Persistance** : `SqliteTest`, `GameSavesTest`, `GameRestoreTest`, `GameStateCodecTest`.

Restent manuels (§6, `TODO.md`) : serveur intégré, serveur dédié local et distant, parties réelles à 8 et 12 joueurs avec Simple Voice Chat, arrêt brutal du serveur pendant une journée.
