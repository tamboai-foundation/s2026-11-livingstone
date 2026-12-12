package ai.tambo.foundation.ngoma

import ai.tambo.foundation.ngoma.models.Conversation
import ai.tambo.foundation.ngoma.models.ConversationMember
import ai.tambo.foundation.ngoma.models.Message
import ai.tambo.foundation.ngoma.models.MessageReaction
import ai.tambo.foundation.ngoma.models.NgomaUser
import ai.tambo.tmodeler.ms.ext.*
import ai.tambo.tmodeler.scheduler.TGate
import ai.tambo.tmodeler.scheduler.TmsScope
import android.util.Log
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.EventChannel
import io.flutter.plugin.common.MethodCall
import io.flutter.plugin.common.MethodChannel
import kotlinx.datetime.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

internal object MessagingTModelerChannel {
    private const val CHANNEL = "com.ngoma/messaging"
    private var events: EventChannel.EventSink? = null
    private val features = listOf(
        "reply",
        "react",
        "edit",
        "deleteForMe",
        "deleteForEveryone",
        "copy",
        "drafts",
        "pin",
        "markUnread",
        "mute",
        "archive",
        "search",
        "newConversation",
    )

    fun register(engine: FlutterEngine) {
        MethodChannel(engine.dartExecutor.binaryMessenger, CHANNEL)
            .setMethodCallHandler(::handle)
        EventChannel(engine.dartExecutor.binaryMessenger, "$CHANNEL/events")
            .setStreamHandler(object : EventChannel.StreamHandler {
                override fun onListen(arguments: Any?, sink: EventChannel.EventSink?) {
                    events = sink
                }

                override fun onCancel(arguments: Any?) {
                    events = null
                }
            })
    }

    private fun handle(call: MethodCall, result: MethodChannel.Result) {
        TGate.data {
            try {
                val value = when (call.method) {
                    "loadConversations" -> listOfConversations(call)
                    "loadMoreConversations" -> page(emptyList())
                    "loadMessages" -> listOfMessages(call.long("conversationId"))
                    "loadMoreMessages" -> page(emptyList())
                    "openDirectConversation" -> conversationMap(
                        openDirect(call.long("recipientId")),
                    )
                    "openConversation" -> conversationMap(
                        authorizedConversation(call.long("conversationId")),
                    )
                    "resolveConversation" -> throw IllegalArgumentException(
                        "Cette référence de service n’est pas prise en charge.",
                    )
                    "searchRecipients" -> recipients(call.string("query"))
                    "getCapabilities" -> mapOf(
                        "features" to features,
                        "reactions" to listOf("like", "heart", "laugh", "wow", "sad", "fire"),
                        "editWindowSeconds" to 900,
                        "maxTextLength" to 4000,
                    )
                    "getUnreadCount" -> unreadCount()
                    "getUnreadCountsByKind" -> mapOf(
                        "direct" to unreadCount(),
                        "group" to 0,
                        "channel" to 0,
                    )
                    "getUnreadForSubject" -> 0
                    "sendMessage" -> sendMessage(call)
                    "editMessage" -> editMessage(call)
                    "deleteMessage" -> deleteMessage(call)
                    "reactToMessage" -> reactToMessage(call)
                    "markConversationRead" -> markRead(call)
                    "setMuted" -> updateMemberFlag(call, "muted")
                    "setArchived" -> updateMemberFlag(call, "archived")
                    "setPinned" -> updateMemberFlag(call, "pinned")
                    "markConversationUnread" -> updateMemberFlag(call, "markedUnread")
                    "setBlocked" -> updateMemberFlag(call, "blocked")
                    "saveDraft" -> saveDraft(call)
                    "searchMessages" -> searchMessages(call)
                    "loadPeerStatus" -> mapOf(
                        "isTyping" to false,
                        "isOnline" to false,
                    )
                    "setTyping", "discardAttachment" -> null
                    "loadOutbox", "loadMoreOutbox" -> page(emptyList())
                    "loadActiveCall" -> null
                    "prepareAttachment" -> throw IllegalStateException(
                        "Les pièces jointes ne sont pas configurées.",
                    )
                    "sendCard", "performCardAction", "sendPoll", "votePoll",
                    "sendPost", "openPostSpace", "forwardMessage", "reportConversation",
                    "startCall", "acceptCall", "declineCall", "endCall",
                    "setCallMuted", "setCallCameraEnabled", "setCallSpeakerEnabled",
                    "retryMessage" -> throw IllegalStateException(
                        "Cette action n’est pas disponible dans la messagerie locale.",
                    )
                    else -> {
                        result.notImplemented()
                        return@data
                    }
                }
                TGate.main {
                    result.success(value)
                    if (call.method !in READ_METHODS) {
                        events?.success("conversations")
                        call.argument<Number>("conversationId")?.toLong()?.let {
                            events?.success("messages:$it")
                        }
                    }
                }
            } catch (error: SecurityException) {
                TGate.main { result.error("FORBIDDEN", error.message, null) }
            } catch (error: IllegalArgumentException) {
                TGate.main { result.error("INVALID_ARGUMENT", error.message, null) }
            } catch (error: Exception) {
                Log.e("NGomaTModeler", "Messaging operation failed: ${call.method}", error)
                TGate.main { result.error("MESSAGING_OPERATION_FAILED", error.message, null) }
            }
        }
    }

