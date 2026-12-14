# NGoma — Android (Flutter + TModeler)

Projet de départ Foundation. UI = chat NGoma complet (auth, splash, inbox, conversation, etc.), charte rouge.

## Lancer
```
flutter pub get
flutter run
```
Build vérifié : `flutter build apk --debug`.

## Écrans (de quoi réaliser le Module 1 SI)
Barre d'onglets en bas : **Messages**, **Vidéos**, **Personnes**, **Profil**.
1. **Gestion des utilisateurs** : inscription / connexion, **Personnes** (liste, recherche, profil d'une personne, écrire un message), **Profil** (modifier son nom et sa description, voir ses vidéos, se déconnecter, supprimer son compte).
2. **Conversations et messages** : la messagerie complète déjà présente (inbox, conversation, envoi, réponse, modification, suppression, réactions).
3. **Publications vidéo et interactions**, façon TikTok : **Vidéos** (fil à défilement vertical, affichage de la photo ou lecture de la vidéo publiée), publier (photo ou vidéo de la galerie, facultatives, + légende ; une légende seule est acceptée), modifier la légende, supprimer, j'aime, commentaires et réponses (aimer, modifier, supprimer les siens), publications des autres, onglet « Mes vidéos ».

Code des nouveaux écrans : `lib/features/social/` ; modèles et ponts : `lib/core/platform/social/` (`UsersBridge`, `VideoBridge` et leurs mocks).

## Mocks (niveau ui-bridge-TModeler)
Sur Android, les trois modules passent par TModeler. Les mocks ne servent plus que
de repli sur les autres plateformes (macOS, web, tests) :
- Compte : `lib/core/platform/account/account_bridge_mock.dart`.
- Messagerie : `lib/core/platform/messaging/messaging_bridge_mock.dart`.
- Utilisateurs et vidéos : `lib/core/platform/social/social_bridge_mock.dart`.

Les providers choisissent l'implémentation native sur Android :
`accountBridgeProvider`, `messagingBridgeProvider`, `usersBridgeProvider` /
`videoBridgeProvider`.

### Conception du SI

Le document `docs/CONCEPTION-SI.md` décrit les entités, leurs champs, les relations,
les règles métier, le découpage en modules et le contrat des canaux.

### CRUD par module

| Module | Créer | Lire | Modifier | Supprimer |
| --- | --- | --- | --- | --- |
| 1. Utilisateurs | inscription (`register`), connexion (`login`) | Personnes, Profil, session restaurée | nom, bio, champs du compte | suppression du compte (profil + médias + contenus) |
| 2. Messagerie | conversation directe, message, réaction, brouillon | inbox, messages, non-lus | message (auteur seul), drapeaux de conversation | message pour moi / pour tous (auteur seul) |
| 3. Vidéos | publication (légende et/ou média) | fil, « Mes vidéos » | légende (auteur seul), likes | publication (auteur seul) et ses commentaires/likes |

Le compte local est l'utilisateur `appId = 1` (même identité que la messagerie et
le social). Le mot de passe n'est jamais stocké en clair : `NgomaUser.passwordHash`
/ `passwordSalt` gardent un SHA-256 salé. Le drapeau de session est conservé dans
`SharedPreferences` (`ngoma_account`), la ligne elle-même reste dans TModeler.

Les écrans ne changent pas : votre travail est de **concevoir vos modèles TModeler** (utilisateur, conversation, message, publication, commentaire, j'aime) puis d'écrire les implémentations des interfaces à partir de ces modèles. Les photos et vidéos choisies dans l'interface sont des fichiers : à enregistrer comme médias TModeler.

## TModeler
- Dépendance Maven Central : `co.tamboai:TModeler:1.0.1` (`android/app/build.gradle.kts`).
- Init : `android/app/src/main/kotlin/ai/tambo/foundation/ngoma/NGomaTm.kt` (`DB_VERSION` : l'incrémenter repart d'une base vide).
- Exemple de modèle : `models/Note.kt`.

### Modèles du client

Les modèles Kotlin sont dans `android/app/src/main/kotlin/ai/tambo/foundation/ngoma/models/`.
`NgomaUser` porte le profil; `Conversation` porte le contexte et `ConversationMember`
relie les utilisateurs aux conversations et garde leur état individuel (non lus,
archivage, brouillon, etc.). `Message` relie une conversation à son auteur, ses
médias et, si c'est une réponse, au message parent. `Media` conserve une référence
de fichier et ses métadonnées, pas les octets du média.

Pour le module social, `Publication` relie l'auteur à sa légende et ses médias.
`PublicationLike` et `CommentLike` modélisent séparément les relations de « j'aime »;
`Comment` relie l'auteur à la publication et à un commentaire parent facultatif
(réponse). Les bridges Flutter `TModelerSocialBridge` (utilisateurs, vidéos) et
`MessagingBridgeNative` (messagerie) sont branchés sur ces modèles sur Android ;
les mocks restent utilisés sur les autres plateformes.

### Champs nullable
Un champ déclaré `Field().nullable()` ne doit pas être lu via le délégué `by` :
`TField.getValue()` fait `get()!!` et lève une `NullPointerException` dès que la
valeur est nulle. On expose un accesseur nullable qui passe par `get()` :

```kotlin
@TMignore
var editedAt_: LocalDateTime?
    get() = editedAt.get()
    set(value) { editedAt.set(value) }
```

C'est ce qui a bloqué la lecture des messages (`clientMessageId`, `editedAt`,
`sequence` nuls) avant correction.

## Charte
Rouge principal `#E0262D` : `packages/ngoma_design/lib/src/foundations/ngoma_colors.dart`.
`NgomaMvpMode` doit rester à `false`.
