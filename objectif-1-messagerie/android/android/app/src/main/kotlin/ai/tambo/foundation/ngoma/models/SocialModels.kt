package ai.tambo.foundation.ngoma.models

import ai.tambo.tmodeler.field.advanced.BoolField
import ai.tambo.tmodeler.field.advanced.ListField
import ai.tambo.tmodeler.field.advanced.ModelField
import ai.tambo.tmodeler.field.advanced.TimeField
import ai.tambo.tmodeler.field.common.TextField
import ai.tambo.tmodeler.model.TMignore
import ai.tambo.tmodeler.model.TModel
import ai.tambo.tmodeler.ms.Tms
import kotlinx.datetime.LocalDateTime

class Publication : TModel<Publication>() {

    var author = ModelField(NgomaUser::class)
    var caption = TextField().default("")
    var mediaPath = TextField().default("")
    var media = ListField(Media::class)
    var createdAt = TimeField().nullable()
    var editedAt = TimeField().nullable()
    var isDeleted = BoolField().default(false)

    @TMignore var author_ by author
    @TMignore var caption_ by caption
    @TMignore var mediaPath_ by mediaPath
    @TMignore var media_ by media
    @TMignore
    var createdAt_: LocalDateTime?
        get() = createdAt.get()
        set(value) { createdAt.set(value) }
    @TMignore
    var editedAt_: LocalDateTime?
        get() = editedAt.get()
        set(value) { editedAt.set(value) }
    @TMignore var isDeleted_ by isDeleted

    companion object {
        val tms by lazy { Tms(Publication::class) }
    }
}

class PublicationLike : TModel<PublicationLike>() {

    var publication = ModelField(Publication::class)
    var user = ModelField(NgomaUser::class)
    var createdAt = TimeField().nullable()

    @TMignore var publication_ by publication
    @TMignore var user_ by user
    @TMignore
    var createdAt_: LocalDateTime?
        get() = createdAt.get()
        set(value) { createdAt.set(value) }

    companion object {
        val tms by lazy { Tms(PublicationLike::class) }
    }
}

class Comment : TModel<Comment>() {

    var publication = ModelField(Publication::class)
    var author = ModelField(NgomaUser::class)
    var parent = ModelField(Comment::class).nullable()
    var content = TextField().default("")
    var createdAt = TimeField().nullable()
    var editedAt = TimeField().nullable()
    var isDeleted = BoolField().default(false)

    @TMignore var publication_ by publication
    @TMignore var author_ by author
    @TMignore
    var parent_: Comment?
        get() = parent.get()
        set(value) { parent.set(value) }
    @TMignore var content_ by content
    @TMignore
    var createdAt_: LocalDateTime?
        get() = createdAt.get()
        set(value) { createdAt.set(value) }
    @TMignore
    var editedAt_: LocalDateTime?
        get() = editedAt.get()
        set(value) { editedAt.set(value) }
    @TMignore var isDeleted_ by isDeleted

    companion object {
        val tms by lazy { Tms(Comment::class) }
    }
}

class CommentLike : TModel<CommentLike>() {

    var comment = ModelField(Comment::class)
    var user = ModelField(NgomaUser::class)
    var createdAt = TimeField().nullable()

    @TMignore var comment_ by comment
    @TMignore var user_ by user
    @TMignore
    var createdAt_: LocalDateTime?
        get() = createdAt.get()
        set(value) { createdAt.set(value) }

    companion object {
        val tms by lazy { Tms(CommentLike::class) }
    }
}
