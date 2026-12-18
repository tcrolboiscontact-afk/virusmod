# REAL_GAME_TEST_GUIDE.md

**Version :** 1.0 (pour VIRUS 1.0.0-rc.1)
**Statut :** PROPOSED — à affiner après la première vraie partie
**Objet :** préparer et mener les deux parties réelles qui conditionnent la V1 finale (une à 8 joueurs, une à 12, sans bug bloquant ; décision de Tim du 2026-12-10).

Ce guide suit le code de la version 1.0.0-rc.1. En cas d'écart avec ce qui se passe en jeu, c'est un bug à noter (§8), pas une règle à corriger à la volée.

---

## 1. Ce qu'il faut avoir

| Élément | Version | Où |
|---|---|---|
| Minecraft Java | 26.2 | launcher officiel, profil 26.2 |
| Fabric Loader | 0.20.1 | installateur Fabric (fabricmc.net) |
| Fabric API | 0.161.1+26.2 | Modrinth ou CurseForge |
| Simple Voice Chat | 2.6.27+26.2 (version Fabric) | Modrinth ou CurseForge |
| VIRUS | `virus-1.0.0-rc.1.jar` | GitHub, onglet *Actions*, dernier run vert du workflow `build`, artefact `virus-build` (pas encore de release : elle n'existera qu'au tag) |
| Java (serveur) | 25 | JDK 25 installé sur la machine du serveur |

Les **quatre mods** vont sur le serveur **et** sur chaque client. Un client sans VIRUS peut se connecter mais n'a ni écrans, ni téléphone, ni terminaux : à proscrire pour un test.

## 2. Installation

### 2.1 Serveur
1. Installer JDK 25 et vérifier avec `java -version`.
2. Lancer l'installateur Fabric, onglet *Server*, Minecraft 26.2, Loader 0.20.1, dans un dossier vide. Démarrer une première fois, accepter `eula.txt`.
3. Copier dans `mods/` : Fabric API, Simple Voice Chat, `virus-1.0.0-rc.1.jar`.
4. Démarrer le serveur. Vérifier dans la console : ligne de démarrage VIRUS, création de `config/virus/` (fichiers `server.yml`, `gameplay.yml`, `lobby.yml`, `communication.yml`, `persistence.yml`, dossier `maps/mansion/`) et de `virus/virus.db`.
5. Simple Voice Chat utilise un port **UDP** séparé (24454 par défaut, réglable dans `config/voicechat/voicechat-server.properties`). Pour un serveur distant ou avec des joueurs hors du réseau local, ouvrir ce port en UDP en plus du port Minecraft (TCP 25565).
6. Donner l'OP aux hôtes : `op <pseudo>` dans la console (les commandes hôte demandent l'OP niveau 2).
7. Vérifier `config/virus/server.yml` : `development.allow_launch_without_voice_chat` et `development.allow_launch_below_min_players` doivent rester à `false` pour une vraie partie. `persistence.yml` : `provider: SQLITE`.

### 2.2 Chaque client
1. Installateur Fabric, onglet *Client*, Minecraft 26.2, Loader 0.20.1. Un profil « fabric-loader-26.2 » apparaît dans le launcher.
2. Copier les trois mêmes jars (Fabric API, Simple Voice Chat, VIRUS) dans `.minecraft/mods/`.
3. Lancer le profil Fabric, vérifier dans *Mods* que VIRUS et Simple Voice Chat sont listés.
4. En jeu, ouvrir le menu Simple Voice Chat (touche **V** par défaut), choisir micro et casque, et le mode d'activation (appuyer pour parler ou activation vocale). Faire un essai à deux avant la partie.
5. Vérifier que la touche **P** (téléphone) n'est pas en conflit dans *Options > Commandes*, catégorie VIRUS.

### 2.3 Vérification rapide (hôte, avant d'inviter tout le monde)
- `/virus version` : affiche `VIRUS 1.0.0-rc.1 — Minecraft 26.2`.
- `/virus diag` : aucune ligne rouge. Simple Voice Chat doit être détecté, la persistance doit être SQLite.
- `/virus config validate` : « Configuration valide. »

## 3. Préparer la carte

