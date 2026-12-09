# VOICE_AND_COMMUNICATION.md

**Version :** 1.0  
**Statut :** CONSOLIDATED — FINAL REVIEW REQUIRED  
**Décisions intégrées :** 2026-12-09 (voir `docs/08-decisions/DECISION_REGISTER.md`)

## 1. Systèmes
- Vocal de proximité.
- Appels téléphoniques individuels.
- Messagerie privée.
- Communication spectateur.

Simple Voice Chat est l'infrastructure vocale obligatoire pour une partie complète. Ses capacités exactes doivent être vérifiées.

## 2. Vocal de proximité
- Portée par défaut : 16 blocs.
- Portée configurable.
- Atténuation progressive.
- Occlusion murale non obligatoire en V1.
- Activé en journée.
- Désactivé pendant nuit, révélation, introduction, annonces et pause.
- Réactivé au début de journée lorsque les portes des chambres sont déverrouillées.

## 3. Téléphone
Plein écran. Contacts, appels individuels, messages, historique, appels manqués et notifications. Les téléphones sont disponibles à partir de la première nuit, puis tout le temps (nuit, journée et annonces) ; ils sont coupés pendant une pause (décision de Tim du 2026-12-09). Les numéros des joueurs sont publics ; les contacts affichent numéro et pseudonyme.

## 4. Portée asymétrique pendant un appel
- Le participant entend les joueurs proches jusqu'à 16 blocs.
- Les autres entendent le participant jusqu'à 2 blocs.
- Les deux participants à l'appel s'entendent sans limite de distance.
- Les joueurs à moins de 2 blocs peuvent espionner la voix du participant.
Règle de gameplay confirmée ; faisabilité technique avec Simple Voice Chat `TO_VERIFY`.

## 5. Appels
Appels à deux participants uniquement. Sonnerie sans limite prédéfinie jusqu'à réponse, refus ou fin par l'appelant. Aucun répondeur. Bouton raccrocher toujours disponible aux deux participants.

Si destinataire occupé : refus automatique, appelant informé « Personne occupée », destinataire notifié de l'appelant. Tentative conservée.

Déconnexion ou crash : appel interrompu, canal détruit, aucune reprise automatique.

## 6. Messagerie
Messages privés avec expéditeur, destinataire, contenu et horodatage. Historique conservé durant toute la partie, y compris après reconnexion. Messages hors ligne livrés à la reconnexion. Notification bas droite avec aperçu, 8 secondes ; ne coupe pas un appel.

## 6 bis. Caméras
La vue par caméra ne transmet aucun son.

## 7. Spectateurs
Canaux vocaux et textuels séparés. Aucune communication entre vivants et spectateurs. Téléphone de gameplay inaccessible aux spectateurs.

## 8. Confidentialité
L'hôte ne peut consulter aucun message ni appel. Aucun contenu de message ou de voix dans les logs. Les données de communication sont supprimées à la fin de la partie.

## 9. Persistance
SQLite : messages, historiques, notifications, appels manqués et métadonnées nécessaires à livraison différée. Les appels actifs ne sont pas persistés. Mode mémoire : données disponibles tant que le processus fonctionne, perdues après arrêt/crash.

## 10. Vérifications techniques
Canaux indépendants, contrôle individuel émission/réception, portée asymétrique, atténuation, reconnexion, compatibilité des trois modes d'hébergement.
