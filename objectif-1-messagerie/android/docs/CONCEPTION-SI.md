# Conception du système d'information — NGoma (module 1 SI)

Document de conception de l'application cliente Android. Il décrit les entités, leurs
relations, les règles métier, le découpage en modules et le branchement des interfaces
fournies par Foundation sur les modèles TModeler.

## 1. Objet et périmètre

L'application couvre trois modules interconnectés :

1. **Utilisateurs** : comptes, profil, annuaire des personnes.
2. **Conversations et messages** : fils de discussion, messages, réactions, état de lecture.
3. **Publications et interactions** : publications photo/vidéo, mentions « j'aime »,
   commentaires et réponses.

Chaque module expose un CRUD complet. Les trois partagent la même entité
`NgomaUser` : un utilisateur est à la fois l'auteur d'un message, d'une publication
et d'un commentaire, ce qui rend les modules réellement dépendants les uns des autres.

## 2. Vue d'ensemble

```
                     ┌──────────────┐
                     │  NgomaUser   │
                     └──────┬───────┘
        ┌───────────────────┼────────────────────┐
        │                   │                    │
   ConversationMember   Message.sender       Publication.author
        │                   │                    │
   Conversation ──────── Message          ┌─────┴──────┐
        │                   │            │            │
   ConversationMember  MessageReaction  PublicationLike  Comment
        │                   │                              │
        └──────────────► Media ◄──────────────────────  CommentLike
                          (fichiers)
```

Les flèches sont des relations `ModelField` (1‑1 logique) sauf `Media`, relié par
`ListField` (1‑N) depuis `Message` et `Publication`.

## 3. Entités et attributs

### 3.1 Module 1 — Utilisateurs

**`NgomaUser`** (`models/NgomaUser.kt`)

| Attribut | Type TModeler | Rôle |
| --- | --- | --- |
| `appId` | `IntField().unique()` | identité applicative ; `1` = compte local de l'appareil |
| `firstName`, `lastName`, `displayName` | `TextField` | identité affichée |
| `email`, `phone` | `TextField` | coordonnées |
| `bio` | `TextField` | description du profil |
| `city`, `address`, `dob`, `gender` | `TextField` | champs de profil étendus |
| `passwordHash`, `passwordSalt` | `TextField` | vérification du mot de passe (jamais en clair) |
| `isDeleted` | `BoolField` | suppression logique |
| `kycStatus` | `TextField` | état de vérification (`unknown` par défaut) |
| `preferredLanguage` | `TextField` | langue de l'interface (`fr`) |
| `joinedAt`, `lastLoginAt` | `TimeField().nullable()` | dates d'inscription et de connexion |
| `avatar` | `ModelField(Media::class).nullable()` | photo de profil |

### 3.2 Module 2 — Conversations et messages

**`Conversation`** — `service`, `serviceKey`, `subject*` (contexte métier),
`kind` (`direct` ou `group`), `title`, `subtitle`, `contextTitle`, `contextStatus`,
`contextRoute`, `closedReason`, `avatar`.

**`ConversationMember`** — relie un utilisateur à une conversation et porte son état
individuel : `role`, `joinedAt`, `lastReadAt`, `unreadCount`, `isMarkedUnread`,
`isMuted`, `isArchived`, `isPinned`, `isBlocked`, `draft`.

**`Message`** — `conversation`, `sender`, `content`, `type`, `clientMessageId`,
`createdAt`, `editedAt`, `delivery`, `isDeleted`, `deletedForUserIds`, `isForwarded`,
`sequence`, `replyTo` (autoréférence, réponse), `attachments` (`ListField(Media)`).

**`MessageReaction`** — `message`, `user`, `reactionKey` (`like`, `heart`, `laugh`,
`fire`), `createdAt`.

### 3.3 Module 3 — Publications et interactions

**`Publication`** — `author`, `caption`, `mediaPath`, `media` (`ListField(Media)`),
`createdAt`, `editedAt`, `isDeleted`.

**`PublicationLike`** — `publication`, `user`, `createdAt`.
**`Comment`** — `publication`, `author`, `parent` (autoréférence, réponse),
`content`, `createdAt`, `editedAt`, `isDeleted`.
**`CommentLike`** — `comment`, `user`, `createdAt`.

### 3.4 Média (transversal)

