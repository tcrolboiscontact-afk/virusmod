# ROLES_SPECIFICATION.md

**Version :** 1.1 consolidée  
**Statut :** CONSOLIDATED — FINAL REVIEW REQUIRED  
**Décisions intégrées :** 2026-12-09 (voir `docs/08-decisions/DECISION_REGISTER.md`)

## 1. Répartition
Voir le tableau de composition dans `GAME_RULES.md`. Le Fanatique est absent en configuration 8 joueurs.

## 2. Terroristes
- Deux terroristes se connaissent mutuellement.
- Une seule infection collective par partie, pendant la première nuit.
- Chaque terroriste dispose d'un pistolet (une balle) et d'une seringue (une utilisation).
- Chaque terroriste sélectionne une cible ; il voit le choix courant de l'autre et peut modifier son choix jusqu'à la fin de nuit.
- Même cible : elle est infectée. Cibles différentes : tirage aléatoire entre les deux. Un seul vote : choix reçu. Aucun vote : cible tirée au hasard parmi tous les joueurs.
- Cibles possibles : tout joueur, y compris partenaire ou soi-même.
- Pistolet : utilisable en journée sur tout joueur ; animation, impossible de manquer ; élimination immédiate. Balle consommée uniquement si tir exécuté.
- Seringue : utilisable en journée sur soi-même ou autrui, infecté ou non. Sur une cible infectée, empêche uniquement la mort due à l'infection actuelle ; propagation continue.
- Sur une cible non infectée : aucun effet ; la seringue est consommée.
- Victoire : au moins un terroriste vivant et tous les autres joueurs morts, sauf le porteur d'anticorps.
- À l'élimination : rôle révélé, ressources restantes perdues, aucune transmission.

## 3. Chercheurs
- Deux chercheurs, équipe citoyens, se connaissent.
- Ils ne connaissent pas le porteur d'anticorps.
- Un prélèvement et une analyse maximum par journée.
- Les responsabilités prélèvement/analyse alternent quotidiennement. Le jour 1, le chercheur chargé du prélèvement est tiré au sort.
- Le prélèvement utilise une fiole et cible un joueur.
- L'échantillon peut être transmis entre chercheurs et doit être analysé le même jour.
- Les deux chercheurs reçoivent le résultat : présence ou absence d'anticorps.
- Plusieurs postes de laboratoire sont répartis sur la carte.
- Si un chercheur est éliminé, le survivant peut réaliser seul prélèvement et analyse, dans les limites quotidiennes.
- Si les deux chercheurs sont éliminés, le vaccin devient impossible et la progression est perdue.
- Analyse : l'échantillon (seringue ADN) est utilisé sur un ordinateur de laboratoire, puis un mini-jeu de 3 à 5 secondes (cliquer sur des éléments à l'écran) valide l'analyse. Un mini-jeu raté peut être rejoué tant que la journée dure.
- Si un chercheur se déconnecte pendant une analyse, elle est annulée ; l'échantillon et la tentative sont conservés jusqu'à la fin de la journée.

### Vaccin
1. Lorsqu'une analyse révèle la présence d'anticorps, une annonce publique a lieu aux annonces du soir : « le porteur d'anticorps a été trouvé ». Le nom du porteur n'est pas annoncé ; seuls les chercheurs le connaissent.
2. Le lendemain, les chercheurs doivent amener le porteur dans la cellule spéciale pour cloner son ADN. Le porteur doit se trouver dans la cellule pendant qu'un chercheur réussit le mini-jeu de clonage.
3. Réussite : le vaccin est terminé et les citoyens gagnent immédiatement.
4. Si le clonage n'a pas lieu ce jour-là, la progression revient à zéro : une nouvelle analyse positive est nécessaire.

## 4. Journaliste
- Un journaliste, ne connaît que sa propre identité.
- Une investigation par journée, sur un joueur vivant uniquement.
- Utilise un terminal ; sélectionne une cible dans une interface privée.
- Analyse différée de 3 à 5 secondes ; doit rester à proximité.
- Si interrompue, l'analyse est annulée et la tentative reste disponible.
- Appartient à l'équipe des citoyens et gagne avec elle.
- Résultat privé, conservé dans son historique personnel.
- Découvre le rôle, sauf que le citoyen ordinaire n'est pas distingué selon son statut d'anticorps.
- À l'élimination : rôle révélé, historique supprimé, capacité perdue et non transférée.

