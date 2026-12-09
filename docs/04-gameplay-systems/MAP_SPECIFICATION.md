# MAP_SPECIFICATION.md

**Version :** 1.0  
**Statut :** CONSOLIDATED — VALIDATION REQUIRED  
**Décisions intégrées :** 2026-12-09 (voir `docs/08-decisions/DECISION_REGISTER.md`)

## 1. Principe
Carte fixe dédiée, construite manuellement par le propriétaire du projet. Le mod ne construit et ne modifie pas la structure physique ; il exploite la carte via configuration.

## 2. Identification hybride
- Coordonnées configurables pour salles, zones, chambres, téléportations, rassemblement, départs et arrivées.
- Marqueurs posés par commandes en jeu pour terminaux, caméras, objets, portes, téléportations et spawns.

## 3. Hiérarchie
`MAP` > `AREA` > `ROOM`. Les pièces utilisent des coordonnées min/max X/Y/Z.

## 4. Marqueurs
`TERMINAL`, `CAMERA`, `TELEPORT`, `DOOR`, `OBJECT`, `SPAWN`. `GATHERING` n'est pas requis pour le MVP ; le point de rassemblement est configuré explicitement.

Sous-types de `TERMINAL` : `JOURNALIST` (enquête), `LAB` (analyse), `MEDICAL` (borne médicale), `CLONING_CELL` (cellule spéciale du vaccin), `CAMERA_MONITOR` (moniteur de la salle des caméras).

`CAMERA` : point de vue (position et orientation) affiché sur les moniteurs. Les emplacements sont choisis et posés par le propriétaire de la carte.

## 5. Portes
Support visé : portes Minecraft, doubles portes, trappes, portes de mods tiers, redstone et blocs décoratifs. Un adaptateur peut être nécessaire ; compatibilité universelle non garantie. États logiques : `OPEN`, `CLOSED`, `LOCKED`.

## 6. Chambres
Une chambre par joueur, attribution automatique au début. Assignation conservée pendant la partie, reconnexion et reprise. Nouvelle partie : nouvelle assignation. Lancement bloqué si chambres insuffisantes.

La nuit téléporte les joueurs dans leur chambre, verrouille les portes et désactive le vocal de proximité. À la fin de nuit, les portes sont déverrouillées et la sortie est manuelle.

## 7. Configuration
```text
config/virus/maps/mansion/
  map.yml
  areas.yml
  rooms.yml
  markers.yml
  doors.yml
  teleports.yml
```

## 8. Commandes
- `/virus marker create/remove/list/info/edit`
- `/virus room create/edit`
- `/virus area create`
- `/virus map validate/reload/save/debug`

Placement à la position du joueur ou bloc ciblé via `--target`.

Les commandes modifient la configuration en mémoire. `/virus map validate` contrôle, `/virus map save` sauvegarde explicitement avec backup, `/virus map reload` recharge la dernière configuration sauvegardée et avertit en cas de modifications non sauvegardées. Reload interdit pendant une partie active.

## 9. Debug
`/virus map debug` avec sous-commandes rooms, markers, teleports, doors, off. Particules, contours et labels. Admin uniquement ; non visible par les joueurs ordinaires pendant une partie.

## 10. Validation
Bloquant : monde invalide, configuration invalide, chambres insuffisantes, spawn manquant, coordonnées invalides, IDs doublons, porte de chambre non contrôlable, téléportation indispensable absente.

Bloquant également : absence de terminal `LAB` ou de `CLONING_CELL`.

Warnings : chevauchements, marqueurs inutilisés, pièces sans zone, marqueurs optionnels absents.

## 11. Architecture indicative
`MapManager`, `WorldResolver`, `AreaManager`, `RoomManager`, `MarkerManager`, `DoorManager`, `TeleportManager`, `BedroomAssignmentManager`, `MapValidationService`, `MapDebugRenderer`, `MapConfigurationRepository`.

## 12. Implémentation (phase 2, 2026-12-09)
La carte active est désignée par `server.map` dans `server.yml` (défaut : `mansion`). Au premier démarrage, un dossier de carte vide est créé.

### Formats YAML
Identifiants : 1 à 32 caractères `a-z`, `0-9`, `_`, uniques sur toute la carte. Positions de blocs `{x, y, z}` entières ; emplacements `{x, y, z, yaw, pitch}`.

```yaml
# map.yml
map:
  id: mansion
  name: "Manoir"
  world: "minecraft:overworld"
  gathering_point: {x: 0.5, y: 64, z: 0.5, yaw: 0, pitch: 0}
# areas.yml
areas:
  - {id: first_floor, name: "Étage", min: {x: 0, y: 70, z: 0}, max: {x: 60, y: 80, z: 40}}
# rooms.yml (une chambre = bedroom: true, spawn obligatoire)
rooms:
  - id: bedroom_1
    name: "Chambre 1"
    area: first_floor
    bedroom: true
    min: {x: 0, y: 70, z: 0}
    max: {x: 6, y: 74, z: 6}
    spawn: {x: 3.5, y: 70, z: 3.5, yaw: 180, pitch: 0}
# markers.yml (TERMINAL, CAMERA, OBJECT, SPAWN)
markers:
  - {id: lab_pc, type: TERMINAL, terminal_type: LAB, room: lab, location: {x: 10.5, y: 64, z: 3.5, yaw: 0, pitch: 0}}
# doors.yml (marqueurs DOOR : bloc de porte, trappe ou portillon vanilla)
doors:
  - {id: bedroom_1_door, room: bedroom_1, position: {x: 3, y: 70, z: 6}}
# teleports.yml (marqueurs TELEPORT : destinations nommées)
teleports:
  - {id: hall, destination: {x: 20.5, y: 64, z: 10.5, yaw: 90, pitch: 0}}
```

### Commandes (OP)
- `/virus area create <id> <de> <à>`
- `/virus room create <id> <de> <à> [bedroom]` ; `/virus room edit <id> spawn | bedroom <true|false> | area <zone|none> | bounds <de> <à> | name <texte>`
- `/virus marker create <type> <id> [<sous-type>] [--target]` ; `remove`, `list [type]`, `info`, `edit <id> move [--target] | room <pièce|none>`. Un marqueur est rattaché automatiquement à la plus petite pièce qui le contient.
- `/virus map validate | save | reload [confirm] | setgathering | tp <id> | debug <rooms|markers|teleports|doors|all|off>`. `tp` (test) accepte une téléportation, une pièce (son spawn) ou `gathering`.
- Sauvegarde : backup du précédent état dans `maps/<id>/backups/<horodatage>/` (20 derniers conservés).

### Interprétations techniques
- « Porte de chambre contrôlable » : porte, trappe ou portillon vanilla. Portes de mods, redstone et blocs décoratifs : adaptateurs plus tard.
- « Téléportation indispensable » : aucune téléportation nommée n'est exigée en V1 ; seuls le point de rassemblement et le spawn de chaque chambre sont obligatoires (décision du 2026-12-09).
- « Marqueurs inutilisés » : une porte rattachée à aucune pièce.
- Moins de 8 chambres : erreur ; 8 à 11 : avertissement (parties limitées) ; au lancement, erreur si chambres < joueurs.
