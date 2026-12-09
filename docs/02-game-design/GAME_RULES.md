# GAME_RULES.md

**Version :** 1.0  
**Statut :** CONSOLIDATED — FINAL REVIEW REQUIRED  
**Décisions intégrées :** 2026-12-09 (voir `docs/08-decisions/DECISION_REGISTER.md`)

Ce document regroupe les règles générales. Les pouvoirs détaillés des rôles sont définis dans `ROLES_SPECIFICATION.md`.

## 1. Format
- 8 à 12 joueurs.
- Une session active.
- Attribution aléatoire des numéros, indépendamment des rôles.
- Numéros fixes pendant toute la partie, organisés en cercle.
- Une carte dédiée avec chambres personnelles.

## 2. Composition des rôles

| Rôle | 8 joueurs | 9 | 10 | 11 | 12 |
|---|---:|---:|---:|---:|---:|
| Terroristes | 2 | 2 | 2 | 2 | 2 |
| Citoyens ordinaires (porteur inclus) | 2 | 2 | 3 | 4 | 5 |
| Chercheurs | 2 | 2 | 2 | 2 | 2 |
| Journaliste | 1 | 1 | 1 | 1 | 1 |
| Justicier | 1 | 1 | 1 | 1 | 1 |
| Fanatique | 0 | 1 | 1 | 1 | 1 |
| **Total** | **8** | **9** | **10** | **11** | **12** |

Le porteur d'anticorps est choisi secrètement parmi les citoyens ordinaires. Il ignore lui-même son statut.

## 3. Déroulement temporel
- Journée : 6 minutes par défaut, configurable de 5 à 7 minutes.
- Nuit : 1 minute par défaut, configurable de 30 secondes à 3 minutes.
- Annonces : 15 secondes par défaut.
- Introduction publique : 30 secondes par défaut.
- Révélation privée : minimum 10 secondes ; progression après confirmation de tous ou expiration du délai configurable.

## 4. Nuit
- Les joueurs vivants sont téléportés dans leurs chambres.
- Les portes sont verrouillées.
- Le vocal de proximité est désactivé.
- Le téléphone reste disponible.
- Première nuit uniquement : vote d'infection des terroristes.
- Fin de nuit : portes déverrouillées, sortie manuelle, reprise de la journée et du vocal de proximité.

## 5. Infection
Chronologie d'une infection créée au jour J :
- Jour J : infection.
- Début du jour J+1 : propagation vers le premier joueur vivant dans chaque direction de la chaîne circulaire.
- Début du jour J+2 : mort de la cible si l'infection actuelle n'a pas été traitée et si les anticorps ne la protègent pas.

L'infection votée pendant la première nuit compte comme une infection du jour 1 : propagation au début du jour 2, mort au début du jour 3.

Chaque infection reçue par propagation crée à son tour une propagation au début du jour suivant. Si deux propagations atteignent la même cible le même jour, une seule infection est créée.

Les joueurs morts sont sautés lors de la recherche des voisins. Les joueurs déconnectés mais vivants restent des cibles.

### Antidote
L'antidote empêche uniquement la mort due à l'infection actuelle. Il ne supprime pas les propagations déjà déclenchées et ne confère aucune immunité permanente.

### Anticorps
Le porteur ne meurt pas de son infection, mais la propagation continue à travers lui dans les deux directions. Aucun indice visuel, sonore ou informatif ne lui révèle son statut.

### Réinfection
Une nouvelle infection réinitialise le compte à rebours de mort du joueur. Les propagations antérieures restent actives.

Précision tranchée par Tim le 2026-12-09 (phase 4) : une infection reçue par un joueur dont l'infection actuelle est encore active (non traitée, mort non encore survenue) est ignorée. Sans cette précision, la propagation revenant vers le joueur d'origine réinitialiserait son compte à rebours indéfiniment et personne ne mourrait du virus. Un joueur traité par l'antidote peut, lui, être réinfecté, ce qui réinitialise son compte à rebours.

## 6. Éliminations
- Une élimination est centralisée côté serveur.
- Un joueur ne peut pas se viser lui-même avec une arme (terroriste comme Justicier).
- Un joueur éliminé ne peut pas être éliminé une seconde fois.
- Ses capacités et ressources de rôle sont désactivées.
- Ses propagations déjà déclenchées restent actives.
- Il devient spectateur.
- Le rôle est annoncé publiquement selon les règles, sauf le porteur qui est annoncé comme citoyen ordinaire.
- Aucun historique privé ou résultat d'enquête n'est transmis.

