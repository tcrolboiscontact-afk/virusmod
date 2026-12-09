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
