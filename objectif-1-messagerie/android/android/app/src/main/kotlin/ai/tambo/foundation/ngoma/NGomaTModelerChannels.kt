package ai.tambo.foundation.ngoma

import ai.tambo.foundation.ngoma.models.Comment
import ai.tambo.foundation.ngoma.models.CommentLike
import ai.tambo.foundation.ngoma.models.Conversation
import ai.tambo.foundation.ngoma.models.ConversationMember
import ai.tambo.foundation.ngoma.models.Media
import ai.tambo.foundation.ngoma.models.Message
import ai.tambo.foundation.ngoma.models.MessageReaction
import ai.tambo.foundation.ngoma.models.NgomaUser
import ai.tambo.foundation.ngoma.models.Publication
import ai.tambo.foundation.ngoma.models.PublicationLike
import ai.tambo.tmodeler.field.media.utils.TFile
import ai.tambo.tmodeler.scheduler.TGate
import ai.tambo.tmodeler.scheduler.TmsScope
import ai.tambo.tmodeler.ms.ext.*
import android.util.Log
import android.app.Application
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.EventChannel
import io.flutter.plugin.common.MethodCall
import io.flutter.plugin.common.MethodChannel
import kotlinx.datetime.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

object NGomaTModelerChannels {
    private const val SOCIAL = "com.ngoma/social"
    private var socialEvents: EventChannel.EventSink? = null
    private lateinit var mediaDirectory: java.io.File

    fun register(engine: FlutterEngine, app: Application) {
        mediaDirectory = java.io.File(app.filesDir, "ngoma-media")
        MethodChannel(engine.dartExecutor.binaryMessenger, SOCIAL)
            .setMethodCallHandler(::handleSocial)
        EventChannel(engine.dartExecutor.binaryMessenger, "$SOCIAL/events")
            .setStreamHandler(object : EventChannel.StreamHandler {
                override fun onListen(arguments: Any?, events: EventChannel.EventSink?) {
                    socialEvents = events
                }

                override fun onCancel(arguments: Any?) {
                    socialEvents = null
                }
            })
        MessagingTModelerChannel.register(engine)
        AccountTModelerChannel.register(engine, app)
    }

    private fun handleSocial(call: MethodCall, result: MethodChannel.Result) {
        TGate.data {
            try {
                val value = when (call.method) {
                    "loadSocial" -> loadSocial(call.string("myName", "Moi"))
                    "updateMyProfile" -> updateMyProfile(call)
                    "deleteAccount" -> deleteAccount()
                    "publish" -> publish(call)
                    "editPost" -> editPost(call)
                    "removePost" -> removePost(call)
                    "toggleLike" -> togglePostLike(call)
                    "addComment" -> addComment(call)
                    "editComment" -> editComment(call)
                    "removeComment" -> removeComment(call)
                    "toggleCommentLike" -> toggleCommentLike(call)
                    else -> {
                        result.notImplemented()
                        return@data
                    }
                }
                TGate.main {
                    result.success(value)
                    if (call.method != "loadSocial" && call.method != "deleteAccount") {
                        socialEvents?.success("social")
                    }
                }
            } catch (error: SecurityException) {
                TGate.main { result.error("FORBIDDEN", error.message, null) }
            } catch (error: IllegalArgumentException) {
                TGate.main { result.error("INVALID_ARGUMENT", error.message, null) }
            } catch (error: Exception) {
                Log.e("NGomaTModeler", "Social operation failed: ${call.method}", error)
                TGate.main { result.error("SOCIAL_OPERATION_FAILED", error.message, null) }
            }
        }
    }

    private context(_: TmsScope) fun loadSocial(myName: String): Map<String, Any?> {
        ensureUsers(myName)
        return mapOf(
            "users" to NgomaUser.tms.all().filterNot { it.isDeleted_ }.map { userMap(it) },
            "posts" to Publication.tms.all().filterNot { it.isDeleted_ }.map { postMap(it) },
            "comments" to Comment.tms.all().filterNot { it.isDeleted_ }.map { commentMap(it) },
        )
    }

    internal context(_: TmsScope) fun ensureUsers(myName: String) {
        val existingMe = userByAppId(1)
        if (existingMe == null) {
            createUser(1, myName.ifBlank { "Moi" }, "")
        } else if (!existingMe.isDeleted_ && myName.isNotBlank() &&
            existingMe.displayName_ == "Moi"
        ) {
            existingMe.displayName_ = myName.trim()
            existingMe.firstName_ = myName.trim().substringBefore(' ')
            existingMe.lastName_ = myName.trim().substringAfter(' ', "")
            existingMe.update()
        }
        val demos = listOf(
            Triple(101, "Aïcha Nguema", "Développeuse mobile, Douala."),
            Triple(102, "Moussa Diallo", "Cybersécurité, Yaoundé."),
            Triple(103, "Grace Mballa", "Design et vidéo, Douala."),
            Triple(104, "Kofi Mensah", "Étudiant en informatique, Accra."),
            Triple(105, "Fatou Diop", "Passionnée de musique et de code."),
        )
        demos.forEach { (id, name, bio) ->
            if (userByAppId(id) == null) createUser(id, name, bio)
        }
    }