    private val READ_METHODS = setOf(
        "loadConversations",
        "loadMoreConversations",
        "loadMessages",
        "loadMoreMessages",
        "searchRecipients",
        "getCapabilities",
        "getUnreadCount",
        "getUnreadCountsByKind",
        "getUnreadForSubject",
        "loadPeerStatus",
        "loadOutbox",
        "loadMoreOutbox",
        "loadActiveCall",
        "resolveConversation",
        "openConversation",
        "openDirectConversation",
        "searchMessages",
    )

    private context(_: TmsScope) fun listOfConversations(call: MethodCall): Map<String, Any?> {
        val query = call.argument<String>("search")?.trim().orEmpty()
        val service = call.argument<String>("service")
        val kind = call.argument<String>("kind")
        val archived = call.argument<Boolean>("archived") ?: false
        val unreadOnly = call.argument<Boolean>("unreadOnly") ?: false
        val conversations = Conversation.tms.all().mapNotNull { item ->
            val membership = memberFor(item, currentUser()) ?: return@mapNotNull null
            if (membership.isArchived_ != archived) return@mapNotNull null
            if (unreadOnly && membership.unreadCount_ == 0L && !membership.isMarkedUnread_) {
                return@mapNotNull null
            }
            if (service != null && item.service_ != service) return@mapNotNull null
            if (kind != null && item.kind_ != kind) return@mapNotNull null
            conversationMap(item, membership)
        }.filter { item ->
            query.isEmpty() ||
                item["title"].toString().contains(query, ignoreCase = true) ||
                item["subtitle"].toString().contains(query, ignoreCase = true) ||
                item["lastMessage"].toString().contains(query, ignoreCase = true)
        }.sortedByDescending { it["lastMessageAt"]?.toString().orEmpty() }
        return page(conversations)
    }

    private context(_: TmsScope) fun listOfMessages(conversationId: Long): Map<String, Any?> {
        val conversation = authorizedConversation(conversationId)
        return page(
            Message.tms.all()
                .filter {
                    it.conversation.available() &&
                        it.conversation_._id_ == conversation._id_ &&
                        !it.isDeletedFor(currentUser())
                }
                .sortedBy { it._id_ }
                .map { messageMap(it) },
        )
    }

    private context(_: TmsScope) fun recipients(query: String): Map<String, Any?> {
        NGomaTModelerChannels.ensureUsers("Moi")
        val normalized = query.trim()
        val items = NgomaUser.tms.all().filter {
            !it.isDeleted_ &&
                it.appId_ != 1L &&
                (normalized.isEmpty() ||
                    it.displayName_.contains(normalized, ignoreCase = true) ||
                    it.bio_.contains(normalized, ignoreCase = true))
        }.map {
            mapOf(
                "id" to it.appId_.toInt(),
                "displayName" to it.displayName_,
                "subtitle" to it.bio_,
            )
        }
        return page(items)
    }

    private context(_: TmsScope) fun openDirect(recipientId: Long): Conversation {
        NGomaTModelerChannels.ensureUsers("Moi")
        val me = currentUser()
        val peer = NgomaUser.tms.all().firstOrNull {
            it.appId_ == recipientId && !it.isDeleted_
        } ?: throw IllegalArgumentException("Utilisateur introuvable.")
        val existing = Conversation.tms.all().firstOrNull { conversation ->
            conversation.kind_ == "direct" &&
                memberFor(conversation, me) != null &&
                memberFor(conversation, peer) != null
        }
        if (existing != null) return existing
        val conversation = Conversation().also {
            it.kind_ = "direct"
            it.title_ = peer.displayName_
            it.subtitle_ = peer.bio_
            it.service_ = "other"
            it.save()
        }
        createMember(conversation, me)
        createMember(conversation, peer)
        return conversation
    }