**`Media`** — `file` (`FileField`), `type`, `label`, `mimeType`, `sizeBytes`,
`durationMs`, `width`, `height`, `localPath`. Le modèle stocke une référence de
fichier et ses métadonnées, pas les octets : les fichiers sont copiés dans
`filesDir/ngoma-media`, puis supprimés avec l'entité qui les porte.

## 4. Relations et cardinalités

| Relation | Cardinalité | Support |
| --- | --- | --- |
| `ConversationMember.conversation` → `Conversation` | N‑1 | `ModelField` |
| `ConversationMember.user` → `NgomaUser` | N‑1 | `ModelField` |
| `Message.conversation` → `Conversation` | N‑1 | `ModelField` |
| `Message.sender` → `NgomaUser` | N‑1 | `ModelField` |
| `Message.replyTo` → `Message` | 0..1 | `ModelField().nullable()` |
| `Message.attachments` → `Media` | 1‑N | `ListField(Media::class)` |
| `MessageReaction.message` → `Message` | N‑1 | `ModelField` |
| `MessageReaction.user` → `NgomaUser` | N‑1 | `ModelField` |
| `Publication.author` → `NgomaUser` | N‑1 | `ModelField` |
| `Publication.media` → `Media` | 1‑N | `ListField(Media::class)` |
| `PublicationLike.(publication, user)` | N‑1 / N‑1 | paire unique par code |
| `Comment.publication` → `Publication` | N‑1 | `ModelField` |
| `Comment.author` → `NgomaUser` | N‑1 | `ModelField` |
| `Comment.parent` → `Comment` | 0..1 | `ModelField().nullable()` |
| `CommentLike.(comment, user)` | N‑1 / N‑1 | paire unique par code |

Les paires `(publication, user)` et `(comment, user)` ne sont pas contraintes par un
index unique : l'unicité est garantie par la couche métier (`togglePostLike` et
`toggleCommentLike` vérifient l'existence avant création).

## 5. Règles métier

| Règle | Mise en œuvre |
| --- | --- |
| Seul l'auteur modifie son message | `requireAuthor` sur `editMessage` |
| Seul l'auteur supprime son message pour tous | `requireAuthor` sur `deleteMessage(forEveryone = true)` |
| Suppression « pour moi » ouverte à tout participant | `deletedForUserIds` + `isDeletedFor(user)` |
| Seul l'auteur modifie sa publication | `requireAuthor` sur `editPost` |
| Seul l'auteur supprime sa publication | `requireAuthor` sur `removePost` |
| Seul l'auteur modifie/supprime son commentaire | `requireAuthor` sur `editComment` / `removeComment` |
| Un seul « j'aime » par utilisateur et par publication | `togglePostLike` cherche puis crée ou supprime |
| Un seul « j'aime » par utilisateur et par commentaire | `toggleCommentLike`, même logique |
| Pas d'auto-like interdit, mais aucune duplication | idem |
| Message vide refusé | `require(text.isNotEmpty())` |
| Publication vide refusée | `require(caption.isNotEmpty() || mediaPath.isNotEmpty())` |
| Accès aux conversations limité aux membres | `authorizedConversation` + `memberFor` |
| Conversation bloquée : envoi refusé | `isBlocked_` vérifié avant `sendMessage` |
| Suppression de compte en cascade | profil, messages, réactions, publications, commentaires, likes, médias |
| Mot de passe jamais en clair | SHA-256 salé par compte |

Le refus d'autorisation remonte à Flutter sous le code d'erreur `FORBIDDEN` ; les
écrans s'appuient en plus sur `canEdit` / `canDeleteForEveryone` et sur la
comparaison de l'auteur pour ne pas proposer les actions interdites.

## 6. Découpage et contrat des interfaces

```
Écran Flutter ──► provider Riverpod ──► pont Dart ──► Platform Channel ──► canal Kotlin ──► TModeler
```

| Module | Canal Kotlin | Classe |
| --- | --- | --- |
| Compte | `com.ngoma/account` | `AccountTModelerChannel` |
| Messagerie | `com.ngoma/messaging` | `MessagingTModelerChannel` |
| Utilisateurs, publications, interactions | `com.ngoma/social` | `NGomaTModelerChannels` |

### 6.1 Compte

| Opération | Méthode du canal | Effet TModeler |
| --- | --- | --- |
| Créer | `register` | `NgomaUser.save()` après code à 6 chiffres |
| Lire | `restoreSession` / `getSessionSnapshot` | lecture par `appId = 1` |
| Modifier | `updateProfile` | mise à jour du profil et de la date de dernière connexion |
| Supprimer | `deleteAccount` (canal social) | cascade sur les contenus et médias |

