package ai.tambo.foundation.ngoma

import ai.tambo.foundation.ngoma.models.Comment
import ai.tambo.foundation.ngoma.models.CommentLike
import ai.tambo.foundation.ngoma.models.Conversation
import ai.tambo.foundation.ngoma.models.ConversationMember
import ai.tambo.foundation.ngoma.models.Media
import ai.tambo.foundation.ngoma.models.Message
import ai.tambo.foundation.ngoma.models.MessageReaction
import ai.tambo.foundation.ngoma.models.NgomaUser
import ai.tambo.foundation.ngoma.models.Note
import ai.tambo.foundation.ngoma.models.Publication
import ai.tambo.foundation.ngoma.models.PublicationLike
import ai.tambo.tmodeler.db.Tcontext
import ai.tambo.tmodeler.db.Tdb
import ai.tambo.tmodeler.modeler.TModeler
import android.app.Application
import java.io.File

/**
 * TModeler initialization (Maven Central: co.tamboai:TModeler).
 * Local SQLite storage for the application's models.
 */
object NGomaTm {
    /** Increment to restart every device from an empty database. */
    const val DB_VERSION = 4

    private var started = false

    @Synchronized
    fun start(app: Application) {
        if (started) return
        val mediaDirectory = File(app.filesDir, "ngoma-media")
        check(mediaDirectory.exists() || mediaDirectory.mkdirs()) {
            "Impossible de créer le dossier média."
        }

        TModeler
            .start()
            .connect(
                Tdb.Builder()
                    .type(Tdb.Type.SQLITE)
                    .context(Tcontext(app))
                    .dbDir("db/")
                    .dbName("ngoma-$DB_VERSION")
                    .mediaDir(mediaDirectory.absolutePath)
                    .accept(NgomaUser().clazz().getPackage())
                    .start()!!
            )

        Media.tms.commit()
        NgomaUser.tms.commit()
        Conversation.tms.commit()
        ConversationMember.tms.commit()
        Message.tms.commit()
        MessageReaction.tms.commit()
        Publication.tms.commit()
        PublicationLike.tms.commit()
        Comment.tms.commit()
        CommentLike.tms.commit()
        Note.tms.commit()
        started = true
    }
}