    private context(_: TmsScope) fun authorizedConversation(id: Long): Conversation {
        val conversation = Conversation.tms.get(id)
            ?: throw IllegalArgumentException("Conversation introuvable.")
        if (memberFor(conversation, currentUser()) == null) {
            throw SecurityException("Vous ne participez pas à cette conversation.")
        }
        return conversation
    }

    private context(_: TmsScope) fun sendMessage(call: MethodCall): Map<String, Any?> {
        val conversation = authorizedConversation(call.long("conversationId"))
        val text = call.string("text").trim()
        val attachmentIds = call.argument<List<Number>>("attachmentIds").orEmpty()
        require(text.isNotEmpty() || attachmentIds.isEmpty().not()) {
            "Le message ne peut pas être vide."
        }
        require(attachmentIds.isEmpty()) {
            "Les pièces jointes ne sont pas configurées."
        }
        val current = currentUser()
        val membership = memberFor(conversation, current)
            ?: throw SecurityException("Vous ne participez pas à cette conversation.")
        if (membership.isBlocked_) throw SecurityException("Cette conversation est bloquée.")
        val clientId = call.argument<Number>("clientMessageId")?.toLong()
        if (clientId != null) {
            val duplicate = Message.tms.all().firstOrNull {
                it.clientMessageId_.orZero() == clientId &&
                    it.conversation.available() &&
                    it.conversation_._id_ == conversation._id_
            }
            if (duplicate != null) return messageMap(duplicate)
        }
        val replyId = call.argument<Number>("replyToId")?.toLong()
        val reply = replyId?.let {
            Message.tms.get(it)?.also { message ->
                require(message.conversation.available() &&
                    message.conversation_._id_ == conversation._id_
                ) { "Le message de réponse n’appartient pas à cette conversation." }
            } ?: throw IllegalArgumentException("Message de réponse introuvable.")
        }
        val message = Message().also {
            it.conversation_ = conversation
            it.sender_ = current
            it.content_ = text
            it.type_ = "text"
            it.clientMessageId.set(clientId)
            it.createdAt_ = now()
            it.delivery_ = "sent"
            it.replyTo.set(reply)
            it.save()
        }
        membership.lastReadAt_ = now()
        membership.unreadCount_ = 0
        membership.isMarkedUnread_ = false
        membership.update()
        ConversationMember.tms.all().filter {
            it.conversation.available() && it.user.available() &&
                it.conversation_._id_ == conversation._id_ &&
                it.user_._id_ != current._id_
        }.forEach {
            it.unreadCount_ = it.unreadCount_ + 1
            it.update()
        }
        return messageMap(message)
    }

    private context(_: TmsScope) fun editMessage(call: MethodCall): Map<String, Any?> {
        val conversation = authorizedConversation(call.long("conversationId"))
        val message = messageIn(conversation, call.long("messageId"))
        requireAuthor(message.sender.available() && message.sender_._id_ == currentUser()._id_)
        val text = call.string("text").trim()
        require(text.isNotEmpty()) { "Le message ne peut pas être vide." }
        message.content_ = text
        message.editedAt_ = now()
        message.update()
        return messageMap(message)
    }

    private context(_: TmsScope) fun deleteMessage(call: MethodCall): Boolean {
        val conversation = authorizedConversation(call.long("conversationId"))
        val message = messageIn(conversation, call.long("messageId"))
        val forEveryone = call.argument<Boolean>("forEveryone") ?: false
        val me = currentUser()
        if (forEveryone) {
            requireAuthor(message.sender.available() && message.sender_._id_ == me._id_)
            message.isDeleted_ = true
            message.content_ = ""
        } else {
            val deletedFor = message.deletedForUserIds_.split(',')
                .filter(String::isNotBlank)
                .toMutableSet()
            deletedFor.add(me.appId_.toString())
            message.deletedForUserIds_ = deletedFor.joinToString(",")
        }
        message.update()
        return true
    }

    private context(_: TmsScope) fun reactToMessage(call: MethodCall): Map<String, Any?> {
        val conversation = authorizedConversation(call.long("conversationId"))
        val message = messageIn(conversation, call.long("messageId"))
        val me = currentUser()
        val key = call.argument<String>("key")
        val existing = MessageReaction.tms.all().firstOrNull {
            it.message.available() && it.user.available() &&
                it.message_._id_ == message._id_ && it.user_._id_ == me._id_
        }
        if (key == null) {
            existing?.delete()
        } else if (existing == null) {
            MessageReaction().also {
                it.message_ = message
                it.user_ = me
                it.reactionKey_ = key
                it.createdAt_ = now()
                it.save()
            }
        } else {
            existing.reactionKey_ = key
            existing.update()
        }
        return messageMap(message)
    }

