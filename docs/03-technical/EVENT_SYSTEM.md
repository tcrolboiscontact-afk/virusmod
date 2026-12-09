# EVENT_SYSTEM.md

**Version :** 1.0  
**Statut :** PROPOSED — VALIDATION REQUIRED

## 1. Objectif
Décrire les événements internes utilisés pour découpler les systèmes sans créer un bus opaque. Les événements sont internes au serveur ; ils ne constituent pas automatiquement des messages réseau.

## 2. Principes
- Appels directs pour les opérations qui exigent un résultat immédiat.
- Événements pour notifier plusieurs systèmes.
- Événements immuables autant que possible.
- Identifiant unique pour les événements critiques.
- Ordre de traitement défini pour les opérations qui modifient l'état.
- Aucun événement ne doit exposer de secret à un destinataire non autorisé.
- Les gestionnaires doivent être idempotents lorsqu'une répétition est possible.

## 3. Événements de session
- `GameSessionCreatedEvent`
- `GameStartedEvent`
- `GamePausedEvent`
- `GameResumedEvent`
- `GameFinishedEvent`
- `GameRecoveredEvent`

## 4. Événements de phase
- `GamePhaseChangedEvent`
- `DayStartedEvent`
- `DayEndedEvent`
- `NightStartedEvent`
- `NightEndedEvent`
- `AnnouncementStartedEvent`
- `AnnouncementEndedEvent`

## 5. Événements joueurs
- `PlayerJoinedLobbyEvent`
- `PlayerReadyChangedEvent`
- `PlayerConnectedEvent`
- `PlayerDisconnectedEvent`
- `PlayerReconnectedEvent`
- `PlayerEliminatedEvent`
- `PlayerBecameSpectatorEvent`

## 6. Événements d'infection
- `InfectionCreatedEvent`
- `InfectionTreatedEvent`
- `PropagationScheduledEvent`
- `PropagationResolvedEvent`
- `InfectionDeathDueEvent`
- `InfectionDeathPreventedEvent`

## 7. Événements de capacités
- `AbilityActivationRequestedEvent`
- `AbilityActivationValidatedEvent`
- `AbilityActivationRejectedEvent`
- `AbilityExecutedEvent`
- `AbilityResourceConsumedEvent`
- `AbilityResetEvent`

La demande client ne doit jamais être traitée comme une validation serveur.

## 8. Événements d'interaction et de laboratoire
- `WorldInteractionRequestedEvent`
- `WorldInteractionValidatedEvent`
- `WorldInteractionCancelledEvent`
- `TerminalUsedEvent`
- `DnaSampleCollectedEvent`
- `DnaSampleTransferredEvent`
- `DnaAnalysisCompletedEvent`
- `VaccineProgressChangedEvent`

## 9. Événements de communication
- `PhoneCallStartedEvent`
- `PhoneCallAcceptedEvent`
- `PhoneCallRejectedEvent`
- `PhoneCallEndedEvent`
- `PrivateMessageSentEvent`
- `PrivateMessageDeliveredEvent`
- `CommunicationPermissionChangedEvent`

Les événements ne doivent jamais transporter le contenu privé vers les logs ou les systèmes non autorisés.

## 10. Événements de victoire
- `VictoryConditionSatisfiedEvent`
- `PlayerVictoryAwardedEvent`
- `TeamVictoryAwardedEvent`
- `GameDrawDeclaredEvent`

## 11. Traitement des erreurs
Les gestionnaires doivent :
- Valider les préconditions.
- Éviter les effets partiels.
- Journaliser les erreurs techniques sans contenu privé.
- Permettre une reprise cohérente lorsque la persistance est activée.

## 12. Points à valider
Le mécanisme concret de dispatch, les garanties d'ordre et les politiques de retry seront définis dans l'architecture d'implémentation. Ne pas introduire de bus distribué externe pour ce projet sans besoin démontré.
