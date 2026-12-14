package ai.tambo.foundation.ngoma.models

import ai.tambo.tmodeler.field.advanced.BoolField
import ai.tambo.tmodeler.field.advanced.ListField
import ai.tambo.tmodeler.field.advanced.ModelField
import ai.tambo.tmodeler.field.advanced.TimeField
import ai.tambo.tmodeler.field.common.IntField
import ai.tambo.tmodeler.field.common.TextField
import ai.tambo.tmodeler.model.TMignore
import ai.tambo.tmodeler.model.TModel
import ai.tambo.tmodeler.ms.Tms
import kotlinx.datetime.LocalDateTime

class Conversation : TModel<Conversation>() {

    var service = TextField().default("other")
    var serviceKey = TextField().default("")
    var subjectService = TextField().default("")
    var subjectType = TextField().default("")
    var subjectId = TextField().default("")
    var kind = TextField().default("direct")
    var title = TextField().default("")
    var subtitle = TextField().default("")
    var contextTitle = TextField().default("")
    var contextStatus = TextField().default("")
    var contextRoute = TextField().default("")
    var closedReason = TextField().default("")
    var avatar = ModelField(Media::class).nullable()

    @TMignore var service_ by service
    @TMignore var serviceKey_ by serviceKey
    @TMignore var subjectService_ by subjectService
    @TMignore var subjectType_ by subjectType
    @TMignore var subjectId_ by subjectId
    @TMignore var kind_ by kind
    @TMignore var title_ by title
    @TMignore var subtitle_ by subtitle
    @TMignore var contextTitle_ by contextTitle
    @TMignore var contextStatus_ by contextStatus
    @TMignore var contextRoute_ by contextRoute
    @TMignore var closedReason_ by closedReason
    @TMignore
    var avatar_: Media?
        get() = avatar.get()
        set(value) { avatar.set(value) }

    companion object {
        val tms by lazy { Tms(Conversation::class) }
    }
}

class ConversationMember : TModel<ConversationMember>() {

    var conversation = ModelField(Conversation::class)
    var user = ModelField(NgomaUser::class)
    var role = TextField().default("member")
    var joinedAt = TimeField().nullable()
    var lastReadAt = TimeField().nullable()
    var unreadCount = IntField().default(0)
    var isMarkedUnread = BoolField().default(false)
    var isMuted = BoolField().default(false)
    var isArchived = BoolField().default(false)
    var isPinned = BoolField().default(false)
    var isBlocked = BoolField().default(false)
    var draft = TextField().default("")

    @TMignore var conversation_ by conversation
    @TMignore var user_ by user
    @TMignore var role_ by role
    @TMignore
    var joinedAt_: LocalDateTime?
        get() = joinedAt.get()
        set(value) { joinedAt.set(value) }
    @TMignore
    var lastReadAt_: LocalDateTime?
        get() = lastReadAt.get()
        set(value) { lastReadAt.set(value) }
    @TMignore var unreadCount_ by unreadCount
    @TMignore var isMarkedUnread_ by isMarkedUnread
    @TMignore var isMuted_ by isMuted
    @TMignore var isArchived_ by isArchived
    @TMignore var isPinned_ by isPinned
    @TMignore var isBlocked_ by isBlocked
    @TMignore var draft_ by draft

    companion object {
        val tms by lazy { Tms(ConversationMember::class) }
    }
}

class Message : TModel<Message>() {

    var conversation = ModelField(Conversation::class)
    var sender = ModelField(NgomaUser::class)
    var content = TextField().default("")
    var type = TextField().default("text")
    var clientMessageId = IntField().nullable()
    var createdAt = TimeField().nullable()
    var editedAt = TimeField().nullable()
    var delivery = TextField().default("sent")
    var isDeleted = BoolField().default(false)
    var deletedForUserIds = TextField().default("")
    var isForwarded = BoolField().default(false)
    var sequence = IntField().nullable()
    var replyTo = ModelField(Message::class).nullable()
    var attachments = ListField(Media::class)

    @TMignore var conversation_ by conversation
    @TMignore var sender_ by sender
    @TMignore var content_ by content
    @TMignore var type_ by type
    @TMignore
    var clientMessageId_: Long?
        get() = clientMessageId.get()
        set(value) { clientMessageId.set(value) }
    @TMignore
    var createdAt_: LocalDateTime?
        get() = createdAt.get()
        set(value) { createdAt.set(value) }
    @TMignore
    var editedAt_: LocalDateTime?
        get() = editedAt.get()
        set(value) { editedAt.set(value) }
    @TMignore var delivery_ by delivery
    @TMignore var isDeleted_ by isDeleted
    @TMignore var deletedForUserIds_ by deletedForUserIds
    @TMignore var isForwarded_ by isForwarded
    @TMignore
    var sequence_: Long?
        get() = sequence.get()
        set(value) { sequence.set(value) }
    @TMignore
    var replyTo_: Message?
        get() = replyTo.get()
        set(value) { replyTo.set(value) }
    @TMignore var attachments_ by attachments

    companion object {
        val tms by lazy { Tms(Message::class) }
    }
}

class MessageReaction : TModel<MessageReaction>() {

    var message = ModelField(Message::class)
    var user = ModelField(NgomaUser::class)
    var reactionKey = TextField().default("like")
    var createdAt = TimeField().nullable()

    @TMignore var message_ by message
    @TMignore var user_ by user
    @TMignore var reactionKey_ by reactionKey
    @TMignore
    var createdAt_: LocalDateTime?
        get() = createdAt.get()
        set(value) { createdAt.set(value) }

    companion object {
        val tms by lazy { Tms(MessageReaction::class) }
    }
}