    private context(_: TmsScope) fun markRead(call: MethodCall): Boolean {
        val conversation = authorizedConversation(call.long("conversationId"))
        memberFor(conversation, currentUser())?.also {
            it.unreadCount_ = 0
            it.isMarkedUnread_ = false
            it.lastReadAt_ = now()
            it.update()
        }
        return true
    }

    private context(_: TmsScope) fun updateMemberFlag(call: MethodCall, flag: String): Map<String, Any?> {
        val conversation = authorizedConversation(call.long("conversationId"))
        val member = memberFor(conversation, currentUser())
            ?: throw SecurityException("Vous ne participez pas à cette conversation.")
        val value = call.argument<Boolean>("value") ?: true
        when (flag) {
            "muted" -> member.isMuted_ = value
            "archived" -> member.isArchived_ = value
            "pinned" -> member.isPinned_ = value
            "markedUnread" -> member.isMarkedUnread_ = true
            "blocked" -> member.isBlocked_ = value
        }
        member.update()
        return conversationMap(conversation, member)
    }

    private context(_: TmsScope) fun saveDraft(call: MethodCall): Boolean {
        val conversation = authorizedConversation(call.long("conversationId"))
        val member = memberFor(conversation, currentUser())
            ?: throw SecurityException("Vous ne participez pas à cette conversation.")
        member.draft_ = call.string("text")
        member.update()
        return true
    }

    private context(_: TmsScope) fun searchMessages(call: MethodCall): Map<String, Any?> {
        val conversation = authorizedConversation(call.long("conversationId"))
        val query = call.string("query").trim()
        val items = Message.tms.all()
            .filter {
                it.conversation.available() && it.conversation_._id_ == conversation._id_ &&
                    !it.isDeletedFor(currentUser()) &&
                    !it.isDeleted_ && it.content_.contains(query, ignoreCase = true)
            }
            .sortedBy { it._id_ }
            .map { messageMap(it) }
        return page(items)
    }

    private context(_: TmsScope) fun unreadCount(): Int =
        ConversationMember.tms.all().filter {
            it.user.available() && it.user_._id_ == currentUser()._id_
        }.sumOf { it.unreadCount_.toInt() }

    private context(_: TmsScope) fun conversationMap(
        conversation: Conversation,
        membership: ConversationMember? = null,
    ): Map<String, Any?> {
        val member = membership ?: memberFor(conversation, currentUser())
            ?: throw SecurityException("Vous ne participez pas à cette conversation.")
        val members = ConversationMember.tms.all().filter {
            it.conversation.available() && it.conversation_._id_ == conversation._id_
        }
        val peer = members.firstOrNull {
            it.user.available() && it.user_._id_ != currentUser()._id_
        }?.user_
        val latest = Message.tms.all().filter {
            it.conversation.available() && it.conversation_._id_ == conversation._id_ &&
                !it.isDeletedFor(currentUser())
        }.maxByOrNull { it._id_ }
        val blocked = member.isBlocked_
        return mapOf(
            "id" to conversation._id_.toInt(),
            "service" to conversation.service_,
            "serviceKey" to conversation.serviceKey_,
            "kind" to conversation.kind_,
            "peerId" to peer?.appId_?.toInt(),
            "title" to (peer?.displayName_?.takeIf { it.isNotBlank() } ?: conversation.title_),
            "subtitle" to (peer?.bio_?.takeIf { it.isNotBlank() } ?: conversation.subtitle_),
            "contextLabel" to conversation.contextTitle_,
            "contextRoute" to conversation.contextRoute_,
            "lastMessage" to latest?.takeUnless { it.isDeleted_ }?.content_,
            "lastMessageAt" to latest?.createdAt_?.toString(),
            "lastMessageIsMine" to (latest?.let {
                it.sender.available() && it.sender_._id_ == currentUser()._id_
            } ?: false),
            "lastMessageDelivery" to latest?.delivery_,
            "unreadCount" to member.unreadCount_.toInt(),
            "isMarkedUnread" to member.isMarkedUnread_,
            "isMuted" to member.isMuted_,
            "isArchived" to member.isArchived_,
            "isPinned" to member.isPinned_,
            "isBlocked" to blocked,
            "draft" to member.draft_,
            "canSend" to !blocked,
            "inputMethods" to emptyList<String>(),
            "callMethods" to emptyList<String>(),
            "features" to if (blocked) {
                listOf("copy", "deleteForMe", "archive", "block", "search")
            } else {
                features
            },
        )
    }