### 6.2 Messagerie

| Opération | Méthode du canal | Effet TModeler |
| --- | --- | --- |
| Créer | `openDirectConversation`, `sendMessage`, `reactToMessage`, `saveDraft` | `Conversation`, `Message`, `MessageReaction`, `ConversationMember` |
| Lire | `loadConversations`, `loadMessages`, `getUnreadCount`, `searchMessages` | requêtes `.tms.all()` filtrées par membre |
| Modifier | `editMessage`, `setMuted`, `setPinned`, `setArchived`, `setBlocked`, `markConversationRead` | `update()` |
| Supprimer | `deleteMessage` (`forEveryone = false` ou `true`) | `deletedForUserIds` ou `isDeleted = true` |

### 6.3 Publications et interactions

| Opération | Méthode du canal | Effet TModeler |
| --- | --- | --- |
| Créer | `publish`, `addComment`, `toggleLike`, `toggleCommentLike` | `Publication`, `Comment`, `PublicationLike`, `CommentLike` |
| Lire | `loadSocial` | utilisateurs, publications et commentaires non supprimés |
| Modifier | `editPost`, `editComment`, `updateMyProfile` | `update()` + `editedAt` |
| Supprimer | `removePost`, `removeComment`, `deleteAccount` | suppression logique et fichiers |

## 7. Flux entre les modules

- **Inscription → tout le reste** : `register` crée le `NgomaUser` d'`appId = 1`.
  La messagerie (`currentUser`) et le social (`currentUser`) lisent la même ligne,
  donc le nom saisi à l'inscription s'affiche dans les messages et sur les publications.
- **Annuaire → conversation** : `searchRecipients` liste les `NgomaUser` non supprimés
  (`appId ≠ 1`) ; `openDirectConversation` crée une `Conversation.kind = "direct"`
  avec deux `ConversationMember`.
- **Publication → interactions** : une `Publication` porte les `Comment` et
  `PublicationLike` qui la référencent ; la suppression de la publication supprime
  ses commentaires, likes et fichiers.
- **Profil → contenus** : modifier `displayName` ou `avatar` change l'affichage de
  l'auteur dans les messages et le fil vidéo, sans copie de données.
- **Médias communs** : `Media` sert aux publications (photo, vidéo) et aux avatars.
  `Message.attachments` utilise le même modèle, mais l'envoi de pièces jointes n'est
  pas activé dans le canal local : la messagerie accepte le texte.

## 8. Persistance

- Base SQLite locale gérée par TModeler : `databases/ngoma-4.db`
  (`DB_VERSION = 4` dans `NGomaTm.kt`). Incrémenter cette constante réinitialise la
  base sur les appareils.
- Fichiers médias : `filesDir/ngoma-media`.
- Session : `SharedPreferences`, clé `ngoma_account`. La session est restaurée au
  démarrage ; la ligne `NgomaUser` reste en base.
- Les lectures passent par `.tms.all()` puis filtrage en mémoire, ce qui suffit au
  volume d'un appareil unique.

## 9. Choix techniques

| Sujet | Choix | Raison |
| --- | --- | --- |
| Identité | un compte par appareil, `appId = 1` | interfaces fournies sans serveur d'authentification |
| Suppression | logique (`isDeleted`) pour les contenus, physique pour les fichiers | conserver les fils de discussion cohérents |
| Suppression « pour moi » | liste d'identifiants dans `deletedForUserIds` | un même message a un état différent par participant |
| Brouillons | `ConversationMember.draft` | état par conversation et par utilisateur |
| Compteur de non-lus | `ConversationMember.unreadCount` | évite un calcul global à chaque lecture |
| Champs nullable | accesseurs explicites `get()` / `set()` | le délégué `by` lève une exception quand la valeur est nulle |
| Médias | `FileField` + copie locale | le modèle reste léger et portable |

## 10. Limites connues

- Authentification locale uniquement : la règle « auteur seul » est vérifiée côté
  Kotlin, mais un second compte réel nécessiterait un serveur.
- Les fonctionnalités optionnelles du contrat de messagerie non activées par
  `features` (appels, cartes de service, sondages, Buzz) ne sont pas implémentées :
  l'interface ne les propose donc pas.
- Hors Android, les ponts basculent sur les mocks ; ce document décrit la variante native.