## 5. Justicier
- Un Justicier neutre, identité secrète.
- Une balle par journée, renouvelée au début de chaque journée.
- Peut tirer sur tout joueur vivant.
- Tir animé et impossible à manquer.
- Si cible terroriste : terroriste éliminé définitivement.
- Si cible citoyenne ou autre rôle non terroriste : la cible meurt et le Justicier se suicide.
- Victoire uniquement s'il élimine les deux terroristes et reste vivant selon la condition de victoire.
- Pas de pièces ni de récompenses.
- À l'élimination : objectif perdu si les deux terroristes n'ont pas été éliminés ; balle perdue, pas de transmission, rôle révélé.

## 6. Fanatique
- Un Fanatique neutre pour les configurations 9 à 12.
- Doit être tué par un autre joueur pour gagner son objectif.
- Mort par virus, suicide ou accident : défaite.
- Tué par le tir d'un terroriste ou du Justicier : victoire individuelle, et la partie s'arrête immédiatement.
- Sa victoire ne coexiste avec une autre que si le même tir la déclenche (par exemple le dernier joueur non terroriste tué par un terroriste).
- Si citoyens gagnent par vaccin et Fanatique vivant : Fanatique perd.
- À l'élimination : rôle révélé.

## 7. Citoyen ordinaire et porteur
- Citoyen ordinaire : connaît uniquement sa propre identité.
- Une utilisation par partie d'une borne médicale, résultat privé `INFECTED` ou `NOT_INFECTED`.
- Le porteur est sélectionné secrètement parmi les citoyens ordinaires et ignore son statut.
- Il ne meurt pas de son infection, mais la propagation continue dans les deux directions.
- Aucun effet visuel, sonore ou notification spéciale.
- À sa mort, il est révélé comme citoyen ordinaire ; son statut d'anticorps et son historique d'infection restent secrets.

## 8. Confidentialité à l'élimination
Les résultats d'enquête, analyses, historiques privés et informations personnelles ne sont pas transmis à d'autres joueurs. Les capacités sont désactivées et les ressources perdues.

## 9. Implémentation (phase 5)
Les mécaniques des citoyens ordinaires, chercheurs et journaliste sont dans `com.virus.game.roles.RoleActions` ; celles des terroristes, du Justicier et du Fanatique dans `RulesEngine` (phase 4). Le serveur valide rôle, vie, phase, limites quotidiennes et distance.
- Borne médicale : citoyens ordinaires (porteur compris), une fois par partie, en journée, à moins de 3 blocs d'un terminal `MEDICAL`. Résultat privé : `INFECTÉ` si le joueur porte une infection actuelle non traitée par l'antidote (le porteur infecté apparaît donc infecté), sinon `NON INFECTÉ`.
- Journaliste : en journée, à un terminal `JOURNALIST`, une enquête par jour sur un vivant. L'enquête dure 4 s ; s'éloigner, se déconnecter, une pause, la fin de journée ou la mort de la cible l'annulent et la tentative reste disponible. Le résultat donne le rôle public (le porteur apparaît en citoyen ordinaire) et s'ajoute à l'historique privé, supprimé à l'élimination.
- Chercheurs : le chercheur chargé du prélèvement le jour 1 est tiré au sort, puis les rôles alternent. Prélèvement sur un vivant à moins de 3 blocs (ou sur soi), un par jour ; transmission à l'autre chercheur à moins de 3 blocs ; analyse par le chercheur du jour à un terminal `LAB`, une par jour, 4 s. Les deux chercheurs vivants reçoivent le résultat. L'échantillon expire en fin de journée et disparaît si son détenteur est éliminé. Le survivant fait tout seul.
- Vaccin : une analyse positive déclenche l'annonce publique « Le porteur d'anticorps a été trouvé. » aux annonces du soir. Le lendemain seulement, un chercheur au terminal `CLONING_CELL` lance le clonage (4 s) pendant que le porteur se trouve dans la pièce de ce terminal ; la réussite donne la victoire immédiate aux citoyens. Sinon, la progression est perdue au début du jour suivant.

Provisoire jusqu'à la phase 6 : les mini-jeux sont remplacés par une attente de 4 s près du terminal, et les actions passent par les commandes joueur `/virus medical`, `/virus investigate <n>`, `/virus notes`, `/virus sample <n>`, `/virus sample give`, `/virus analyze` et `/virus clone`. Les caméras sont traitées avec les interfaces (phase 6).