Les éliminations par balle sont annoncées à la fin de la journée. Les morts dues au virus sont annoncées au début de la journée.

Une victime de tir laisse un corps au sol : une entité affichant le skin du joueur mort. Le corps est retiré lors des annonces de fin de journée.

Aucun dégât vanilla n'est actif pendant la partie (chute, lave, noyade, faim, combat Minecraft). Seules les mécaniques du mod peuvent éliminer un joueur.

## 7. Victoires
La partie s'arrête dès la première victoire acquise, quelle qu'elle soit, à tout moment, y compris en pleine journée. Toutes les conditions sont évaluées au même instant : plusieurs victoires ne coexistent que si le même événement les déclenche. Aucune priorité artificielle ne doit annuler une victoire acquise.

Une victoire d'équipe compte aussi pour les membres morts de l'équipe.

- Terroristes : au moins un terroriste vivant et tous les autres joueurs morts, à l'exception du porteur d'anticorps.
- Citoyens (citoyens ordinaires, porteur, chercheurs et journaliste) : victoire immédiate lorsque le vaccin est terminé (voir `ROLES_SPECIFICATION.md` §3) ; victoire également lorsque les deux terroristes sont éliminés.
- Justicier : éliminer lui-même les deux terroristes et être vivant au moment où sa condition est évaluée (précision du 2026-12-09).
- Fanatique : être tué par le tir d'un autre joueur (terroriste ou Justicier) ; la partie s'arrête alors immédiatement. Mourir du virus ne valide pas son objectif.

Le match nul est exceptionnel et ne peut être déclaré que lorsque toutes les victoires encore possibles sont devenues impossibles.

## 8. Communication
- Vocal de proximité : 16 blocs par défaut en journée.
- Vocal désactivé pendant nuit, annonces et pause.
- Téléphone disponible tout le temps à partir de la première nuit (nuit, journée et annonces), sauf pendant une pause (décision du 2026-12-09).
- Appels individuels uniquement.
- Les spectateurs communiquent sur des canaux séparés.
- Aucun échange entre vivants et spectateurs.

Voir `VOICE_AND_COMMUNICATION.md`.

## 9. Fin de partie
- Écran final de 15 secondes.
- Révélation finale.
- Retour automatique au lobby.
- Téléportation au point de rassemblement.
- Nettoyage des inventaires, santé, faim, saturation, effets, XP et ressources.
- Suppression des données temporaires et communications.
- Aucune archive de partie après clôture.

## 10. Arbitrage des actions simultanées
- Les actions de joueurs sont traitées dans l'ordre de réception par le serveur : la première action validée s'applique.
- Une action visant une cible déjà morte est refusée sans consommer la ressource.
- Aux changements de phase, l'ordre est fixe : propagations, puis morts dues au virus, puis évaluation des victoires.

## 11. Points résolus le 2026-12-09
- Seringue sur cible non infectée : aucun effet, seringue consommée (voir `ROLES_SPECIFICATION.md`).
- Arbitrage des actions simultanées : §10.
- Mini-jeu scientifique : voir `ROLES_SPECIFICATION.md` §3.
- Vocal pendant une pause : coupé (voir `GAME_FLOW.md` §12).

## 12. Implémentation (phase 4)
Le moteur de règles (`com.virus.game.rules.RulesEngine`) applique les §5 à §7 et §10, sans dépendance à Minecraft :
- Vote d'infection pendant la nuit 1 uniquement, un vote modifiable par terroriste vivant, visible des deux terroristes. Résolution à la fin de la nuit : même cible ou un seul vote, cette cible ; deux cibles différentes, tirage entre les deux ; aucun vote, tirage parmi les vivants.
- Début de chaque jour, dans l'ordre : propagations des infections créées la veille, morts dues au virus (annoncées au début du jour), évaluation des victoires. Renouvellement de la balle du Justicier.
- Seringue, pistolet et revolver utilisables de jour uniquement. Une cible déjà morte est refusée sans consommer la ressource.
- Éliminations centralisées et idempotentes (`GameSession.eliminate`). Les éliminations par balle sont annoncées pendant les annonces de fin de journée.
- Une victoire met fin à la partie : annonce des vainqueurs, révélation finale (le porteur y apparaît), écran final de 15 s, puis retour au lobby.
- Le vaccin (phase 5) appellera `RulesEngine.vaccineCompleted()`.

Provisoire, en attendant les objets et interactions des phases 5 et 6 : commandes joueur `/virus vote <n>`, `/virus inject <n>` et `/virus shoot <n>`, sans contrôle de distance. Les corps des victimes de tir sont reportés à la phase 6.
