# UI_UX_SPECIFICATION.md

**Version :** 1.1  
**Statut :** CONSOLIDATED — FINAL REVIEW REQUIRED

## 1. Direction
Interface minimaliste, immersive, fluide et lisible. Priorité aux composants et conventions Minecraft ; interface custom uniquement si nécessaire.

## 2. Décisions utilisateur
- HUD minimaliste.
- Téléphone plein écran.
- Interfaces Minecraft en priorité, custom si nécessaire.
- Animations légères, priorité à la fluidité.
- Interfaces adaptatives, y compris ultrawide.
- Français uniquement en V1 ; architecture ne bloquant pas d'autres langues plus tard.

## 3. HUD
Informations permanentes limitées : jour, heure virtuelle, phase et progression temporelle discrète. Notifications, capacités, communications et objectifs apparaissent uniquement lorsqu'ils sont pertinents. Aucun secret ne doit être exposé.

## 4. Téléphone
Interface plein écran : contacts, messagerie, appels, historique, notifications et appels manqués. Ouverture et fermeture rapides. Appels individuels.

## 5. Interfaces de gameplay
Privilégier les écrans Minecraft natifs personnalisés. Utiliser des écrans custom pour téléphone, révélation, transitions, mini-jeux et écrans finaux lorsque cela améliore réellement l'ergonomie.

## 6. Animations
Transitions courtes, notifications, états de boutons et effets simples. Une animation ne retarde jamais une action serveur. Aucun effet décoratif coûteux.

## 7. Adaptation
Prendre en charge 1280×720, 1920×1080, 2560×1440, ultrawide et autres résolutions compatibles. Éviter les éléments coupés et préserver la hiérarchie visuelle.

## 8. Langue
Français pour toutes les interfaces, notifications, rôles, objectifs, erreurs et mini-jeux. Identifiants techniques en anglais.

## 9. Écrans principaux
- Lobby.
- Révélation privée du rôle.
- Introduction publique.
- HUD de journée.
- Interface de nuit.
- Téléphone.
- Terminaux.
- Laboratoires.
- Test médical.
- Moniteurs de caméras.
- Cellule de clonage.
- Annonces.
- Spectateur.
- Administration technique.
- Révélation finale.

## 10. Sécurité
L'interface n'est jamais une autorité. Les permissions et données affichées sont décidées côté serveur. Les écrans ne doivent pas contenir de secrets non destinés au joueur.

## 11. Implémentation (phase 6)
- Contrat réseau : `integration/fabric/network/VirusPayloads` (charges typées et bornées). Le client n'envoie que des intentions, que le moteur revalide.
- Téléphone : utilisable par les vivants à partir de la première nuit, de jour comme de nuit et pendant les annonces, sauf en pause.
- HUD : phase, heure virtuelle (jour de 08:00 à 20:00, annonces à 20:00, nuit de 20:00 à 08:00), pause, spectateur, barre de progression. Les clients sans le mod reçoivent la même information dans la barre d'action.
- Annonces publiques affichées 15 s en haut de l'écran ; notifications privées 8 s en bas à droite (et dans le chat).
- Écrans : révélation privée (bouton actif après le temps minimum de lecture), terminaux, vote d'infection de la nuit 1, mini-jeux, téléphone (contacts ; appels et messages en phase 7), révélation finale, administration (`/virus admin`, sans aucun rôle).
- Terminaux : clic droit sur le bloc d'un marqueur `TERMINAL`.
- Mini-jeux d'analyse et de clonage : cliquer 5 cibles en 5 s. Le serveur émet un jeton, refuse une réussite en moins d'1 s ou au-delà du temps imparti, puis revalide l'action (distance, échantillon, porteur dans la cellule).
- Objets de rôle (objets vanilla renommés, en attendant des ressources graphiques) : pistolet, revolver, seringue, fiole, échantillon. Ils reflètent les ressources du serveur et sont resynchronisés chaque seconde. Tir : clic droit sur un joueur, ou dans sa ligne de mire jusqu'à 32 blocs. Seringue et fiole : clic droit sur un joueur, ou accroupi pour soi-même. Échantillon : clic droit sur l'autre chercheur.
- Corps : un mannequin au skin du joueur tué par balle, couché, retiré aux annonces.
- Caméras : vue en direct depuis le marqueur `CAMERA` choisi, côté client ; le corps du joueur reste devant les moniteurs. S'accroupir ou s'éloigner d'un bloc arrête la vue, comme la fin de journée, une pause ou la mort. Limite : une caméra située hors de la distance d'affichage du joueur n'affiche pas les blocs.