    private context(_: TmsScope) fun messageMap(message: Message): Map<String, Any?> {
        val sender = if (message.sender.available()) message.sender_ else null
        val reactions = MessageReaction.tms.all()
            .filter { it.message.available() && it.message_._id_ == message._id_ }
            .groupBy { it.reactionKey_ }
            .map { (key, values) ->
                mapOf(
                    "key" to key,
                    "count" to values.size,
                    "isMine" to values.any {
                        it.user.available() && it.user_._id_ == currentUser()._id_
                    },
                )
            }
        val reply = if (message.replyTo.available()) message.replyTo_ else null
        return mapOf(
            "id" to message._id_.toInt(),
            "clientMessageId" to message.clientMessageId_?.toInt(),
            "conversationId" to if (message.conversation.available()) {
                message.conversation_._id_.toInt()
            } else 0,
            "content" to if (message.isDeleted_) "" else message.content_,
            "type" to message.type_,
            "senderLabel" to sender?.displayName_.orEmpty(),
            "isMine" to (sender?._id_ == currentUser()._id_),
            "createdAt" to (message.createdAt_?.toString() ?: now().toString()),
            "editedAt" to message.editedAt_?.toString(),
            "isDeleted" to message.isDeleted_,
            "isForwarded" to message.isForwarded_,
            "delivery" to message.delivery_,
            "replyToId" to reply?._id_?.toInt(),
            "reactions" to reactions,
            "canEdit" to (!message.isDeleted_ && sender?._id_ == currentUser()._id_),
            "canDeleteForEveryone" to (!message.isDeleted_ && sender?._id_ == currentUser()._id_),
            "attachments" to emptyList<Any>(),
            "seq" to message.sequence_?.toInt(),
        )
    }

    private context(_: TmsScope) fun messageIn(conversation: Conversation, id: Long): Message =
        Message.tms.get(id)?.also {
            if (!it.conversation.available() || it.conversation_._id_ != conversation._id_) {
                throw IllegalArgumentException("Le message n’appartient pas à cette conversation.")
            }
        } ?: throw IllegalArgumentException("Message introuvable.")

    private fun Message.isDeletedFor(user: NgomaUser): Boolean =
        deletedForUserIds_.split(',').any { it == user.appId_.toString() }

    private context(_: TmsScope) fun memberFor(conversation: Conversation, user: NgomaUser): ConversationMember? =
        ConversationMember.tms.all().firstOrNull {
            it.conversation.available() && it.user.available() &&
                it.conversation_._id_ == conversation._id_ && it.user_._id_ == user._id_
        }

    private context(_: TmsScope) fun createMember(conversation: Conversation, user: NgomaUser) {
        if (memberFor(conversation, user) != null) return
        ConversationMember().also {
            it.conversation_ = conversation
            it.user_ = user
            it.joinedAt_ = now()
            it.save()
        }
    }

    private context(_: TmsScope) fun currentUser(): NgomaUser {
        val me = NgomaUser.tms.all().firstOrNull { it.appId_ == 1L }
        if (me != null && !me.isDeleted_) return me
        if (me != null) {
            me.isDeleted_ = false
            me.update()
            return me
        }
        return NgomaUser().also {
            it.appId_ = 1L
            it.displayName_ = "Moi"
            it.firstName_ = "Moi"
            it.isDeleted_ = false
            it.joinedAt_ = now()
            it.save()
        }
    }

    private context(_: TmsScope) fun userByAppId(id: Long): NgomaUser? =
        NgomaUser.tms.all().firstOrNull { it.appId_ == id && !it.isDeleted_ }

    private fun page(items: List<Any?>): Map<String, Any?> =
        mapOf("items" to items, "hasMore" to false)

    private fun requireAuthor(isAuthor: Boolean) {
        if (!isAuthor) throw SecurityException("Seul l’auteur peut modifier ce message.")
    }

    private fun now() = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault())

    private fun Long?.orZero(): Long = this ?: 0L

    private fun MethodCall.string(key: String): String =
        argument<String>(key) ?: throw IllegalArgumentException("Argument '$key' manquant.")

    private fun MethodCall.long(key: String): Long =
        (argument<Number>(key) ?: throw IllegalArgumentException("Argument '$key' manquant.")).toLong()
}
