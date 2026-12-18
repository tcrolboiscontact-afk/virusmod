# DECISION_REGISTER.md

## Décisions confirmées
- Nom du projet : VIRUS Minecraft.
- Cible décidée : Minecraft Java 26.2, à vérifier.
- Fabric et Java 25.
- Projet Gradle unique, modulaire en interne.
- 8 à 12 joueurs, une session.
- Serveur autoritaire.
- Modes intégré, dédié local et dédié distant.
- SQLite facultative et mode mémoire.
- YAML pour configurations.
- Carte fixe construite manuellement.
- Lobby ouvert, démarrage manuel, READY informatif, configuration autorisée par l'hôte avant partie.
- Hôte joue et ne reçoit aucun accès privilégié aux secrets.
- Journée 6 min par défaut ; nuit 1 min ; annonces 15 s ; introduction 30 s.
- HUD minimaliste, téléphone plein écran, Minecraft UI prioritaire, animations légères, adaptatif, français V1.
- Simple Voice Chat obligatoire pour une partie complète.
- Messages privés conservés pendant la partie et supprimés à sa clôture.
- Pas d'archive de partie après clôture.
- Propagation non bloquée par antidote ni anticorps.

## Décisions confirmées le 2026-12-09 (Tim)
### Règles
- La partie s'arrête à la première victoire acquise, à tout moment ; plusieurs victoires ne coexistent que si le même événement les déclenche.
- Une victoire d'équipe compte aussi pour les membres morts.
- Le journaliste appartient à l'équipe des citoyens.
- Justicier qui vise un non-terroriste : la cible meurt et le Justicier se suicide.
- Fanatique : victoire s'il est tué par le tir d'un terroriste ou du Justicier ; la partie s'arrête immédiatement, même en pleine journée.
- Seringue sur cible non infectée : aucun effet, seringue consommée.
- Infection votée la nuit 1 = infection du jour 1 (propagation jour 2, mort jour 3).
- Une infection reçue par propagation se propage à son tour.
- Aucun vote terroriste : cible tirée parmi tous les joueurs.
- Actions simultanées : ordre de réception serveur ; action sur un mort refusée sans perte de ressource ; aux phases : propagations, morts, victoires.
- Aucun dégât vanilla pendant la partie.
- Victime de tir : corps au sol (skin du joueur), retiré aux annonces du soir.
### Laboratoire et vaccin
- Analyse : échantillon (seringue ADN) sur un ordinateur, puis mini-jeu de 3 à 5 s, rejouable tant que la journée dure.
- Prélèvement du jour 1 : chercheur tiré au sort.
- Déconnexion pendant une analyse : analyse annulée, échantillon gardé jusqu'au soir.
- Analyse positive : annonce publique « porteur trouvé » le soir même, sans nom.
- Le lendemain : porteur dans la cellule spéciale pendant qu'un chercheur réussit le mini-jeu de clonage = vaccin terminé = victoire immédiate des citoyens. Sinon retour à zéro.
### Partie, hôte et configuration
- Hôte : tout joueur OP ou avec la permission dédiée ; plusieurs possibles.
- Pause : hôte seul ; tout est gelé ; vocal, appels et messagerie coupés ; une pause pendant les annonces attend leur fin.
- Pas de sanction AFK automatique ; expulsion = déconnexion.
- Joueurs en surnombre : spectateurs.
- Simple Voice Chat absent : lancement bloqué, sauf option de test réservée au développement.
- Révélation : 60 s ; snapshots : écriture immédiate des changements critiques + horloge toutes les 30 s ; horloge gelée pendant un crash ; reprise automatique si aucun hôte après 60 s.
- Réglages hôte : jour 5–7 min, nuit 30 s–3 min, introduction, délai de révélation.
- Caméras : salle de moniteurs, usage libre en journée, vue en direct sans son, emplacements posés par le propriétaire de la carte.
- Téléphone actif à partir de la première nuit ; numéros publics.
- Mod requis côté client et serveur.

## Décisions techniques du 2026-12-09 (phase 1, Tim)
- Cible Minecraft maintenue à 26.2 malgré la sortie de 26.3 et 26.4.
- Versions figées : voir `docs/03-technical/COMPATIBILITY_MATRIX.md`.
- Parseur YAML : SnakeYAML Engine.
- Introduction publique : pas de borne haute pour l'instant (0 = passée).

## Décisions du 2026-12-09 (phase 2, Tim)
- Plus de 12 joueurs au lancement : les derniers arrivés dans le lobby deviennent spectateurs.
- Chambres attribuées au hasard.
- Aucune téléportation nommée obligatoire : seuls le point de rassemblement et les spawns de chambre le sont.
- Joueur arrivé après le verrouillage du lobby : spectateur.
- Option de test pour lancer à moins de 8 joueurs : conservée (désactivée par défaut).

## Décisions du 2026-12-09 (phase 3, Tim)
- Pendant la partie, les joueurs sont en mode aventure.
- Au lancement, tout le monde est téléporté au point de rassemblement pour la révélation et l'introduction.
- `/virus stop` (hôte) est conservé : fin sans vainqueur, nettoyage, retour au lobby.
- Un joueur qui se reconnecte la nuit est remis dans sa chambre.
- Partie de test à moins de 8 joueurs : rôles dans l'ordre terroriste, citoyen, chercheur, journaliste, justicier, terroriste, chercheur, citoyen.
- En fin de partie, tout le monde passe en mode aventure.

