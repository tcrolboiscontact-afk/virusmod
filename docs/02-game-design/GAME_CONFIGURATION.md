# GAME_CONFIGURATION.md

**Version :** 1.0  
**Statut :** PROPOSED — VALIDATION REQUIRED  
**Décisions intégrées :** 2026-12-09 (voir `docs/08-decisions/DECISION_REGISTER.md`)

## 1. Principes
Les paramètres sont centralisés dans des fichiers YAML. Les règles centrales ne sont pas modifiables par l'hôte. Toute valeur est validée au chargement et avant le lancement.

Les exemples ci-dessous sont des propositions de structure ; les noms définitifs et toutes les limites doivent être validés avant implémentation.

## 2. Arborescence proposée
```text
config/virus/
  server.yml
  gameplay.yml
  lobby.yml
  communication.yml
  persistence.yml
  world.yml   # protections du monde (2026-12-18)
  skins.yml   # skins roleplay (2026-12-18)
  maps/
    mansion/
      map.yml
      areas.yml
      rooms.yml
      markers.yml
      doors.yml
      teleports.yml
```

## 3. Exemple server.yml
```yaml
server:
  hosting_mode: LOCAL_DEDICATED_SERVER
  max_active_sessions: 1
  min_players: 8
  max_players: 12
  language: fr_FR
  map: mansion # dossier config/virus/maps/<map>/
  development: # options de test réservées au développement
    allow_launch_without_voice_chat: false
    allow_launch_below_min_players: false
```

## 4. Exemple gameplay.yml
```yaml
gameplay:
  day_duration_seconds: 360
  night_duration_seconds: 60
  announcement_duration_seconds: 15
  public_introduction_seconds: 30
  role_reveal:
    minimum_seconds: 10
    confirmation_timeout_seconds: 60 # configurable par l'hôte : 30 à 120
```

## 5. Exemple lobby.yml
```yaml
lobby:
  host_can_edit_allowed_settings: true
# Règles fixes codées en constantes, non exposées en YAML :
# lobby ouvert, démarrage manuel, READY informatif, verrouillage au lancement,
# vote d'infection uniquement la première nuit, table de composition standard.
```

## 6. Exemple communication.yml
```yaml
communication:
  proximity_voice:
    default_range_blocks: 16
    enabled_during_day: true
    enabled_during_night: false
    enabled_during_announcements: false
    wall_occlusion: false
  phone:
    individual_calls_only: true
    message_notification_seconds: 8
    active_call_restored_after_crash: false
  spectators:
    separate_voice_channel: true
    separate_text_channel: true
```

## 7. Exemple persistence.yml
```yaml
persistence:
  provider: SQLITE
  sqlite:
    file: "virus/virus.db"
    snapshot_interval_seconds: 30 # horloge ; les changements critiques sont écrits immédiatement
  memory:
    warn_host_on_start: true
```

## 7 bis. Exemples world.yml et skins.yml (2026-12-18)
Voir `GAMEPLAY_SYSTEMS.md` §18. Ces réglages sont lus au démarrage du serveur et à la connexion de chaque joueur.
```yaml
world:
  hide_name_tags: true       # aucun pseudo au-dessus des têtes
  disable_mob_spawning: true # aucun spawn de mobs (règles de jeu du monde modifiées)
  protect_world: true        # sauf créatif et opérateurs : ni casser, ni poser, ni utiliser blocs et entités
  allow_doors: true          # portes et trappes utilisables pour circuler (portillons bloqués)
```
```yaml
skins:
  enabled: true
  list:                      # 12 entrées ; seules les 12 premières sont utilisées
    - id: skin_01            # a-z, 0-9, _ ; unique
      name: "Personnage 1"   # affiché à la place du pseudo dans la liste Tab
      texture: skin_01       # assets/virus/textures/entity/skins/skin_01.png
      model: WIDE            # WIDE (bras larges) ou SLIM (bras fins)
```
Validation : liste vide avec `enabled: true`, identifiant en double ou nom de texture invalide = erreur bloquante ; moins de 12 skins = avertissement (des joueurs partageraient un skin).

## 8. Paramètres modifiables par l'hôte
Avant le lancement, l'hôte peut modifier uniquement :
- Durée de la journée : 5 à 7 minutes.
- Durée de la nuit : 30 secondes à 3 minutes.
- Introduction publique : durée, ou la passer.
- Délai de confirmation de la révélation : 30 à 120 secondes.

La durée des annonces (15 s) et la portée vocale (16 blocs) sont fixes.

L'hôte ne peut pas modifier :
- La composition fondamentale des rôles.
- Les pouvoirs centraux.
- Les conditions de victoire.
- Les règles d'infection.
- Les protections et effets de rôle.
- Les règles de confidentialité.
- Les limites de 8 à 12 joueurs.

## 9. Validation
Le validateur doit vérifier :
- Présence des fichiers obligatoires.
- Syntaxe YAML.
- Types des valeurs.
- Bornes numériques.
- Cohérence entre paramètres.
- Existence du monde et des ressources référencées.
- Compatibilité du fournisseur de persistance.
- Disponibilité de Simple Voice Chat pour une partie complète.

Les erreurs bloquantes empêchent le lancement. Les avertissements sont affichés à l'hôte.

## 10. Rechargement
- Les paramètres de partie ne peuvent pas être modifiés en cours de partie, sauf exception explicitement documentée.
- Les fichiers de carte ont leurs propres commandes de validation, sauvegarde et rechargement.
- Les changements non sauvegardés doivent être signalés.
- Un rechargement qui affecterait une partie active est interdit.

## 11. Points résolus le 2026-12-09
- Délai de révélation : 60 secondes.
- Snapshots : écriture immédiate des changements critiques, snapshot de l'horloge toutes les 30 secondes.
- Paramètres exposés à l'hôte : §8.
- Clés YAML : arborescence ci-dessus validée ; les règles fixes ne sont pas exposées.
- Simple Voice Chat absent : le mod démarre, le lancement de partie est bloqué, sauf option de test réservée au développement.