    private context(_: TmsScope) fun upsertUser(appId: Int, name: String, bio: String): NgomaUser {
        val user = userByAppId(appId) ?: return createUser(appId, name, bio)
        val cleanName = name.trim().ifBlank { user.displayName_ }
        if (user.displayName_ != cleanName || user.isDeleted_) {
            user.displayName_ = cleanName
            user.firstName_ = cleanName.substringBefore(' ')
            user.lastName_ = cleanName.substringAfter(' ', "")
            user.isDeleted_ = false
            user.update()
        }
        if (bio.isNotEmpty() && user.bio_ != bio) {
            user.bio_ = bio
            user.update()
        }
        return user
    }

    private context(_: TmsScope) fun createUser(appId: Int, name: String, bio: String): NgomaUser =
        NgomaUser().also {
            val cleanName = name.trim().ifBlank { "Utilisateur" }
            it.appId_ = appId.toLong()
            it.displayName_ = cleanName
            it.firstName_ = cleanName.substringBefore(' ')
            it.lastName_ = cleanName.substringAfter(' ', "")
            it.bio_ = bio
            it.isDeleted_ = false
            it.joinedAt_ = now()
            it.save()
        }

    private context(_: TmsScope) fun userByAppId(appId: Int): NgomaUser? =
        NgomaUser.tms.all().firstOrNull { it.appId_ == appId.toLong() }

    private context(_: TmsScope) fun currentUser(): NgomaUser =
        userByAppId(1)?.takeUnless { it.isDeleted_ }
            ?: upsertUser(1, "Moi", "")

    private context(_: TmsScope) fun updateMyProfile(call: MethodCall): Map<String, Any?> {
        val me = currentUser()
        val name = call.string("name", me.displayName_).trim()
        require(name.isNotEmpty()) { "Le nom ne peut pas être vide." }
        me.displayName_ = name
        me.firstName_ = name.substringBefore(' ')
        me.lastName_ = name.substringAfter(' ', "")
        me.bio_ = call.string("bio", me.bio_).trim()
        me.update()
        return userMap(me)
    }

    private context(_: TmsScope) fun deleteAccount(): Boolean {
        val me = currentUser()
        val ownedPosts = Publication.tms.all().filter {
            it.author.available() && it.author_._id_ == me._id_
        }
        val postIds = ownedPosts.map { it._id_ }.toSet()
        val commentsToDelete = Comment.tms.all().filter {
            (it.author.available() && it.author_._id_ == me._id_) ||
                (it.publication.available() && it.publication_._id_ in postIds)
        }
        val commentIdsToDelete = commentsToDelete.map { it._id_ }.toSet()
        ownedPosts.forEach { deleteMedia(it) }
        CommentLike.tms.all().filter {
            it.comment.available() && it.comment_._id_ in commentIdsToDelete
        }.forEach { it.delete() }
        commentsToDelete.forEach { it.delete() }
        PublicationLike.tms.all().filter {
            it.publication.available() && it.publication_._id_ in postIds
        }.forEach { it.delete() }
        ownedPosts.forEach { it.delete() }
        CommentLike.tms.all().filter {
            it.user.available() && it.user_._id_ == me._id_
        }.forEach { it.delete() }
        PublicationLike.tms.all().filter {
            it.user.available() && it.user_._id_ == me._id_
        }.forEach { it.delete() }
        val memberships = ConversationMember.tms.all().filter {
            it.user.available() && it.user_._id_ == me._id_
        }
        val conversationIds = memberships.mapNotNull {
            if (it.conversation.available()) it.conversation_._id_ else null
        }.toSet()
        conversationIds.forEach { conversationId ->
            val conversation = Conversation.tms.get(conversationId) ?: return@forEach
            Message.tms.all().filter {
                it.conversation.available() && it.conversation_._id_ == conversationId
            }.forEach { message ->
                MessageReaction.tms.all().filter {
                    it.message.available() && it.message_._id_ == message._id_
                }.forEach { it.delete() }
                message.attachments_.toList().forEach { media ->
                    val path = media.localPath_
                    if (path.isNotEmpty()) {
                        val file = java.io.File(path)
                        check(!file.exists() || file.delete()) {
                            "Impossible de supprimer le fichier média."
                        }
                    }
                    media.delete()
                }
                message.delete()
            }
            ConversationMember.tms.all().filter {
                it.conversation.available() && it.conversation_._id_ == conversationId
            }.forEach { it.delete() }
            conversation.delete()
        }
        me.isDeleted_ = true
        me.update()
        return true
    }