La carte est construite à la main ; le mod ne fait que la décrire. Toutes les commandes ci-dessous sont réservées aux OP et modifient la configuration **en mémoire** : rien n'est écrit tant que `/virus map save` n'est pas lancé.

Identifiants : 1 à 32 caractères parmi `a-z`, `0-9`, `_`, uniques sur toute la carte.

### 3.1 Ordre conseillé
1. **Point de rassemblement** (fin de partie et retour au lobby) : se placer dessus, `/virus map setgathering`.
2. **Zones** (facultatif, évite un avertissement) : `/virus area create etage 0 70 0 60 80 40`.
3. **Chambres**, une par joueur, donc **12 pour la partie à 12** (8 suffisent pour celle à 8, avec un avertissement) :
   - `/virus room create chambre_1 <x1 y1 z1> <x2 y2 z2> bedroom` (les deux coins opposés, la porte incluse dans le volume) ;
   - debout au milieu de la chambre, regard vers la porte : `/virus room edit chambre_1 spawn` ;
   - facultatif : `/virus room edit chambre_1 area etage`, `/virus room edit chambre_1 name Chambre 1`.
4. **Portes de chambre** : chaque chambre doit avoir une porte, trappe ou portillon vanilla, sinon le lancement est bloqué.
   - En visant le bloc de la porte : `/virus marker create DOOR chambre_1_porte --target`.
   - La porte est rattachée automatiquement à la plus petite pièce qui la contient. Si elle est hors des limites de la chambre : `/virus marker edit chambre_1_porte room chambre_1`.
   - Les portes de mods, la redstone et les blocs décoratifs ne sont pas gérés en V1.
5. **Pièces de jeu** contenant les terminaux, au minimum la cellule de clonage, car le porteur doit se trouver **dans la pièce** du terminal `CLONING_CELL` : `/virus room create cellule <de> <à>`.
6. **Terminaux** : viser le bloc qui sert d'ordinateur (à moins de 20 blocs) puis
   - `/virus marker create TERMINAL labo_1 LAB --target` (**obligatoire**, plusieurs conseillés, répartis sur la carte) ;
   - `/virus marker create TERMINAL clonage CLONING_CELL --target` (**obligatoire**, dans la pièce `cellule`) ;
   - `/virus marker create TERMINAL borne_1 MEDICAL --target` (citoyens ordinaires) ;
   - `/virus marker create TERMINAL presse JOURNALIST --target` (journaliste) ;
   - `/virus marker create TERMINAL moniteurs CAMERA_MONITOR --target` (salle des caméras).
   Un terminal s'ouvre par clic droit sur un bloc situé à moins de 1,5 bloc du marqueur ; avec `--target`, c'est le bloc visé. Les actions demandent ensuite d'être à moins de 3 blocs du terminal.