## Décisions du 2026-12-09 (phase 4, Tim)
- Réinfection d'un joueur dont l'infection est encore active : ignorée ; après un antidote, la réinfection est possible et réinitialise le compte à rebours.
- Victoire du Justicier : il doit avoir tué lui-même les deux terroristes, et être vivant.
- Tir sur soi-même : refusé, pour le terroriste comme pour le Justicier.

## Décisions du 2026-12-09 (phase 5, Tim)
- Test médical d'un joueur soigné par l'antidote : `NON INFECTÉ`.
- Distance d'utilisation d'un terminal, de prélèvement et de transmission de l'échantillon : 3 blocs.
- Durée de l'enquête du journaliste (et de l'analyse et du clonage avant les mini-jeux) : 4 s fixes.
- Pause ou fin de journée pendant une action en cours : action annulée, tentative conservée.
- Prélèvement : sur tout joueur vivant, chercheurs compris.

## Décisions du 2026-12-09 (phase 6, Tim)
- Heure virtuelle : jour de 08:00 à 20:00, annonces à 20:00, nuit de 20:00 à 08:00.
- Téléphone : utilisable tout le temps (nuit, journée, annonces) à partir de la première nuit, sauf pendant une pause. Remplace la lecture « nuit et annonces seulement » de `VOICE_AND_COMMUNICATION.md` §3 et `GAME_RULES.md` §8.
- Mini-jeux d'analyse et de clonage : 5 cibles en 5 s.
- Portée de tir : 32 blocs en ligne de vue.
- Le Justicier qui se suicide laisse aussi un corps.
- Touche du téléphone : P, modifiable dans les options.

## Décisions du 2026-12-09 (phase 7, Tim)
- Chat texte de Minecraft : bloqué pour les joueurs vivants pendant la partie (téléphone seulement) ; les spectateurs ont leur propre canal texte.
- Vocal des spectateurs : entre spectateurs uniquement, à portée de proximité (16 blocs par défaut).
- Quand le vocal de proximité est coupé (nuit), personne n'entend un joueur en appel, même à moins de 2 blocs.
- Longueur maximale d'un message de téléphone : 200 caractères.

## Décisions du 2026-12-10 (phase 8, Tim)
- Sauvegarde : un seul document d'état par partie (`game_session.state_snapshot`), écrit d'un bloc, à la place des tables détaillées proposées dans `DATABASE_SCHEMA.md` §3.
- RESTART_GAME : abandonne la sauvegarde et rouvre le lobby.
- Hôte connecté au redémarrage : on attend son choix, sans limite de temps ; la reprise automatique à 60 s ne s'applique que sans hôte connecté.
- Arrêt propre du serveur avec SQLite : la partie est conservée pour la reprise.
- À la reprise, la partie repart dans son état exact (en pause seulement si elle l'était).

## Décisions du 2026-12-10 (phase 9, Tim)
- Version : 1.0.0-rc.1 (version candidate).
- Publication : une release GitHub est créée seulement quand Tim pousse le tag `v<version>` ; pas de page Modrinth pour l'instant.
- Passage en V1 finale (1.0.0) : après une vraie partie à 8 joueurs et une à 12 joueurs sans bug bloquant.

## Demandes de Tim du 2026-12-18 (skins, pseudos, mobs, protection)
Demandé : skin aléatoire parmi 12 skins roleplay, pseudos masqués, aucun spawn de mobs, aucune destruction ni interaction avec blocs, armor stands, cadres, pots de fleurs et blocs interactifs, dans le lobby et pendant la partie. Détail : `GAMEPLAY_SYSTEMS.md` §18.

Tranché par Tim le 2026-12-18 :
- Skins distribués aléatoirement à chaque partie parmi la liste ; skin conservé toute la partie.
- Vrais pseudos visibles uniquement sur les téléphones : liste Tab anonymisée (nom du personnage) et aucun nom au-dessus des têtes.
- Mobs déjà présents dans le monde conservés (décor) ; seuls les nouveaux spawns sont empêchés.
- Exemption de la protection : joueurs en mode créatif et opérateurs.
- Portes et trappes utilisables ; tout le reste bloqué (portillons compris, sauf ceux déclarés comme portes de la carte).

Reste OPEN : les 12 skins réels ne sont pas encore fournis (12 emplacements provisoires dans `skins.yml` et le mod).

## Points restant à vérifier (TO_VERIFY, non bloquants pour la conception)
- API Simple Voice Chat et portée asymétrique 16/2 blocs : implémentées en phase 7 (réémission des paquets micro par le serveur) ; rendu à vérifier en partie réelle avec des clients Simple Voice Chat.
- Version exacte de `voicechat-api` compatible avec Simple Voice Chat 2.6.27+26.2 : compilée en CI, à confirmer en partie.
- Reprise après crash avec SQLite : implémentée en phase 8 et testée hors Minecraft ; à vérifier en partie réelle (arrêt brutal du serveur dédié pendant une journée).