    private context(_: TmsScope) fun publish(call: MethodCall): Map<String, Any?> {
        val caption = call.string("caption").trim()
        val mediaPath = call.string("mediaPath", "").trim()
        require(caption.isNotEmpty() || mediaPath.isNotEmpty()) {
            "Ajoutez une légende ou un média."
        }
        val post = Publication().also {
            it.author_ = currentUser()
            it.caption_ = caption
            val storedPath = if (mediaPath.isEmpty()) "" else copyMedia(mediaPath)
            it.mediaPath_ = storedPath
            if (storedPath.isNotEmpty()) {
                val file = java.io.File(storedPath)
                require(file.isFile) { "Le fichier média est introuvable." }
                val media = Media().also { item ->
                    item.file_ = TFile(storedPath)
                    item.localPath_ = storedPath
                    item.type_ = if (storedPath.substringAfterLast('.', "").lowercase() in
                        setOf("jpg", "jpeg", "png", "gif", "webp", "heic", "bmp")
                    ) "image" else "video"
                    item.label_ = file.name
                    item.mimeType_ = ""
                    item.sizeBytes_ = file.length()
                    item.save()
                }
                it.media.add(media)
            }
            it.createdAt_ = now()
            it.isDeleted_ = false
            it.save()
        }
        return postMap(post)
    }

    private fun copyMedia(sourcePath: String): String {
        val source = java.io.File(sourcePath)
        require(source.isFile) { "Le fichier média est introuvable." }
        check(mediaDirectory.exists() || mediaDirectory.mkdirs()) {
            "Impossible de créer le dossier média."
        }
        val destination = java.io.File(
            mediaDirectory,
            "${System.nanoTime()}_${source.name}"
        )
        source.copyTo(destination, overwrite = false)
        return destination.absolutePath
    }

    private context(_: TmsScope) fun editPost(call: MethodCall): Map<String, Any?> {
        val post = post(call.long("postId"))
        requireAuthor(post.author.available() && post.author_._id_ == currentUser()._id_)
        val caption = call.string("caption").trim()
        require(caption.isNotEmpty() || post.mediaPath_.isNotEmpty()) {
            "Ajoutez une légende ou un média."
        }
        post.caption_ = caption
        post.editedAt_ = now()
        post.update()
        return postMap(post)
    }

    private context(_: TmsScope) fun removePost(call: MethodCall): Boolean {
        val post = post(call.long("postId"))
        requireAuthor(post.author.available() && post.author_._id_ == currentUser()._id_)
        val comments = Comment.tms.all().filter {
            it.publication.available() && it.publication_._id_ == post._id_
        }
        comments.forEach { comment ->
            CommentLike.tms.all().filter {
                it.comment.available() && it.comment_._id_ == comment._id_
            }.forEach { it.delete() }
            comment.delete()
        }
        PublicationLike.tms.all().filter {
            it.publication.available() && it.publication_._id_ == post._id_
        }.forEach { it.delete() }
        deleteMedia(post)
        post.delete()
        return true
    }

    private context(_: TmsScope) fun togglePostLike(call: MethodCall): Boolean {
        val post = post(call.long("postId"))
        val me = currentUser()
        val existing = PublicationLike.tms.all().firstOrNull {
            it.publication.available() && it.user.available() &&
                it.publication_._id_ == post._id_ && it.user_._id_ == me._id_
        }
        if (existing == null) {
            PublicationLike().also {
                it.publication_ = post
                it.user_ = me
                it.createdAt_ = now()
                it.save()
            }
        } else {
            existing.delete()
        }
        return true
    }

    private context(_: TmsScope) fun addComment(call: MethodCall): Map<String, Any?> {
        val post = post(call.long("postId"))
        val text = call.string("text").trim()
        require(text.isNotEmpty()) { "Le commentaire ne peut pas être vide." }
        val parentId = call.argument<Number>("parentId")?.toLong()
        val parent = parentId?.let { comment(it) }
        if (parent != null) {
            require(parent.publication.available() && parent.publication_._id_ == post._id_) {
                "La réponse doit appartenir à la même publication."
            }
        }
        val comment = Comment().also {
            it.publication_ = post
            it.author_ = currentUser()
            it.parent.set(parent)
            it.content_ = text
            it.createdAt_ = now()
            it.isDeleted_ = false
            it.save()
        }
        return commentMap(comment)
    }