7. **Caméras** : se placer exactement au point de vue voulu, regarder dans la direction filmée, `/virus marker create CAMERA cam_hall`. La position **et** l'orientation du joueur sont enregistrées. Les emplacements sont à ton choix (point ouvert dans `TODO.md`).
8. **Vérifier** : `/virus map debug all` (contours des pièces, marqueurs, portes en particules), `/virus marker list`, `/virus map tp chambre_3` pour tester un spawn, `/virus map debug off`.
9. **Valider puis sauvegarder** : `/virus map validate` jusqu'à n'avoir plus aucune erreur, puis `/virus map save` (l'ancien état est copié dans `maps/mansion/backups/`).

### 3.2 Erreurs de validation fréquentes
| Message | Correction |
|---|---|
| point de rassemblement non configuré | `/virus map setgathering` |
| chambres insuffisantes | créer des chambres avec `bedroom` (8 minimum, 12 pour la partie à 12) |
| spawn de chambre manquant | `/virus room edit <chambre> spawn` |
| chambre sans porte contrôlable | poser un marqueur `DOOR` sur une porte vanilla et le rattacher à la chambre |
| terminal LAB / CLONING_CELL obligatoire absent | poser le terminal |
| avertissement « caméras sans moniteur » | poser un `CAMERA_MONITOR` |

Les avertissements (pièce sans zone, chevauchements, terminal facultatif absent) ne bloquent pas, mais pour la vraie partie tous les terminaux et au moins une caméra doivent être posés, sinon une partie des tests n'est pas faisable.

## 4. Lancer une partie

1. Les joueurs se connectent : ils entrent automatiquement dans le lobby.
2. Chacun tape `/virus ready` (informatif ; `/virus ready off` pour l'annuler). `/virus lobby` affiche la liste.
3. L'hôte tape `/virus lobby check` : il doit répondre « Prêt au lancement. »
4. L'hôte tape `/virus start`. Le lobby est verrouillé ; au-delà de 12, les derniers arrivés deviennent spectateurs ; tout arrivant ultérieur devient spectateur.
5. Pendant la partie, l'hôte suit l'état avec `/virus game` (phase, jour, temps restant, connexions, **jamais les rôles**) ou l'écran `/virus admin`.
6. Commandes hôte utiles : `/virus skip` (passer l'introduction), `/virus pause` / `/virus resume`, `/virus stop` (fin sans vainqueur).

**Conseil** : l'hôte qui teste devrait idéalement ne pas jouer, ou accepter de voir les messages de la console. Les rôles ne s'affichent nulle part pour l'hôte, mais il est plus facile de noter les bugs sans avoir à jouer.

Durées par défaut : jour 6 min, nuit 1 min, annonces 15 s, introduction 30 s, révélation 10 s minimum et 60 s maximum. Une partie dure facilement 30 à 60 minutes ; prévoir large.

## 5. Ce que chaque joueur doit savoir (à lire avant la partie)

- **Téléphone** : touche **P**, utilisable tout le temps dès la première nuit, sauf pendant une pause. Appels individuels et messages (200 caractères maximum). Le chat Minecraft est bloqué pour les vivants.
- **Vocal de proximité** : 16 blocs, actif seulement en journée. Coupé la nuit, pendant les annonces et la pause.
- **Objets de rôle** (objets vanilla renommés pour l'instant) : *Pistolet* (armure de cheval en fer) et *Revolver* (armure de cheval en or) : clic droit en visant un joueur, portée 32 blocs, ligne de vue dégagée ; *Seringue (antidote)* (bâton de breeze) et *Fiole de prélèvement* (éclat de prismarine) : clic droit sur un joueur, ou accroupi + clic droit pour soi ; *Échantillon d'ADN* (éclat d'améthyste) : clic droit sur l'autre chercheur pour le lui donner.
- **Terminaux** : clic droit sur l'ordinateur ; écran de choix puis mini-jeu (cliquer sur les cibles) pour l'analyse et le clonage.
- **Caméras** : clic droit sur les moniteurs en journée, choisir une caméra ; **s'accroupir** ou bouger pour quitter la vue.
- Aucun dégât Minecraft : seules les mécaniques du jeu tuent. Un mort devient spectateur et ne parle qu'aux autres spectateurs.

## 6. Liste de contrôle — partie à 8 joueurs

Composition attendue : 2 terroristes, 2 citoyens ordinaires (dont le porteur), 2 chercheurs, 1 journaliste, 1 Justicier, pas de Fanatique.

Cocher ✔ (conforme), ✘ (bug, à noter au §8) ou — (pas pu tester). Les points marqués 🎯 ne peuvent être validés qu'en vraie partie (§9).

### 6.0 Lobby : skins, pseudos, mobs, protection (2026-12-18)
- [ ] Chaque joueur a un skin roleplay différent (vu par les autres, en F5 et dans la liste Tab) ; aucune cape.
- [ ] La liste Tab affiche les noms des personnages, jamais les vrais pseudos ; les téléphones affichent les vrais pseudos.
- [ ] Aucun pseudo au-dessus des têtes, même à travers un mur.
- [ ] Aucun animal ni monstre n'apparaît pendant toute la session (règle `spawn_mobs` à false : `/gamerule spawn_mobs`).
- [ ] Joueur ni créatif ni opérateur : impossible de casser/poser un bloc, d'ouvrir un coffre, d'appuyer sur un bouton, de vider un pot de fleurs, de tourner ou casser un cadre, de toucher un armor stand.
- [ ] Les portes et trappes s'ouvrent pour circuler, pas les portillons ; les terminaux s'ouvrent pendant la partie.
- [ ] Au lancement, les skins sont redistribués, puis ne changent plus (reconnexion comprise) ; le corps d'une victime porte son skin roleplay.

### 6.1 Lancement et révélation
- [ ] `/virus lobby check` puis `/virus start` sans erreur.
- [ ] Chaque joueur voit un écran de révélation avec son rôle, son numéro et seulement ce qu'il a le droit de savoir (les terroristes se voient entre eux, les chercheurs aussi ; le porteur ne sait pas qu'il l'est).
- [ ] Le bouton « J'ai lu mon rôle » reste grisé 10 s puis s'active.
- [ ] L'introduction démarre quand tous ont confirmé, ou après 60 s.
- [ ] `/virus skip` passe l'introduction.
- [ ] Le téléphone est indisponible pendant révélation et introduction.
- [ ] Après la partie, comparer la révélation finale avec ce que chacun a vu : composition correcte.

### 6.2 Nuit
- [ ] 🎯 Tous les vivants connectés sont téléportés dans leur chambre, chacun dans une chambre différente.
- [ ] 🎯 Les portes de chambre sont fermées et ne s'ouvrent pas au clic.
- [ ] 🎯 Le vocal de proximité est coupé (deux joueurs dans des chambres voisines ne s'entendent pas).
- [ ] Le téléphone fonctionne (appel et message).
- [ ] Nuit 1 : les deux terroristes reçoivent l'écran de vote, voient le choix de l'autre en direct, peuvent changer leur vote.
- [ ] Fin de nuit : les portes se déverrouillent, personne n'est téléporté dehors (sortie manuelle).
- [ ] Les nuits suivantes, pas de nouvel écran de vote.

### 6.3 Journée
- [ ] HUD : jour, phase, heure virtuelle et barre de progression cohérents avec `/virus game`.
- [ ] 🎯 Vocal de proximité actif ; on n'entend plus au-delà d'environ 16 blocs.
- [ ] Le chat Minecraft est refusé aux vivants avec le message « utilisez le téléphone (touche P) ».
- [ ] Aucun dégât vanilla (chute, lave, noyade, faim).

### 6.4 Annonces (fin de journée)
- [ ] Vocal coupé pendant 15 s, téléphone toujours disponible.
- [ ] Les éliminations par balle de la journée sont annoncées avec leur rôle (le porteur apparaît comme citoyen ordinaire).
- [ ] Les corps des victimes de tir disparaissent.
- [ ] Si une analyse a été positive : annonce « Le porteur d'anticorps a été trouvé. », sans nom.
- [ ] Début du jour suivant : morts du virus annoncées, au bon jour (infection du vote = propagation au début du jour 2, mort au début du jour 3 si non traitée).

### 6.5 Rôles
- [ ] **Terroristes** : pistolet et seringue présents dans l'inventaire de jour ; tir 🎯 réussi en visant à moins de 32 blocs ; tir refusé sur soi ; tir à travers un mur refusé ; balle non consommée si refus ; la seringue ne marche qu'en journée.
- [ ] 🎯 **Corps** : la victime d'un tir laisse un corps avec son skin.
- [ ] **Justicier** : revolver présent chaque jour ; tir sur un terroriste = terroriste mort ; tir sur un non-terroriste = la cible et le Justicier meurent.
- [ ] **Citoyen ordinaire** : borne médicale une seule fois par partie, de jour, à moins de 3 blocs ; résultat privé INFECTÉ / NON INFECTÉ.
- [ ] **Journaliste** : terminal presse, une enquête par jour sur un vivant ; rester 4 s à proximité ; s'éloigner annule et la tentative reste disponible ; résultat dans l'historique (`/virus notes` en secours).
- [ ] **Chercheurs** : un seul a la fiole le jour 1 ; prélèvement à moins de 3 blocs ; transmission de l'échantillon à l'autre chercheur ; analyse au labo avec mini-jeu ; mini-jeu raté rejouable ; les deux chercheurs reçoivent le résultat ; les rôles s'inversent le lendemain ; l'échantillon disparaît en fin de journée.
- [ ] **Vaccin** (si le porteur est trouvé) : le lendemain, porteur dans la cellule + chercheur au terminal de clonage + mini-jeu réussi = victoire immédiate des citoyens. Sans clonage ce jour-là, progression remise à zéro.

### 6.6 Caméras et téléphone
- [ ] 🎯 Moniteurs : liste des caméras, vue en direct depuis chaque point, sans son.
- [ ] S'accroupir ou s'éloigner quitte la vue ; la nuit, les annonces et la pause coupent les caméras.
- [ ] Un mort ou un spectateur ne peut pas les utiliser.
- [ ] 🎯 Téléphone : appel individuel (sonnerie, décrocher, refuser, raccrocher), voix audible des deux côtés même loin l'un de l'autre, aucun tiers n'entend.
- [ ] Message reçu avec notification ; un message envoyé à un joueur déconnecté lui arrive à la reconnexion.
- [ ] Un mort disparaît des contacts.

### 6.7 Spectateurs et morts
- [ ] Un mort passe spectateur ; 🎯 il entend et parle aux autres spectateurs, jamais aux vivants.
- [ ] Le chat des spectateurs n'est visible que des spectateurs.

### 6.8 Pause, déconnexion, reconnexion
- [ ] `/virus pause` : horloge gelée, actions refusées, vocal et téléphone coupés, appel en cours interrompu. `/virus resume` reprend avec le même temps restant.
- [ ] 🎯 Déplacements gelés pendant la pause : un joueur vivant qui essaie de marcher, sauter ou tomber est ramené à sa position (il peut encore tourner la tête). Les spectateurs bougent librement. À la reprise, tout le monde repart d'où il était. Noter si l'effet « élastique » est trop visible.
- [ ] Pause demandée pendant les annonces : prend effet à leur fin.
- [ ] Un joueur qui quitte puis revient retrouve rôle, numéro, chambre et objets ; la nuit, il revient dans sa chambre.
- [ ] Un joueur tué hors ligne revient spectateur.

### 6.9 Sauvegarde et reprise (à faire en milieu de partie, de jour, après au moins une action de rôle)
- [ ] **Arrêt propre** : `stop` dans la console. Redémarrer. Un hôte connecté voit « Partie sauvegardée trouvée » ; `/virus recovery resume` ; chacun se reconnecte et retrouve sa place, avec le temps restant de la phase.
- [ ] 🎯 **Vrai crash** : tuer le processus Java du serveur (Gestionnaire des tâches sous Windows, `kill -9` sous Linux), sans `stop`. Redémarrer et reprendre comme ci-dessus. Vérifier que les dernières actions (tir, vote, message) n'ont pas été perdues ; au pire, l'horloge recule de 30 s.
- [ ] Reprise automatique : redémarrer sans hôte connecté, attendre 60 s ; la partie reprend seule.
- [ ] `/virus recovery restart` : la sauvegarde est abandonnée et le lobby rouvert.
- [ ] Pendant l'attente de reprise, `/virus start` est refusé.

### 6.10 Fin de partie
- [ ] La partie s'arrête à la première victoire, même en pleine journée.
- [ ] Révélation finale complète (le porteur y apparaît), écran final de 15 s.
- [ ] Retour au point de rassemblement, inventaires vidés, santé et effets remis à zéro, tout le monde en mode aventure, lobby rouvert.
- [ ] `/virus recovery` répond « Aucune partie sauvegardée en attente. »

## 7. Liste de contrôle — partie à 12 joueurs

Refaire toute la liste du §6, en plus de ce qui suit. Composition attendue : 2 terroristes, 5 citoyens ordinaires (dont le porteur), 2 chercheurs, 1 journaliste, 1 Justicier, **1 Fanatique**.

- [ ] 12 chambres, 12 portes verrouillées la nuit, aucune chambre partagée.
- [ ] 13ᵉ joueur présent au lancement (si possible) : il devient spectateur avec le message « La partie est complète ».
- [ ] **Fanatique** : tué par un terroriste ou par le Justicier = victoire du Fanatique et fin immédiate. Mort du virus = pas de victoire.
- [ ] Propagation de l'infection sur un cercle de 12 : elle saute les morts et touche les déconnectés vivants.
- [ ] 🎯 Performance : pas de lag notable à 12 (TPS, ouverture des écrans, mini-jeux), notamment au passage à la nuit (12 téléportations et portes d'un coup).
- [ ] 🎯 Vocal à 12 : groupes de discussion qui se forment et se séparent correctement en journée, coupure nette à la nuit.
- [ ] 🎯 Plusieurs appels téléphoniques simultanés sans mélange des voix.

## 8. Noter les bugs

### 8.1 Pendant la partie
Un seul preneur de notes (idéalement l'hôte qui ne joue pas). Pour chaque problème, noter tout de suite l'heure réelle et la sortie de `/virus game` (phase, jour). Ne **jamais** demander les rôles à voix haute pendant la partie : les détails de rôle se notent après la révélation finale.

Si un bug empêche de continuer : `/virus pause`, noter, puis `/virus resume` ou `/virus stop`.

### 8.2 Après la partie
Ouvrir une *issue* GitHub sur le dépôt `virusmod` par bug, avec ce modèle :

```text
Titre : [8 joueurs] Le pistolet ne tire pas à travers une vitre

Gravité : BLOQUANT | GÊNANT | MINEUR
Partie : 8 ou 12 joueurs, date, heure réelle
Moment : phase et jour (sortie de /virus game)
Rôles concernés : (rempli après la révélation finale)
Étapes : 1. … 2. … 3. …
Attendu : …
Observé : …
Reproductible : oui / non / pas essayé
Pièces jointes : capture (F2), extrait de logs/latest.log du serveur et du client concerné, sortie de /virus diag
```

- **BLOQUANT** : la partie ne peut pas continuer ou une règle est fausse (mauvaise victoire, mort injustifiée, secret révélé, crash, perte de sauvegarde). Un seul bloquant empêche la V1 finale.
- **GÊNANT** : contournable, mais gâche l'expérience (écran mal placé, son coupé trop tard).
- **MINEUR** : cosmétique (texte, couleur, faute).

Les journaux sont dans `logs/latest.log` (serveur) et `.minecraft/logs/latest.log` (client). Les copier **avant** de relancer le jeu, sinon ils sont écrasés. En cas de crash, joindre aussi le fichier `crash-reports/` le plus récent.

### 8.3 Critère de sortie
V1 finale (tag `v1.0.0`) quand une partie à 8 **et** une partie à 12 se sont terminées sans bug bloquant. Les gênants et mineurs peuvent passer en V1.1.

## 9. Ce que seule une vraie partie peut valider

Les tests automatisés (200 parties simulées, sécurité, performance) couvrent toutes les règles du moteur. La CI vérifie en plus qu'un serveur dédié démarre avec le mod. Restent hors de portée des tests automatiques :

1. **Vocal Simple Voice Chat** : portée réelle de 16 blocs, coupure la nuit, pendant les annonces et en pause, canal séparé des spectateurs, voix des appels téléphoniques, plusieurs appels en même temps.
2. **Rendu des écrans** côté client : révélation, téléphone, terminaux, mini-jeux, HUD, administration, à différentes résolutions et tailles d'interface.
3. **Caméras** : vue en direct depuis le point posé, sortie de la vue, pas d'image figée.
4. **Visée** : pistolet et revolver à 32 blocs, refus derrière un mur ou une vitre, à plusieurs joueurs serrés.
5. **Portes de ta carte** : verrouillage réel de chaque porte, trappe ou portillon, y compris les doubles portes.
6. **Distances de 3 blocs** des terminaux et du prélèvement sur la carte réelle (trop court ou trop long ?).
7. **Corps** : skin correct, position, disparition aux annonces.
8. **Vrai crash** du serveur et reprise avec SQLite sous Windows (pilote natif), reconnexion de tous les joueurs.
9. **Charge à 12 clients réels**, avec la latence réseau, notamment sur les mini-jeux chronométrés.
10. **Ressenti des durées** (jour 6 min, nuit 1 min) et lisibilité des annonces.
