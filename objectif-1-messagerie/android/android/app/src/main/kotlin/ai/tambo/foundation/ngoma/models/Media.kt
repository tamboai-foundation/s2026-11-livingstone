package ai.tambo.foundation.ngoma.models

import ai.tambo.tmodeler.field.common.IntField
import ai.tambo.tmodeler.field.common.TextField
import ai.tambo.tmodeler.field.media.FileField
import ai.tambo.tmodeler.model.TMignore
import ai.tambo.tmodeler.model.TModel
import ai.tambo.tmodeler.ms.Tms

class Media : TModel<Media>() {

    var file = FileField()
    var type = TextField().default("file")
    var label = TextField().default("")
    var mimeType = TextField().default("")
    var sizeBytes = IntField().default(0)
    var durationMs = IntField().default(0)
    var width = IntField().default(0)
    var height = IntField().default(0)
    var localPath = TextField().default("")

    @TMignore var file_ by file
    @TMignore var type_ by type
    @TMignore var label_ by label
    @TMignore var mimeType_ by mimeType
    @TMignore var sizeBytes_ by sizeBytes
    @TMignore var durationMs_ by durationMs
    @TMignore var width_ by width
    @TMignore var height_ by height
    @TMignore var localPath_ by localPath

    companion object {
        val tms by lazy { Tms(Media::class) }
    }
}