    private context(_: TmsScope) fun editComment(call: MethodCall): Map<String, Any?> {
        val comment = comment(call.long("commentId"))
        requireAuthor(comment.author.available() && comment.author_._id_ == currentUser()._id_)
        val text = call.string("text").trim()
        require(text.isNotEmpty()) { "Le commentaire ne peut pas être vide." }
        comment.content_ = text
        comment.editedAt_ = now()
        comment.update()
        return commentMap(comment)
    }

    private context(_: TmsScope) fun removeComment(call: MethodCall): Boolean {
        val comment = comment(call.long("commentId"))
        requireAuthor(comment.author.available() && comment.author_._id_ == currentUser()._id_)
        comment.isDeleted_ = true
        comment.content_ = ""
        comment.update()
        return true
    }

    private context(_: TmsScope) fun toggleCommentLike(call: MethodCall): Boolean {
        val comment = comment(call.long("commentId"))
        val me = currentUser()
        val existing = CommentLike.tms.all().firstOrNull {
            it.comment.available() && it.user.available() &&
                it.comment_._id_ == comment._id_ && it.user_._id_ == me._id_
        }
        if (existing == null) {
            CommentLike().also {
                it.comment_ = comment
                it.user_ = me
                it.createdAt_ = now()
                it.save()
            }
        } else {
            existing.delete()
        }
        return true
    }

    private fun userMap(user: NgomaUser): Map<String, Any?> = mapOf(
        "id" to user.appId_.toInt(),
        "name" to user.displayName_.ifBlank { user.firstName_ },
        "bio" to user.bio_,
        "joinedAt" to user.joinedAt_?.toString(),
    )

    private context(_: TmsScope) fun postMap(post: Publication): Map<String, Any?> {
        val authorId = if (post.author.available()) post.author_.appId_.toInt() else 0
        val likes = PublicationLike.tms.all().mapNotNull { like ->
            if (like.publication.available() && like.user.available() &&
                like.publication_._id_ == post._id_
            ) like.user_.appId_.toInt() else null
        }
        return mapOf(
            "id" to post._id_.toInt(),
            "authorId" to authorId,
            "caption" to post.caption_,
            "mediaPath" to post.mediaPath_,
            "time" to (post.createdAt_?.toString() ?: now().toString()),
            "edited" to post.editedAt.exists(),
            "likes" to likes,
        )
    }

    private context(_: TmsScope) fun commentMap(comment: Comment): Map<String, Any?> {
        val parentId = if (comment.parent.available()) comment.parent_?._id_?.toInt() else null
        val authorId = if (comment.author.available()) comment.author_.appId_.toInt() else 0
        val likes = CommentLike.tms.all().mapNotNull { like ->
            if (like.comment.available() && like.user.available() &&
                like.comment_._id_ == comment._id_
            ) like.user_.appId_.toInt() else null
        }
        return mapOf(
            "id" to comment._id_.toInt(),
            "postId" to if (comment.publication.available()) comment.publication_._id_.toInt() else 0,
            "authorId" to authorId,
            "text" to comment.content_,
            "time" to (comment.createdAt_?.toString() ?: now().toString()),
            "parentId" to parentId,
            "edited" to comment.editedAt.exists(),
            "deleted" to comment.isDeleted_,
            "likes" to likes,
        )
    }

    private context(_: TmsScope) fun post(id: Long): Publication =
        Publication.tms.get(id) ?: throw IllegalArgumentException("Publication introuvable.")

    private context(_: TmsScope) fun comment(id: Long): Comment =
        Comment.tms.get(id) ?: throw IllegalArgumentException("Commentaire introuvable.")

    private context(_: TmsScope) fun deleteMedia(post: Publication) {
        post.media_.toList().forEach { media ->
            val path = media.localPath_
            if (path.isNotEmpty()) {
                val file = java.io.File(path)
                check(!file.exists() || file.delete()) {
                    "Impossible de supprimer le fichier média."
                }
            }
            media.delete()
        }
    }

    private fun requireAuthor(isAuthor: Boolean) {
        if (!isAuthor) throw SecurityException("Seul l’auteur peut modifier ou supprimer ce contenu.")
    }

    private fun now() = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault())

    private fun MethodCall.string(key: String, default: String? = null): String =
        argument<String>(key) ?: default ?: throw IllegalArgumentException("Argument '$key' manquant.")

    private fun MethodCall.long(key: String): Long =
        (argument<Number>(key) ?: throw IllegalArgumentException("Argument '$key' manquant.")).toLong()
}
